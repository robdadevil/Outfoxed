package com.example.game.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.DetectiveColors

data class GridPos(val row: Int, val col: Int) {
    fun manhattanDistance(other: GridPos): Int =
        kotlin.math.abs(row - other.row) + kotlin.math.abs(col - other.col)

    fun isAdjacentTo(other: GridPos): Boolean = manhattanDistance(other) == 1
}

data class Detective(
    val index: Int,
    val name: String,
    val color: Color,
    val position: GridPos = GridPos(2, 2),
)

enum class DieFace(val isEye: Boolean, val pawCount: Int) {
    EYE(isEye = true, pawCount = 0),
    PAW_ONE(isEye = false, pawCount = 1),
    PAW_TWO(isEye = false, pawCount = 2),
}

data class DieState(
    val index: Int,
    val face: DieFace? = null,
    val locked: Boolean = false,
)

enum class TurnAction {
    CLUES,
    SUSPECTS,
}

enum class Difficulty(val label: String, val foxStep: Int, val subtitle: String) {
    EASY("Easy", 2, "Fox moves 2 steps per miss"),
    STANDARD("Classic", 3, "Fox moves 3 steps per miss"),
    HARD("Cunning", 4, "Fox moves 4 steps per miss"),
}

enum class TurnPhase {
    CHOOSE_ACTION,       // Player picks "Search Clues" or "Reveal Suspects"
    ROLLING,             // Player has up to 3 rolls to match 3 dice
    MOVING_DETECTIVE,    // Player succeeded CLUES roll, moving pawn on board
    REVEALING_SUSPECTS,  // Player succeeded SUSPECTS roll, flipping 2 suspects
    DECODING_CLUE,       // Clue decoder modal open for freshly landed clue
    FOX_ADVANCING,       // Failed roll, fox stepped closer to the den
    GAME_OVER,
}

enum class GameOutcome {
    ONGOING,
    WON,
    LOST_FOX_ESCAPED,
    LOST_WRONG_ACCUSATION,
}

data class ClueTile(
    val position: GridPos,
    val landmark: String,
    val trait: Trait,
    val isCollected: Boolean = false,
    val isDecoded: Boolean = false,
    val matchesCulprit: Boolean? = null,
)

data class LogEntry(
    val turn: Int,
    val message: String,
    val isAlert: Boolean = false,
    val isSuccess: Boolean = false,
)

data class GameState(
    val isStarted: Boolean = false,
    val playerCount: Int = 2,
    val difficulty: Difficulty = Difficulty.STANDARD,
    val detectives: List<Detective> = emptyList(),
    val currentDetectiveIndex: Int = 0,
    val turnNumber: Int = 1,
    val phase: TurnPhase = TurnPhase.CHOOSE_ACTION,
    val chosenAction: TurnAction? = null,
    val dice: List<DieState> = List(3) { DieState(it) },
    val rollsUsed: Int = 0,
    val maxRolls: Int = 3,
    val remainingSteps: Int = 0,
    val suspectsToReveal: Int = 0,
    val clueTiles: List<ClueTile> = emptyList(),
    val decodedTraits: Map<Trait, ClueStatus> = Trait.entries.associateWith { ClueStatus.UNKNOWN },
    val activeDecoderTrait: Trait? = null,
    val decoderRevealed: Boolean = false,
    val suspects: List<SuspectState> = emptyList(),
    val culpritId: String = "",
    val accusedSuspectId: String? = null,
    val foxPosition: Int = 0,
    val foxTrackLength: Int = 12,
    val outcome: GameOutcome = GameOutcome.ONGOING,
    val statusBanner: String = "",
    val rollSerial: Int = 0,
    val logs: List<LogEntry> = emptyList(),
) {
    val currentDetective: Detective?
        get() = detectives.getOrNull(currentDetectiveIndex)

    val culprit: Suspect?
        get() = suspects.firstOrNull { it.suspect.id == culpritId }?.suspect

    val accusedSuspect: Suspect?
        get() = suspects.firstOrNull { it.suspect.id == accusedSuspectId }?.suspect

    val decodedCount: Int
        get() = decodedTraits.values.count { it != ClueStatus.UNKNOWN }

    val revealedSuspectCount: Int
        get() = suspects.count { it.isRevealed }

    val activeSuspectCount: Int
        get() = suspects.count { !it.isRuledOut }

    val matchingSuspectCount: Int
        get() = suspects.count { !it.isRuledOut && matchesAllDecodedClues(it.suspect) }

    fun matchesAllDecodedClues(suspect: Suspect): Boolean {
        return decodedTraits.all { (trait, status) ->
            when (status) {
                ClueStatus.UNKNOWN -> true
                ClueStatus.PRESENT -> trait in suspect.traits
                ClueStatus.ABSENT -> trait !in suspect.traits
            }
        }
    }

    fun conflictsWithDecodedClues(suspect: Suspect): Boolean = !matchesAllDecodedClues(suspect)
}

object DetectiveDefaults {
    val names = listOf("Inspector Plum", "Detective Teal", "Sleuth Gold", "Agent Russet")

    fun createDetectives(count: Int): List<Detective> {
        val safeCount = count.coerceIn(1, 4)
        val displayNames = listOf("Owl", "Scarlet", "Marigold", "Velvet")
        return (0 until safeCount).map { idx ->
            Detective(
                index = idx,
                name = displayNames[idx],
                color = DetectiveColors[idx],
                position = GridPos(2, 2),
            )
        }
    }
}
