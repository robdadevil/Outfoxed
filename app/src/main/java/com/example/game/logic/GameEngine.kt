package com.example.game.logic

import com.example.game.model.ClueStatus
import com.example.game.model.ClueTile
import com.example.game.model.DetectiveDefaults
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
import kotlin.random.Random

object BoardLayout {
    const val GRID_SIZE = 5
    val TOWN_SQUARE = GridPos(2, 2)

    val CLUE_SLOTS: List<Pair<GridPos, String>> = listOf(
        GridPos(0, 0) to "Windmill",
        GridPos(0, 2) to "Library",
        GridPos(0, 4) to "Florist",
        GridPos(1, 1) to "Bakery",
        GridPos(1, 3) to "Tea Room",
        GridPos(2, 0) to "Gazette",
        GridPos(2, 4) to "Clock Shop",
        GridPos(3, 1) to "Tailor",
        GridPos(3, 3) to "Post Office",
        GridPos(4, 0) to "Market",
        GridPos(4, 2) to "Bookshop",
        GridPos(4, 4) to "Old Inn",
    )

    fun isInBounds(pos: GridPos): Boolean =
        pos.row in 0 until GRID_SIZE && pos.col in 0 until GRID_SIZE

    fun reachablePositions(origin: GridPos, steps: Int): Set<GridPos> {
        if (steps <= 0) return emptySet()
        val result = mutableSetOf<GridPos>()
        for (r in 0 until GRID_SIZE) {
            for (c in 0 until GRID_SIZE) {
                val p = GridPos(r, c)
                val dist = origin.manhattanDistance(p)
                if (dist in 1..steps) result.add(p)
            }
        }
        return result
    }
}

class GameEngine(private val random: Random = Random.Default) {

    fun startNewGame(playerCount: Int, difficulty: Difficulty): GameState {
        val shuffledSuspects = SuspectCatalog.allSuspects.shuffled(random)
        val culprit = shuffledSuspects.random(random)
        // Start with 2 revealed suspects like classic Outfoxed!
        val suspectStates = shuffledSuspects.mapIndexed { idx, suspect ->
            SuspectState(
                suspect = suspect,
                isRevealed = idx < 2,
                isRuledOut = false,
            )
        }

        val shuffledTraits = Trait.entries.shuffled(random)
        val clueTiles = BoardLayout.CLUE_SLOTS.mapIndexed { idx, (pos, landmark) ->
            ClueTile(
                position = pos,
                landmark = landmark,
                trait = shuffledTraits[idx],
            )
        }

        val detectives = DetectiveDefaults.createDetectives(playerCount)
        return GameState(
            isStarted = true,
            playerCount = playerCount.coerceIn(1, 4),
            difficulty = difficulty,
            detectives = detectives,
            currentDetectiveIndex = 0,
            turnNumber = 1,
            phase = TurnPhase.CHOOSE_ACTION,
            chosenAction = null,
            dice = List(3) { DieState(it) },
            rollsUsed = 0,
            remainingSteps = 0,
            suspectsToReveal = 0,
            clueTiles = clueTiles,
            decodedTraits = Trait.entries.associateWith { ClueStatus.UNKNOWN },
            suspects = suspectStates,
            culpritId = culprit.id,
            foxPosition = 0,
            foxTrackLength = 12,
            outcome = GameOutcome.ONGOING,
            statusBanner = "Choose to Search Clues or Reveal Suspects.",
            logs = listOf(
                LogEntry(1, "The pie thief slipped into town. Investigation begins!")
            ),
        )
    }

    fun chooseAction(state: GameState, action: TurnAction): GameState {
        if (state.outcome != GameOutcome.ONGOING || state.phase != TurnPhase.CHOOSE_ACTION) {
            return state
        }
        // Prevent choosing Reveal Suspects when all suspects are already revealed
        if (action == TurnAction.SUSPECTS && state.suspects.all { it.isRevealed }) {
            return state.copy(statusBanner = "All suspects are already revealed! Search for clues.")
        }
        // Prevent choosing Search Clues when all clues are collected
        if (action == TurnAction.CLUES && state.clueTiles.all { it.isCollected }) {
            return state.copy(statusBanner = "All clues are decoded! Make your accusation.")
        }
        val banner = if (action == TurnAction.CLUES) {
            "Roll 3 Paw Prints in up to 3 rolls!"
        } else {
            "Roll 3 Eyes in up to 3 rolls!"
        }
        return state.copy(
            chosenAction = action,
            phase = TurnPhase.ROLLING,
            dice = List(3) { DieState(it) },
            rollsUsed = 0,
            statusBanner = banner,
        )
    }

    fun rollDice(state: GameState): GameState {
        if (state.outcome != GameOutcome.ONGOING || state.phase != TurnPhase.ROLLING) {
            return state
        }
        val action = state.chosenAction ?: return state
        if (state.rollsUsed >= state.maxRolls) return state

        val newDice = state.dice.map { die ->
            if (die.locked) {
                die
            } else {
                val rolled = randomDieFace()
                val matchesGoal = if (action == TurnAction.CLUES) !rolled.isEye else rolled.isEye
                die.copy(face = rolled, locked = matchesGoal)
            }
        }
        val rollsUsed = state.rollsUsed + 1
        val allMatched = newDice.all { it.locked }
        val detectiveName = state.currentDetective?.name ?: "Detective"

        if (allMatched) {
            if (action == TurnAction.CLUES) {
                val totalPaws = newDice.sumOf { it.face?.pawCount ?: 0 }
                return state.copy(
                    dice = newDice,
                    rollsUsed = rollsUsed,
                    rollSerial = state.rollSerial + 1,
                    remainingSteps = totalPaws,
                    phase = TurnPhase.MOVING_DETECTIVE,
                    statusBanner = "Matched! Move $totalPaws ${if (totalPaws == 1) "space" else "spaces"} to a clue.",
                    logs = state.logs.prepend(
                        LogEntry(state.turnNumber, "$detectiveName rolled $totalPaws paw prints!", isSuccess = true)
                    ),
                )
            } else {
                val hiddenCount = state.suspects.count { !it.isRevealed }
                val toReveal = minOf(2, hiddenCount)
                return state.copy(
                    dice = newDice,
                    rollsUsed = rollsUsed,
                    rollSerial = state.rollSerial + 1,
                    suspectsToReveal = toReveal,
                    phase = TurnPhase.REVEALING_SUSPECTS,
                    statusBanner = "Matched! Flip $toReveal face-down ${if (toReveal == 1) "suspect" else "suspects"}.",
                    logs = state.logs.prepend(
                        LogEntry(state.turnNumber, "$detectiveName rolled 3 eyes! Flip $toReveal suspects.", isSuccess = true)
                    ),
                )
            }
        }

        if (rollsUsed >= state.maxRolls) {
            val newFoxPos = (state.foxPosition + state.difficulty.foxStep)
                .coerceAtMost(state.foxTrackLength)
            val escaped = newFoxPos >= state.foxTrackLength
            val msg = if (escaped) {
                "Missed the roll—the fox slipped into the den!"
            } else {
                "No match! The fox sneaks ${state.difficulty.foxStep} spaces closer."
            }
            return state.copy(
                dice = newDice,
                rollsUsed = rollsUsed,
                rollSerial = state.rollSerial + 1,
                foxPosition = newFoxPos,
                phase = if (escaped) TurnPhase.GAME_OVER else TurnPhase.FOX_ADVANCING,
                outcome = if (escaped) GameOutcome.LOST_FOX_ESCAPED else GameOutcome.ONGOING,
                statusBanner = msg,
                logs = state.logs.prepend(
                    LogEntry(state.turnNumber, msg, isAlert = true)
                ),
            )
        }

        val left = state.maxRolls - rollsUsed
        val lockedCount = newDice.count { it.locked }
        return state.copy(
            dice = newDice,
            rollsUsed = rollsUsed,
            rollSerial = state.rollSerial + 1,
            statusBanner = "$lockedCount/3 locked • $left ${if (left == 1) "roll" else "rolls"} left!",
        )
    }

    fun acknowledgeFoxAdvance(state: GameState): GameState {
        if (state.phase != TurnPhase.FOX_ADVANCING) return state
        return advanceTurn(state)
    }

    fun moveDetectiveTo(state: GameState, target: GridPos): GameState {
        if (state.outcome != GameOutcome.ONGOING || state.phase != TurnPhase.MOVING_DETECTIVE) {
            return state
        }
        val detective = state.currentDetective ?: return state
        val dist = detective.position.manhattanDistance(target)
        if (dist <= 0 || dist > state.remainingSteps || !BoardLayout.isInBounds(target)) {
            return state
        }

        val updatedDetectives = state.detectives.map {
            if (it.index == detective.index) it.copy(position = target) else it
        }
        val newRemaining = state.remainingSteps - dist
        val landedTile = state.clueTiles.firstOrNull { it.position == target && !it.isCollected }

        if (landedTile != null) {
            val culprit = state.culprit
            val hasTrait = culprit != null && landedTile.trait in culprit.traits
            val updatedClues = state.clueTiles.map {
                if (it.position == target) {
                    it.copy(isCollected = true, matchesCulprit = hasTrait)
                } else it
            }
            return state.copy(
                detectives = updatedDetectives,
                remainingSteps = newRemaining,
                clueTiles = updatedClues,
                phase = TurnPhase.DECODING_CLUE,
                activeDecoderTrait = landedTile.trait,
                decoderRevealed = false,
                statusBanner = "Clue found at the ${landedTile.landmark}! Slide to decode.",
            )
        }

        if (newRemaining == 0) {
            return advanceTurn(state.copy(detectives = updatedDetectives, remainingSteps = 0))
        }

        return state.copy(
            detectives = updatedDetectives,
            remainingSteps = newRemaining,
            statusBanner = "$newRemaining ${if (newRemaining == 1) "step" else "steps"} remaining.",
        )
    }

    fun revealDecoderResult(state: GameState): GameState {
        if (state.phase != TurnPhase.DECODING_CLUE) return state
        val trait = state.activeDecoderTrait ?: return state
        if (state.decoderRevealed) return state

        val culprit = state.culprit
        val hasTrait = culprit != null && trait in culprit.traits
        val status = if (hasTrait) ClueStatus.PRESENT else ClueStatus.ABSENT
        val updatedDecoded = state.decodedTraits + (trait to status)
        val updatedClues = state.clueTiles.map {
            if (it.trait == trait) it.copy(isDecoded = true, matchesCulprit = hasTrait) else it
        }
        val logText = if (hasTrait) {
            "Decoded ${trait.displayName}: MATCH! The fox wears it."
        } else {
            "Decoded ${trait.displayName}: Not on the guilty fox."
        }
        return state.copy(
            decodedTraits = updatedDecoded,
            clueTiles = updatedClues,
            decoderRevealed = true,
            statusBanner = logText,
            logs = state.logs.prepend(
                LogEntry(state.turnNumber, logText, isSuccess = hasTrait, isAlert = !hasTrait)
            ),
        )
    }

    fun closeDecoder(state: GameState): GameState {
        if (state.phase != TurnPhase.DECODING_CLUE || !state.decoderRevealed) return state
        val cleared = state.copy(activeDecoderTrait = null, decoderRevealed = false)
        val anyCluesLeft = cleared.clueTiles.any { !it.isCollected }
        return if (cleared.remainingSteps > 0 && anyCluesLeft) {
            cleared.copy(
                phase = TurnPhase.MOVING_DETECTIVE,
                statusBanner = "${cleared.remainingSteps} ${if (cleared.remainingSteps == 1) "step" else "steps"} left to move or Finish Turn.",
            )
        } else {
            advanceTurn(cleared)
        }
    }

    fun revealSuspect(state: GameState, suspectId: String): GameState {
        if (state.outcome != GameOutcome.ONGOING || state.phase != TurnPhase.REVEALING_SUSPECTS) {
            return state
        }
        val target = state.suspects.firstOrNull { it.suspect.id == suspectId } ?: return state
        if (target.isRevealed) return state

        val updatedSuspects = state.suspects.map {
            if (it.suspect.id == suspectId) it.copy(isRevealed = true) else it
        }
        val remaining = (state.suspectsToReveal - 1).coerceAtLeast(0)
        val updatedState = state.copy(
            suspects = updatedSuspects,
            suspectsToReveal = remaining,
            logs = state.logs.prepend(
                LogEntry(state.turnNumber, "Revealed suspect: ${target.suspect.name}.")
            ),
        )
        return if (remaining == 0 || updatedSuspects.all { it.isRevealed }) {
            advanceTurn(updatedState)
        } else {
            updatedState.copy(
                statusBanner = "Flip $remaining more ${if (remaining == 1) "suspect" else "suspects"}.",
            )
        }
    }

    fun toggleRuleOutSuspect(state: GameState, suspectId: String): GameState {
        if (state.outcome != GameOutcome.ONGOING) return state
        val updatedSuspects = state.suspects.map {
            if (it.suspect.id == suspectId && it.isRevealed) {
                it.copy(isRuledOut = !it.isRuledOut)
            } else it
        }
        return state.copy(suspects = updatedSuspects)
    }

    fun autoRuleOutConflicts(state: GameState): GameState {
        if (state.outcome != GameOutcome.ONGOING) return state
        var newlyRuledOut = 0
        val updatedSuspects = state.suspects.map { s ->
            if (s.isRevealed && !s.isRuledOut && state.conflictsWithDecodedClues(s.suspect)) {
                newlyRuledOut++
                s.copy(isRuledOut = true)
            } else s
        }
        if (newlyRuledOut == 0) return state
        return state.copy(
            suspects = updatedSuspects,
            logs = state.logs.prepend(
                LogEntry(state.turnNumber, "Cleared $newlyRuledOut innocent ${if (newlyRuledOut == 1) "suspect" else "suspects"} using clues.")
            ),
            statusBanner = "Cleared $newlyRuledOut innocent ${if (newlyRuledOut == 1) "suspect" else "suspects"}!",
        )
    }

    fun accuseSuspect(state: GameState, suspectId: String): GameState {
        if (state.outcome != GameOutcome.ONGOING) return state
        val accused = state.suspects.firstOrNull { it.suspect.id == suspectId } ?: return state
        val isCorrect = accused.suspect.id == state.culpritId
        val updatedSuspects = state.suspects.map {
            if (it.suspect.id == state.culpritId || it.suspect.id == suspectId) {
                it.copy(isRevealed = true)
            } else it
        }
        return state.copy(
            suspects = updatedSuspects,
            accusedSuspectId = suspectId,
            phase = TurnPhase.GAME_OVER,
            outcome = if (isCorrect) GameOutcome.WON else GameOutcome.LOST_WRONG_ACCUSATION,
            statusBanner = if (isCorrect) {
                "You caught ${accused.suspect.name}! Case solved!"
            } else {
                "${accused.suspect.name} was innocent!"
            },
            logs = state.logs.prepend(
                LogEntry(
                    state.turnNumber,
                    if (isCorrect) "Accused ${accused.suspect.name} — GUILTY! Case solved!"
                    else "Accused ${accused.suspect.name} — innocent!",
                    isSuccess = isCorrect,
                    isAlert = !isCorrect,
                )
            ),
        )
    }

    fun finishTurnEarly(state: GameState): GameState {
        if (state.outcome != GameOutcome.ONGOING) return state
        if (state.phase != TurnPhase.MOVING_DETECTIVE && state.phase != TurnPhase.REVEALING_SUSPECTS) {
            return state
        }
        return advanceTurn(state)
    }

    private fun advanceTurn(state: GameState): GameState {
        val nextIndex = (state.currentDetectiveIndex + 1) % state.detectives.size
        val nextTurn = state.turnNumber + 1
        val nextName = state.detectives.getOrNull(nextIndex)?.name ?: "Detective"
        return state.copy(
            currentDetectiveIndex = nextIndex,
            turnNumber = nextTurn,
            phase = TurnPhase.CHOOSE_ACTION,
            chosenAction = null,
            dice = List(3) { DieState(it) },
            rollsUsed = 0,
            remainingSteps = 0,
            suspectsToReveal = 0,
            statusBanner = "$nextName's turn — Search Clues or Reveal Suspects.",
        )
    }

    private fun randomDieFace(): DieFace {
        // Balanced Outfoxed! odds: 3/6 Eye, 2/6 1-Paw, 1/6 2-Paw
        return when (random.nextInt(6)) {
            0, 1, 2 -> DieFace.EYE
            3, 4 -> DieFace.PAW_ONE
            else -> DieFace.PAW_TWO
        }
    }

    private fun List<LogEntry>.prepend(entry: LogEntry): List<LogEntry> =
        (listOf(entry) + this).take(30)
}
