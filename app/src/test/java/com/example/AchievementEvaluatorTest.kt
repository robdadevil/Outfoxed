package com.example

import com.example.game.achievements.AchievementEvaluator
import com.example.game.achievements.AchievementId
import com.example.game.logic.GameEngine
import com.example.game.model.ClueStatus
import com.example.game.model.Difficulty
import com.example.game.model.Trait
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class AchievementEvaluatorTest {

    @Test
    fun winWithNoCluesUnlocksBothOutfoxedAndBlindIntuition() {
        val engine = GameEngine(Random(11))
        val initial = engine.startNewGame(playerCount = 2, difficulty = Difficulty.STANDARD)
        val won = engine.accuseSuspect(initial, initial.culpritId)

        val earned = AchievementEvaluator.evaluate(won)
        assertTrue(AchievementId.OUTFOXED_THE_FOX in earned)
        assertTrue(AchievementId.NO_CLUES_VICTORY in earned)
        assertFalse(AchievementId.OUTFOXED_BY_FOX in earned)
    }

    @Test
    fun winWithDecodedClueDoesNotUnlockBlindIntuition() {
        val engine = GameEngine(Random(12))
        val initial = engine.startNewGame(playerCount = 2, difficulty = Difficulty.STANDARD)
        val withOneClue = initial.copy(
            decodedTraits = initial.decodedTraits + (Trait.GLASSES to ClueStatus.PRESENT),
        )
        val won = engine.accuseSuspect(withOneClue, withOneClue.culpritId)

        val earned = AchievementEvaluator.evaluate(won)
        assertTrue(AchievementId.OUTFOXED_THE_FOX in earned)
        assertFalse(AchievementId.NO_CLUES_VICTORY in earned)
    }

    @Test
    fun wrongAccusationUnlocksOutfoxedByFox() {
        val engine = GameEngine(Random(13))
        val initial = engine.startNewGame(playerCount = 1, difficulty = Difficulty.EASY)
        val innocent = initial.suspects.first { it.suspect.id != initial.culpritId }.suspect
        val lost = engine.accuseSuspect(initial, innocent.id)

        val earned = AchievementEvaluator.evaluate(lost)
        assertEquals(setOf(AchievementId.OUTFOXED_BY_FOX), earned)
    }

    @Test
    fun decodingAllTwelveCluesUnlocksAllCluesFound() {
        val engine = GameEngine(Random(14))
        val initial = engine.startNewGame(playerCount = 2, difficulty = Difficulty.STANDARD)
        val allDecoded = initial.copy(
            decodedTraits = Trait.entries.associateWith { ClueStatus.PRESENT },
            clueTiles = initial.clueTiles.map { it.copy(isCollected = true, isDecoded = true) },
        )

        val earned = AchievementEvaluator.evaluate(allDecoded)
        assertTrue(AchievementId.ALL_CLUES_FOUND in earned)
    }

    @Test
    fun rulingOutAllInnocentSuspectsUnlocksClearedTheBoardOnlyWhenCulpritRemainsActive() {
        val engine = GameEngine(Random(15))
        val initial = engine.startNewGame(playerCount = 2, difficulty = Difficulty.STANDARD)

        // All 15 innocent suspects ruled out, culprit still active -> UNLOCKED
        val allInnocentsOut = initial.copy(
            suspects = initial.suspects.map {
                it.copy(isRevealed = true, isRuledOut = it.suspect.id != initial.culpritId)
            }
        )
        assertTrue(AchievementId.SUSPECTS_RULED_OUT in AchievementEvaluator.evaluate(allInnocentsOut))

        // Culprit also ruled out -> NOT unlocked
        val culpritAlsoOut = allInnocentsOut.copy(
            suspects = allInnocentsOut.suspects.map { it.copy(isRuledOut = true) }
        )
        assertFalse(AchievementId.SUSPECTS_RULED_OUT in AchievementEvaluator.evaluate(culpritAlsoOut))
    }
}
