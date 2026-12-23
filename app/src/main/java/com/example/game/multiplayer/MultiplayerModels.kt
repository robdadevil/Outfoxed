package com.example.game.multiplayer

import com.example.game.logic.BoardLayout
import com.example.game.model.ClueStatus
import com.example.game.model.ClueTile
import com.example.game.model.Detective
import com.example.game.model.DieFace
import com.example.game.model.DieState
import com.example.game.model.Difficulty
import com.example.game.model.GameOutcome
import com.example.game.model.GameState
import com.example.game.model.GridPos
import com.example.game.model.LogEntry
import com.example.game.model.SuspectCatalog
import com.example.game.model.SuspectState
import com.example.game.model.Trait
import com.example.game.model.TurnAction
import com.example.game.model.TurnPhase
import com.example.ui.theme.DetectiveColors
import org.json.JSONArray
import org.json.JSONObject

enum class PlayMode(val label: String) {
    LOCAL("Pass & Play"),
    WIFI_LAN("Wi-Fi"),
    ONLINE("Online"),
}

enum class ActionType {
    CHOOSE_ACTION,
    ROLL_DICE,
    MOVE_DETECTIVE,
    REVEAL_DECODER,
    CLOSE_DECODER,
    REVEAL_SUSPECT,
    TOGGLE_RULE_OUT,
    AUTO_RULE_OUT,
    ACCUSE_SUSPECT,
    ACKNOWLEDGE_FOX,
    FINISH_TURN,
}

data class PlayerAction(
    val actionType: ActionType,
    val targetValue: String? = null,
    val senderId: String = "",
)

data class LobbyPlayer(
    val id: String,
    val displayName: String,
    val seatIndex: Int,
)

data class DiscoveredLanRoom(
    val serviceName: String,
    val hostAddress: String,
    val port: Int,
)

object GameStateCodec {

    fun toFirestoreMap(state: GameState): Map<String, Any> {
        val decodedMap = mutableMapOf<String, String>()
        state.decodedTraits.forEach { (trait, status) ->
            decodedMap[trait.name] = status.name
        }

        val detectivesList = state.detectives.map { d ->
            mapOf(
                "index" to d.index,
                "name" to d.name,
                "row" to d.position.row,
                "col" to d.position.col,
            )
        }

        val diceList = state.dice.map { die ->
            buildMap<String, Any> {
                put("index", die.index)
                put("locked", die.locked)
                die.face?.let { put("face", it.name) }
            }
        }

        val clueTilesList = state.clueTiles.map { tile ->
            buildMap<String, Any> {
                put("row", tile.position.row)
                put("col", tile.position.col)
                put("landmark", tile.landmark)
                put("trait", tile.trait.name)
                put("collected", tile.isCollected)
                put("decoded", tile.isDecoded)
                tile.matchesCulprit?.let { put("matched", it) }
            }
        }

        val suspectsList = state.suspects.map { s ->
            mapOf(
                "id" to s.suspect.id,
                "revealed" to s.isRevealed,
                "ruledOut" to s.isRuledOut,
            )
        }

        val logsList = state.logs.take(15).map { log ->
            mapOf(
                "turn" to log.turn,
                "message" to log.message.take(140),
                "alert" to log.isAlert,
                "success" to log.isSuccess,
            )
        }

        return buildMap {
            put("isStarted", state.isStarted)
            put("playerCount", state.playerCount)
            put("difficulty", state.difficulty.name)
            put("detectives", detectivesList)
            put("currentDetectiveIndex", state.currentDetectiveIndex)
            put("turnNumber", state.turnNumber)
            put("phase", state.phase.name)
            state.chosenAction?.let { put("chosenAction", it.name) }
            put("dice", diceList)
            put("rollsUsed", state.rollsUsed)
            put("maxRolls", state.maxRolls)
            put("remainingSteps", state.remainingSteps)
            put("suspectsToReveal", state.suspectsToReveal)
            put("clueTiles", clueTilesList)
            put("decodedTraits", decodedMap)
            state.activeDecoderTrait?.let { put("activeDecoderTrait", it.name) }
            put("decoderRevealed", state.decoderRevealed)
            put("suspects", suspectsList)
            put("culpritId", state.culpritId)
            state.accusedSuspectId?.let { put("accusedSuspectId", it) }
            put("foxPosition", state.foxPosition)
            put("foxTrackLength", state.foxTrackLength)
            put("outcome", state.outcome.name)
            put("statusBanner", state.statusBanner.take(160))
            put("rollSerial", state.rollSerial)
            put("logs", logsList)
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun fromFirestoreMap(raw: Map<String, Any?>): GameState? {
        return try {
            val suspectById = SuspectCatalog.allSuspects.associateBy { it.id }

            val detectives = ((raw["detectives"] as? List<*>) ?: emptyList<Any>()).mapNotNull { item ->
                val m = item as? Map<String, Any?> ?: return@mapNotNull null
                val idx = (m["index"] as? Number)?.toInt() ?: return@mapNotNull null
                val name = (m["name"] as? String) ?: "Detective ${idx + 1}"
                val row = (m["row"] as? Number)?.toInt() ?: BoardLayout.TOWN_SQUARE.row
                val col = (m["col"] as? Number)?.toInt() ?: BoardLayout.TOWN_SQUARE.col
                Detective(
                    index = idx,
                    name = name,
                    color = DetectiveColors.getOrElse(idx) { DetectiveColors[0] },
                    position = GridPos(row, col),
                )
            }
            if (detectives.isEmpty()) return null

            val dice = ((raw["dice"] as? List<*>) ?: emptyList<Any>()).mapNotNull { item ->
                val m = item as? Map<String, Any?> ?: return@mapNotNull null
                val idx = (m["index"] as? Number)?.toInt() ?: return@mapNotNull null
                val locked = m["locked"] as? Boolean ?: false
                val faceRaw = m["face"] as? String
                val face = if (faceRaw != null) safeEnum<DieFace>(faceRaw) else null
                DieState(index = idx, face = face, locked = locked)
            }.ifEmpty { List(3) { DieState(it) } }

            val clueTiles = ((raw["clueTiles"] as? List<*>) ?: emptyList<Any>()).mapNotNull { item ->
                val m = item as? Map<String, Any?> ?: return@mapNotNull null
                val row = (m["row"] as? Number)?.toInt() ?: return@mapNotNull null
                val col = (m["col"] as? Number)?.toInt() ?: return@mapNotNull null
                val landmark = (m["landmark"] as? String) ?: ""
                val traitRaw = (m["trait"] as? String) ?: return@mapNotNull null
                val trait = safeEnum<Trait>(traitRaw) ?: return@mapNotNull null
                val collected = m["collected"] as? Boolean ?: false
                val decoded = m["decoded"] as? Boolean ?: false
                val matched = m["matched"] as? Boolean
                ClueTile(GridPos(row, col), landmark, trait, collected, decoded, matched)
            }

            val decodedRaw = (raw["decodedTraits"] as? Map<String, Any?>) ?: emptyMap()
            val decodedTraits = Trait.entries.associateWith { trait ->
                safeEnum<ClueStatus>(decodedRaw[trait.name] as? String) ?: ClueStatus.UNKNOWN
            }

            val suspects = ((raw["suspects"] as? List<*>) ?: emptyList<Any>()).mapNotNull { item ->
                val m = item as? Map<String, Any?> ?: return@mapNotNull null
                val id = m["id"] as? String ?: return@mapNotNull null
                val suspect = suspectById[id] ?: return@mapNotNull null
                val revealed = m["revealed"] as? Boolean ?: false
                val ruledOut = m["ruledOut"] as? Boolean ?: false
                SuspectState(suspect, revealed, ruledOut)
            }

            val logs = ((raw["logs"] as? List<*>) ?: emptyList<Any>()).mapNotNull { item ->
                val m = item as? Map<String, Any?> ?: return@mapNotNull null
                val turn = (m["turn"] as? Number)?.toInt() ?: 1
                val msg = m["message"] as? String ?: return@mapNotNull null
                LogEntry(
                    turn = turn,
                    message = msg,
                    isAlert = m["alert"] as? Boolean ?: false,
                    isSuccess = m["success"] as? Boolean ?: false,
                )
            }

            GameState(
                isStarted = raw["isStarted"] as? Boolean ?: true,
                playerCount = (raw["playerCount"] as? Number)?.toInt() ?: detectives.size,
                difficulty = safeEnum<Difficulty>(raw["difficulty"] as? String) ?: Difficulty.STANDARD,
                detectives = detectives,
                currentDetectiveIndex = (raw["currentDetectiveIndex"] as? Number)?.toInt() ?: 0,
                turnNumber = (raw["turnNumber"] as? Number)?.toInt() ?: 1,
                phase = safeEnum<TurnPhase>(raw["phase"] as? String) ?: TurnPhase.CHOOSE_ACTION,
                chosenAction = safeEnum<TurnAction>(raw["chosenAction"] as? String),
                dice = dice,
                rollsUsed = (raw["rollsUsed"] as? Number)?.toInt() ?: 0,
                maxRolls = (raw["maxRolls"] as? Number)?.toInt() ?: 3,
                remainingSteps = (raw["remainingSteps"] as? Number)?.toInt() ?: 0,
                suspectsToReveal = (raw["suspectsToReveal"] as? Number)?.toInt() ?: 0,
                clueTiles = clueTiles,
                decodedTraits = decodedTraits,
                activeDecoderTrait = safeEnum<Trait>(raw["activeDecoderTrait"] as? String),
                decoderRevealed = raw["decoderRevealed"] as? Boolean ?: false,
                suspects = suspects,
                culpritId = raw["culpritId"] as? String ?: "",
                accusedSuspectId = raw["accusedSuspectId"] as? String,
                foxPosition = (raw["foxPosition"] as? Number)?.toInt() ?: 0,
                foxTrackLength = (raw["foxTrackLength"] as? Number)?.toInt() ?: 12,
                outcome = safeEnum<GameOutcome>(raw["outcome"] as? String) ?: GameOutcome.ONGOING,
                statusBanner = raw["statusBanner"] as? String ?: "",
                rollSerial = (raw["rollSerial"] as? Number)?.toInt() ?: 0,
                logs = logs,
            )
        } catch (_: Exception) {
            null
        }
    }

    fun toJson(state: GameState): JSONObject = mapToJson(toFirestoreMap(state))

    fun fromJson(json: JSONObject): GameState? = fromFirestoreMap(jsonToMap(json))

    private fun mapToJson(map: Map<String, Any?>): JSONObject {
        val obj = JSONObject()
        map.forEach { (k, v) ->
            when (v) {
                is Map<*, *> -> {
                    @Suppress("UNCHECKED_CAST")
                    obj.put(k, mapToJson(v as Map<String, Any?>))
                }
                is List<*> -> obj.put(k, listToJson(v))
                null -> Unit
                else -> obj.put(k, v)
            }
        }
        return obj
    }

    private fun listToJson(list: List<*>): JSONArray {
        val arr = JSONArray()
        list.forEach { item ->
            when (item) {
                is Map<*, *> -> {
                    @Suppress("UNCHECKED_CAST")
                    arr.put(mapToJson(item as Map<String, Any?>))
                }
                is List<*> -> arr.put(listToJson(item))
                null -> Unit
                else -> arr.put(item)
            }
        }
        return arr
    }

    private fun jsonToMap(obj: JSONObject): Map<String, Any?> {
        val map = mutableMapOf<String, Any?>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            map[k] = when (val v = obj.get(k)) {
                is JSONObject -> jsonToMap(v)
                is JSONArray -> jsonToList(v)
                JSONObject.NULL -> null
                else -> v
            }
        }
        return map
    }

    private fun jsonToList(arr: JSONArray): List<Any?> = buildList {
        for (i in 0 until arr.length()) {
            add(
                when (val v = arr.get(i)) {
                    is JSONObject -> jsonToMap(v)
                    is JSONArray -> jsonToList(v)
                    JSONObject.NULL -> null
                    else -> v
                }
            )
        }
    }

    inline fun <reified T : Enum<T>> safeEnum(raw: String?): T? {
        if (raw.isNullOrBlank()) return null
        return enumValues<T>().firstOrNull { it.name == raw }
    }
}
