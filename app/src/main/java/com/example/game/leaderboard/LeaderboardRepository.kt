package com.example.game.leaderboard

import android.content.Context
import android.content.SharedPreferences
import com.example.game.multiplayer.OperationType
import com.example.game.multiplayer.handleFirestoreError
import com.example.game.multiplayer.sanitizePlayerName
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Local-first player statistics store paired with a real-time Firestore global leaderboard
 * under /leaderboard/{userId}. Reads and writes are gated behind Google Sign-In.
 */
class LeaderboardRepository(
    appContext: Context,
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
) {
    private val prefs: SharedPreferences =
        appContext.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _localStats = MutableStateFlow(loadLocalStats())
    val localStats: StateFlow<LeaderboardEntry> = _localStats.asStateFlow()

    private fun loadLocalStats(): LeaderboardEntry {
        val nowWeek = LeaderboardPeriodClock.utcWeekKey()
        val nowMonth = LeaderboardPeriodClock.utcMonthKey()
        val wins = prefs.getInt(KEY_WINS, 0).coerceIn(0, MAX_STAT)
        val losses = prefs.getInt(KEY_LOSSES, 0).coerceIn(0, MAX_STAT)
        val games = maxOf(prefs.getInt(KEY_GAMES_PLAYED, 0), wins + losses).coerceIn(0, MAX_STAT)
        val storedWeek = prefs.getString(KEY_WEEK_KEY, nowWeek).orEmpty().ifBlank { nowWeek }
        val storedMonth = prefs.getString(KEY_MONTH_KEY, nowMonth).orEmpty().ifBlank { nowMonth }
        val weeklyWins = prefs.getInt(KEY_WEEKLY_WINS, 0).coerceIn(0, wins)
        val monthlyWins = prefs.getInt(KEY_MONTHLY_WINS, 0).coerceIn(0, wins)
        val displayName = prefs.getString(KEY_DISPLAY_NAME, "Detective").orEmpty().ifBlank { "Detective" }

        return LeaderboardEntry(
            userId = auth.currentUser?.uid.orEmpty(),
            displayName = sanitizePlayerName(displayName, maxLength = MAX_NAME_LEN, fallback = "Detective"),
            gamesPlayed = games,
            wins = wins,
            losses = losses,
            weeklyWins = weeklyWins,
            weekKey = storedWeek,
            monthlyWins = monthlyWins,
            monthKey = storedMonth,
            publicVisible = true,
        )
    }

    private fun saveLocalStats(entry: LeaderboardEntry) {
        prefs.edit()
            .putString(KEY_DISPLAY_NAME, entry.displayName.take(MAX_NAME_LEN))
            .putInt(KEY_GAMES_PLAYED, entry.gamesPlayed.coerceIn(0, MAX_STAT))
            .putInt(KEY_WINS, entry.wins.coerceIn(0, MAX_STAT))
            .putInt(KEY_LOSSES, entry.losses.coerceIn(0, MAX_STAT))
            .putInt(KEY_WEEKLY_WINS, entry.weeklyWins.coerceIn(0, entry.wins))
            .putString(KEY_WEEK_KEY, entry.weekKey)
            .putInt(KEY_MONTHLY_WINS, entry.monthlyWins.coerceIn(0, entry.wins))
            .putString(KEY_MONTH_KEY, entry.monthKey)
            .apply()
    }

    /**
     * Real-time stream of public, PII-free leaderboard entries.
     * Matches `allow list: if isSignedIn() && existing().publicVisible == true` without needing composite indexes.
     */
    fun observeLeaderboard(): Flow<List<LeaderboardEntry>> {
        val uid = auth.currentUser?.uid
        require(!uid.isNullOrBlank()) { "Sign in with Google to view the live leaderboard." }

        return db.collection(COLLECTION_LEADERBOARD)
            .whereEqualTo("publicVisible", true)
            .limit(MAX_FETCH_LIMIT)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        LeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )?.let { parsed ->
                        val resolvedUid = parsed.userId.ifBlank { doc.id }
                        parsed.copy(
                            id = doc.id,
                            userId = resolvedUid,
                            displayName = sanitizePlayerName(
                                parsed.displayName,
                                maxLength = MAX_NAME_LEN,
                                fallback = "Detective",
                            ),
                        )
                    }
                }
            }
    }

    /**
     * Records a completed match locally and atomically syncs the player's entry to Firestore if signed in.
     */
    suspend fun recordMatchResult(
        won: Boolean,
        displayName: String,
        epochMillis: Long = System.currentTimeMillis(),
    ): Result<Unit> {
        val safeName = sanitizePlayerName(displayName, maxLength = MAX_NAME_LEN, fallback = "Detective")
        val updated = LeaderboardCalculator.applyMatchOutcome(
            current = _localStats.value,
            won = won,
            displayName = safeName,
            epochMillis = epochMillis,
        ).copy(userId = auth.currentUser?.uid.orEmpty())
        saveLocalStats(updated)
        _localStats.value = updated
        return syncEntryToCloudIfSignedIn(updated)
    }

    /**
     * Synchronizes local stats and display name with the signed-in player's Firestore leaderboard document.
     */
    suspend fun syncWithCloud(displayName: String): Result<Unit> {
        val safeName = sanitizePlayerName(displayName, maxLength = MAX_NAME_LEN, fallback = "Detective")
        val currentLocal = _localStats.value.copy(
            displayName = safeName,
            userId = auth.currentUser?.uid.orEmpty(),
        )
        saveLocalStats(currentLocal)
        _localStats.value = currentLocal
        if (currentLocal.gamesPlayed <= 0 && auth.currentUser == null) {
            return Result.success(Unit)
        }
        return syncEntryToCloudIfSignedIn(currentLocal)
    }

    private suspend fun syncEntryToCloudIfSignedIn(candidate: LeaderboardEntry): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (uid.isBlank()) return Result.success(Unit)

        val path = "$COLLECTION_LEADERBOARD/$uid"
        val ref = db.collection(COLLECTION_LEADERBOARD).document(uid)
        val safeName = sanitizePlayerName(candidate.displayName, maxLength = MAX_NAME_LEN, fallback = "Detective")
        val nowWeek = LeaderboardPeriodClock.utcWeekKey()
        val nowMonth = LeaderboardPeriodClock.utcMonthKey()

        return try {
            val merged = db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) {
                    val weekKey = maxOf(candidate.weekKey, nowWeek)
                    val monthKey = maxOf(candidate.monthKey, nowMonth)
                    val wins = candidate.wins.coerceIn(0, MAX_STAT)
                    val losses = candidate.losses.coerceIn(0, MAX_STAT)
                    val games = maxOf(candidate.gamesPlayed, wins + losses).coerceIn(0, MAX_STAT)
                    val weeklyWins = if (candidate.weekKey == weekKey) candidate.weeklyWins.coerceIn(0, wins) else 0
                    val monthlyWins = if (candidate.monthKey == monthKey) candidate.monthlyWins.coerceIn(0, wins) else 0

                    val initialEntry = LeaderboardEntry(
                        id = uid,
                        userId = uid,
                        displayName = safeName,
                        gamesPlayed = games,
                        wins = wins,
                        losses = losses,
                        weeklyWins = weeklyWins,
                        weekKey = weekKey,
                        monthlyWins = monthlyWins,
                        monthKey = monthKey,
                        publicVisible = true,
                    )
                    tx.set(
                        ref,
                        mapOf(
                            "userId" to uid,
                            "displayName" to safeName,
                            "gamesPlayed" to initialEntry.gamesPlayed,
                            "wins" to initialEntry.wins,
                            "losses" to initialEntry.losses,
                            "weeklyWins" to initialEntry.weeklyWins,
                            "weekKey" to initialEntry.weekKey,
                            "monthlyWins" to initialEntry.monthlyWins,
                            "monthKey" to initialEntry.monthKey,
                            "publicVisible" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                    initialEntry
                } else {
                    val cloudEntry = LeaderboardEntry(
                        id = uid,
                        userId = uid,
                        displayName = snap.getString("displayName") ?: safeName,
                        gamesPlayed = (snap.get("gamesPlayed") as? Number)?.toInt() ?: 0,
                        wins = (snap.get("wins") as? Number)?.toInt() ?: 0,
                        losses = (snap.get("losses") as? Number)?.toInt() ?: 0,
                        weeklyWins = (snap.get("weeklyWins") as? Number)?.toInt() ?: 0,
                        weekKey = snap.getString("weekKey") ?: nowWeek,
                        monthlyWins = (snap.get("monthlyWins") as? Number)?.toInt() ?: 0,
                        monthKey = snap.getString("monthKey") ?: nowMonth,
                        publicVisible = true,
                    )
                    val combined = LeaderboardCalculator.mergeEntries(
                        local = candidate.copy(userId = uid),
                        cloud = cloudEntry,
                        displayName = safeName,
                        currentWeekKey = nowWeek,
                        currentMonthKey = nowMonth,
                    )
                    tx.update(
                        ref,
                        mapOf(
                            "displayName" to combined.displayName,
                            "gamesPlayed" to combined.gamesPlayed,
                            "wins" to combined.wins,
                            "losses" to combined.losses,
                            "weeklyWins" to combined.weeklyWins,
                            "weekKey" to combined.weekKey,
                            "monthlyWins" to combined.monthlyWins,
                            "monthKey" to combined.monthKey,
                            "publicVisible" to true,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                    combined
                }
            }.await()

            saveLocalStats(merged)
            _localStats.value = merged
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    companion object {
        private const val COLLECTION_LEADERBOARD = "leaderboard"
        private const val PREFS_NAME = "outfoxed_leaderboard_prefs"
        private const val KEY_DISPLAY_NAME = "display_name"
        private const val KEY_GAMES_PLAYED = "games_played"
        private const val KEY_WINS = "wins"
        private const val KEY_LOSSES = "losses"
        private const val KEY_WEEKLY_WINS = "weekly_wins"
        private const val KEY_WEEK_KEY = "week_key"
        private const val KEY_MONTHLY_WINS = "monthly_wins"
        private const val KEY_MONTH_KEY = "month_key"
        private const val MAX_NAME_LEN = 24
        private const val MAX_STAT = 1_000_000
        private const val MAX_FETCH_LIMIT = 200L
    }
}
