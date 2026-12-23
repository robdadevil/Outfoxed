package com.example.game.multiplayer

import androidx.annotation.Keep
import com.example.game.model.Difficulty
import com.example.game.model.GameState
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class OnlineRoomDoc(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val status: String = "WAITING",
    val difficulty: String = Difficulty.STANDARD.name,
    val maxPlayers: Long = 4L,
    val memberUids: List<String> = emptyList(),
    val players: List<Map<String, Any>> = emptyList(),
    val currentSeatUid: String = "",
    val gameState: Map<String, Any>? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toLobbyPlayers(): List<LobbyPlayer> = players.mapIndexedNotNull { idx, map ->
        val uid = map["uid"] as? String ?: return@mapIndexedNotNull null
        val name = map["displayName"] as? String ?: "Detective ${idx + 1}"
        val seat = (map["seatIndex"] as? Number)?.toInt() ?: idx
        LobbyPlayer(id = uid, displayName = name, seatIndex = seat)
    }.sortedBy { it.seatIndex }

    fun toDifficulty(): Difficulty =
        GameStateCodec.safeEnum<Difficulty>(difficulty) ?: Difficulty.STANDARD

    fun toGameState(): GameState? = gameState?.let { GameStateCodec.fromFirestoreMap(it) }
}

@Keep
@IgnoreExtraProperties
data class RoomActionDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val memberUids: List<String> = emptyList(),
    val actionType: String = "",
    val targetValue: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun toPlayerAction(): PlayerAction? {
        val type = GameStateCodec.safeEnum<ActionType>(actionType) ?: return null
        return PlayerAction(
            actionType = type,
            targetValue = targetValue,
            senderId = userId,
        )
    }
}
