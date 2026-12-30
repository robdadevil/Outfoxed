package com.example.game.achievements

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.Keep
import com.example.game.multiplayer.OperationType
import com.example.game.multiplayer.handleFirestoreError
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class CloudAchievementDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val unlocked: Boolean = false,
    val timesUnlocked: Int = 0,
    val bestProgress: Int = 0,
    val unlockedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toLocalRecordOrNull(): AchievementRecord? {
        val enumId = AchievementId.entries.firstOrNull { it.name == id } ?: return null
        return AchievementRecord(
            id = enumId,
            unlocked = unlocked,
            unlockedAtMillis = unlockedAtMillis.coerceAtLeast(0L),
            timesUnlocked = timesUnlocked.coerceIn(0, 100_000),
            bestProgress = bestProgress.coerceIn(0, 12),
        )
    }
}

/**
 * Local-first achievement store backed by SharedPreferences, with optional Firestore
 * cloud sync under /users/{uid}/achievements/{achievementId} when signed in with Google.
 */
class AchievementRepository(
    appContext: Context,
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
) {
    private val prefs: SharedPreferences =
        appContext.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _records = MutableStateFlow(loadLocalRecords())
    val records: StateFlow<Map<AchievementId, AchievementRecord>> = _records.asStateFlow()

    private fun loadLocalRecords(): Map<AchievementId, AchievementRecord> {
        return AchievementId.entries.associateWith { id ->
            val prefix = id.name
            val unlocked = prefs.getBoolean("${prefix}_unlocked", false)
            val unlockedAt = prefs.getLong("${prefix}_unlocked_at", 0L).coerceAtLeast(0L)
            val times = prefs.getInt("${prefix}_times", 0).coerceIn(0, 100_000)
            val best = prefs.getInt("${prefix}_best", 0).coerceIn(0, 12)
            AchievementRecord(
                id = id,
                unlocked = unlocked,
                unlockedAtMillis = unlockedAt,
                timesUnlocked = times,
                bestProgress = best,
            )
        }
    }

    private fun saveLocalRecord(record: AchievementRecord) {
        val prefix = record.id.name
        prefs.edit()
            .putBoolean("${prefix}_unlocked", record.unlocked)
            .putLong("${prefix}_unlocked_at", record.unlockedAtMillis.coerceAtLeast(0L))
            .putInt("${prefix}_times", record.timesUnlocked.coerceIn(0, 100_000))
            .putInt("${prefix}_best", record.bestProgress.coerceIn(0, 12))
            .apply()
    }

    /**
     * Records a newly earned achievement for the current match.
     * Returns a pair of (updatedRecord, isFirstTimeEverUnlocked).
     */
    suspend fun recordUnlock(
        id: AchievementId,
        progress: Int = id.targetProgress ?: 0,
        nowMillis: Long = System.currentTimeMillis(),
    ): Pair<AchievementRecord, Boolean> {
        val current = _records.value[id] ?: AchievementRecord(id)
        val firstTime = !current.unlocked
        val updated = current.copy(
            unlocked = true,
            unlockedAtMillis = if (current.unlockedAtMillis > 0L) current.unlockedAtMillis else nowMillis,
            timesUnlocked = (current.timesUnlocked + 1).coerceAtMost(100_000),
            bestProgress = maxOf(current.bestProgress, progress).coerceIn(0, 12),
        )
        saveLocalRecord(updated)
        _records.value = _records.value + (id to updated)
        syncRecordToCloudIfSignedIn(updated)
        return updated to firstTime
    }

    /**
     * Updates best progress for a progress-tracked achievement (e.g., clues decoded out of 12).
     */
    suspend fun updateBestProgress(id: AchievementId, progress: Int) {
        val clamped = progress.coerceIn(0, id.targetProgress ?: 12)
        val current = _records.value[id] ?: AchievementRecord(id)
        if (clamped <= current.bestProgress) return
        val updated = current.copy(bestProgress = clamped)
        saveLocalRecord(updated)
        _records.value = _records.value + (id to updated)
        syncRecordToCloudIfSignedIn(updated)
    }

    /**
     * Pulls signed-in user's cloud achievements and merges them with local progress.
     */
    suspend fun syncWithCloud(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "users/$uid/achievements"
        return try {
            val snap = db.collection("users")
                .document(uid)
                .collection("achievements")
                .get()
                .await()

            val merged = _records.value.toMutableMap()
            val toPush = mutableListOf<AchievementRecord>()

            val cloudById = snap.documents.mapNotNull { doc ->
                doc.toObject(CloudAchievementDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.toLocalRecordOrNull()
            }.associateBy { it.id }

            AchievementId.entries.forEach { id ->
                val local = merged[id] ?: AchievementRecord(id)
                val cloud = cloudById[id]
                if (cloud != null) {
                    val combinedUnlocked = local.unlocked || cloud.unlocked
                    val earliestTimestamp = listOf(local.unlockedAtMillis, cloud.unlockedAtMillis)
                        .filter { it > 0L }
                        .minOrNull() ?: 0L
                    val combined = AchievementRecord(
                        id = id,
                        unlocked = combinedUnlocked,
                        unlockedAtMillis = earliestTimestamp,
                        timesUnlocked = maxOf(local.timesUnlocked, cloud.timesUnlocked).coerceIn(0, 100_000),
                        bestProgress = maxOf(local.bestProgress, cloud.bestProgress).coerceIn(0, 12),
                    )
                    if (combined != local) {
                        saveLocalRecord(combined)
                        merged[id] = combined
                    }
                    if (combined != cloud) {
                        toPush.add(combined)
                    }
                } else if (local.unlocked || local.bestProgress > 0) {
                    toPush.add(local)
                }
            }

            _records.value = merged
            toPush.forEach { syncRecordToCloudIfSignedIn(it) }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    private suspend fun syncRecordToCloudIfSignedIn(record: AchievementRecord): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "users/$uid/achievements/${record.id.name}"
        val ref = db.collection("users")
            .document(uid)
            .collection("achievements")
            .document(record.id.name)
        return try {
            db.runTransaction { tx ->
                val existing = tx.get(ref)
                if (!existing.exists()) {
                    tx.set(
                        ref,
                        mapOf(
                            "userId" to uid,
                            "unlocked" to record.unlocked,
                            "timesUnlocked" to record.timesUnlocked.coerceIn(0, 100_000),
                            "bestProgress" to record.bestProgress.coerceIn(0, 12),
                            "unlockedAtMillis" to record.unlockedAtMillis.coerceAtLeast(0L),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                } else {
                    val prevUnlocked = existing.getBoolean("unlocked") ?: false
                    val prevTimes = (existing.get("timesUnlocked") as? Number)?.toInt() ?: 0
                    val prevBest = (existing.get("bestProgress") as? Number)?.toInt() ?: 0
                    val prevAt = (existing.get("unlockedAtMillis") as? Number)?.toLong() ?: 0L
                    val mergedUnlocked = prevUnlocked || record.unlocked
                    val mergedAt = listOf(prevAt, record.unlockedAtMillis)
                        .filter { it > 0L }
                        .minOrNull() ?: 0L
                    tx.update(
                        ref,
                        mapOf(
                            "unlocked" to mergedUnlocked,
                            "timesUnlocked" to maxOf(prevTimes, record.timesUnlocked).coerceIn(0, 100_000),
                            "bestProgress" to maxOf(prevBest, record.bestProgress).coerceIn(0, 12),
                            "unlockedAtMillis" to mergedAt,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    companion object {
        private const val PREFS_NAME = "outfoxed_achievements_prefs"
    }
}
