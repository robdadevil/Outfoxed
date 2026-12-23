package com.example.game.multiplayer

import android.content.Context
import com.example.R
import com.example.game.model.Difficulty
import com.example.game.model.GameOutcome
import com.example.game.model.GameState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class OnlineMultiplayerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to use online multiplayer.")

    fun generateRoomCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(alphabet[Random.nextInt(alphabet.length)]) }
        }
    }

    fun observeMyRooms(userId: String): Flow<List<OnlineRoomDoc>> = flow {
        val path = "rooms"
        emitAll(
            db.collection("rooms")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        OnlineRoomDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRoom(roomCode: String): Flow<OnlineRoomDoc?> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomCode"
        emitAll(
            db.collection("rooms").document(roomCode)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        OnlineRoomDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observePendingActions(roomCode: String, userId: String): Flow<List<RoomActionDoc>> = flow {
        val path = "rooms/$roomCode/actions"
        emitAll(
            db.collection("rooms").document(roomCode).collection("actions")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RoomActionDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createRoom(
        displayName: String,
        difficulty: Difficulty,
        maxPlayers: Int = 4,
    ): Result<String> {
        var roomPath = "rooms"
        return try {
            val uid = requireUserId()
            val safeName = displayName.trim().ifBlank { "Detective" }.take(20)
            val safeMax = maxPlayers.coerceIn(2, 4)

            var chosenCode = generateRoomCode()
            var attempts = 0
            while (attempts < 4) {
                val snap = db.collection("rooms").document(chosenCode).get().await()
                if (!snap.exists()) break
                chosenCode = generateRoomCode()
                attempts++
            }
            val docRef = db.collection("rooms").document(chosenCode)
            roomPath = docRef.path

            val hostPlayer = mapOf(
                "uid" to uid,
                "displayName" to safeName,
                "seatIndex" to 0,
            )
            val payload = mapOf(
                "hostId" to uid,
                "status" to "WAITING",
                "difficulty" to difficulty.name,
                "maxPlayers" to safeMax,
                "memberUids" to listOf(uid),
                "players" to listOf(hostPlayer),
                "currentSeatUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(chosenCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, roomPath)
            Result.failure(e)
        }
    }

    suspend fun joinRoom(rawCode: String, displayName: String): Result<String> {
        val code = rawCode.trim().uppercase()
        if (!code.matches(Regex("^[A-Z0-9]{6}$"))) {
            return Result.failure(IllegalArgumentException("Enter a 6-character room code."))
        }
        val docPath = "rooms/$code"
        return try {
            val uid = requireUserId()
            val safeName = displayName.trim().ifBlank { "Detective" }.take(20)
            val docRef = db.collection("rooms").document(code)

            val snap = docRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("Room $code was not found."))
            }
            val room = snap.toObject(
                OnlineRoomDoc::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            ) ?: return Result.failure(IllegalStateException("Could not read room $code."))

            if (uid in room.memberUids) {
                return Result.success(code)
            }
            if (room.status != "WAITING") {
                return Result.failure(IllegalStateException("Game in room $code has already started."))
            }
            if (room.memberUids.size >= room.maxPlayers.toInt()) {
                return Result.failure(IllegalStateException("Room $code is full (4/4)."))
            }

            val takenSeats = room.toLobbyPlayers().map { it.seatIndex }.toSet()
            val nextSeat = (0 until 4).firstOrNull { it !in takenSeats } ?: room.players.size
            val newMemberUids = room.memberUids + uid
            val newPlayers = room.players + mapOf(
                "uid" to uid,
                "displayName" to safeName,
                "seatIndex" to nextSeat,
            )

            docRef.update(
                mapOf(
                    "memberUids" to newMemberUids,
                    "players" to newPlayers,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLobbySettings(
        roomCode: String,
        difficulty: Difficulty,
        maxPlayers: Int,
    ): Result<Unit> {
        val docPath = "rooms/$roomCode"
        return try {
            requireUserId()
            db.collection("rooms").document(roomCode).update(
                mapOf(
                    "difficulty" to difficulty.name,
                    "maxPlayers" to maxPlayers.coerceIn(2, 4),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun startMatch(
        roomCode: String,
        initialState: GameState,
        currentSeatUid: String,
    ): Result<Unit> {
        val docPath = "rooms/$roomCode"
        return try {
            requireUserId()
            db.collection("rooms").document(roomCode).update(
                mapOf(
                    "status" to "PLAYING",
                    "difficulty" to initialState.difficulty.name,
                    "currentSeatUid" to currentSeatUid,
                    "gameState" to GameStateCodec.toFirestoreMap(initialState),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun publishGameState(
        roomCode: String,
        state: GameState,
        currentSeatUid: String,
    ): Result<Unit> {
        val docPath = "rooms/$roomCode"
        return try {
            requireUserId()
            val status = if (state.outcome == GameOutcome.ONGOING) "PLAYING" else "FINISHED"
            db.collection("rooms").document(roomCode).update(
                mapOf(
                    "status" to status,
                    "currentSeatUid" to currentSeatUid,
                    "gameState" to GameStateCodec.toFirestoreMap(state),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitAction(
        roomCode: String,
        memberUids: List<String>,
        action: PlayerAction,
    ): Result<Unit> {
        val path = "rooms/$roomCode/actions"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("rooms").document(roomCode).collection("actions").document()
            val payload = mapOf(
                "userId" to uid,
                "memberUids" to memberUids,
                "actionType" to action.actionType.name,
                "targetValue" to action.targetValue?.take(64),
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAction(roomCode: String, actionId: String): Result<Unit> {
        val path = "rooms/$roomCode/actions/$actionId"
        return try {
            requireUserId()
            db.collection("rooms").document(roomCode).collection("actions").document(actionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveWaitingRoom(roomCode: String, isHost: Boolean): Result<Unit> {
        val path = "rooms/$roomCode"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("rooms").document(roomCode)
            if (isHost) {
                docRef.delete().await()
            } else {
                val snap = docRef.get().await()
                val room = snap.toObject(OnlineRoomDoc::class.java) ?: return Result.success(Unit)
                if (room.status == "WAITING" && uid in room.memberUids) {
                    val remainingUids = room.memberUids.filterNot { it == uid }
                    val remainingPlayers = room.players.filterNot { (it["uid"] as? String) == uid }
                    docRef.update(
                        mapOf(
                            "memberUids" to remainingUids,
                            "players" to remainingPlayers,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
