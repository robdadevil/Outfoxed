package com.example

import com.example.game.logic.BoardLayout
import com.example.game.logic.GameEngine
import com.example.game.model.ClueStatus
import com.example.game.model.Difficulty
import com.example.game.model.GameOutcome
import com.example.game.model.SuspectCatalog
import com.example.game.model.Trait
import com.example.game.model.TurnAction
import com.example.game.model.TurnPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameEngineTest {

    @Test
    fun suspectCatalogIsMathematicallyBalanced() {
        val suspects = SuspectCatalog.allSuspects
        assertEquals(16, suspects.size)

        // Every suspect has exactly 3 unique traits
        suspects.forEach { suspect ->
            assertEquals("${suspect.name} must have 3 traits", 3, suspect.traits.size)
            // Verify disjoint visual slots so portrait items never overlap
            assertFalse("${suspect.name} has both GLASSES and MONOCLE",
                Trait.GLASSES in suspect.traits && Trait.MONOCLE in suspect.traits)
            assertFalse("${suspect.name} has both SCARF and BOWTIE",
                Trait.SCARF in suspect.traits && Trait.BOWTIE in suspect.traits)
            assertFalse("${suspect.name} has both UMBRELLA and CANE",
                Trait.UMBRELLA in suspect.traits && Trait.CANE in suspect.traits)
        }

        // All 16 trait combinations are unique
        val uniqueSets = suspects.map { it.traits }.toSet()
        assertEquals(16, uniqueSets.size)

        // Every trait appears on exactly 4 suspects
        Trait.entries.forEach { trait ->
            val count = suspects.count { trait in it.traits }
            assertEquals("Trait $trait must appear exactly 4 times", 4, count)
        }
    }

    @Test
    fun newGameInitializesCorrectly() {
        val engine = GameEngine(Random(42))
        val state = engine.startNewGame(playerCount = 3, difficulty = Difficulty.STANDARD)

        assertTrue(state.isStarted)
        assertEquals(3, state.detectives.size)
        assertEquals(12, state.clueTiles.size)
        assertEquals(16, state.suspects.size)
        assertEquals(2, state.revealedSuspectCount)
        assertEquals(0, state.foxPosition)
        assertNotNull(state.culprit)
        assertEquals(TurnPhase.CHOOSE_ACTION, state.phase)
    }

    @Test
    fun decodeClueAndAccuseCorrectCulpritWins() {
        val engine = GameEngine(Random(7))
        var state = engine.startNewGame(playerCount = 2, difficulty = Difficulty.STANDARD)

        // Force a decoder reveal by moving to a clue tile after simulating a CLUES match
        val clueTile = state.clueTiles.first { it.position.manhattanDistance(BoardLayout.TOWN_SQUARE) == 2 }
        state = state.copy(phase = TurnPhase.MOVING_DETECTIVE, remainingSteps = 4)
        state = engine.moveDetectiveTo(state, clueTile.position)

        assertEquals(TurnPhase.DECODING_CLUE, state.phase)
        assertFalse(state.decoderRevealed)

        state = engine.revealDecoderResult(state)
        assertTrue(state.decoderRevealed)
        val expectedHas = clueTile.trait in state.culprit!!.traits
        val expectedStatus = if (expectedHas) ClueStatus.PRESENT else ClueStatus.ABSENT
        assertEquals(expectedStatus, state.decodedTraits[clueTile.trait])

        state = engine.closeDecoder(state)
        assertEquals(TurnPhase.MOVING_DETECTIVE, state.phase)

        // Accuse the true culprit
        state = engine.accuseSuspect(state, state.culpritId)
        assertEquals(GameOutcome.WON, state.outcome)
        assertEquals(TurnPhase.GAME_OVER, state.phase)
    }

    @Test
    fun wrongAccusationEndsGameInLoss() {
        val engine = GameEngine(Random(99))
        val state = engine.startNewGame(playerCount = 1, difficulty = Difficulty.EASY)
        val innocent = state.suspects.first { it.suspect.id != state.culpritId }.suspect

        val afterAccuse = engine.accuseSuspect(state, innocent.id)
        assertEquals(GameOutcome.LOST_WRONG_ACCUSATION, afterAccuse.outcome)
        assertEquals(TurnPhase.GAME_OVER, afterAccuse.phase)
    }

    @Test
    fun choosingActionTransitionsToRollingAndRespectsRollLimit() {
        val engine = GameEngine(Random(123))
        var state = engine.startNewGame(playerCount = 2, difficulty = Difficulty.HARD)
        state = engine.chooseAction(state, TurnAction.CLUES)
        assertEquals(TurnPhase.ROLLING, state.phase)

        var rolls = 0
        while (state.phase == TurnPhase.ROLLING && rolls < 3) {
            state = engine.rollDice(state)
            rolls++
        }
        assertTrue(state.rollsUsed in 1..3)
        assertTrue(state.phase != TurnPhase.ROLLING)
    }
}
