package com.example

import com.example.game.logic.GameEngine
import com.example.game.model.Difficulty
import com.example.game.model.TurnAction
import com.example.game.multiplayer.GameStateCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import kotlin.random.Random

class GameStateCodecTest {

    @Test
    fun roundTripFirestoreMapPreservesFullGameState() {
        val engine = GameEngine(Random(17))
        var state = engine.startNewGame(playerCount = 4, difficulty = Difficulty.STANDARD)
        state = engine.chooseAction(state, TurnAction.CLUES)
        state = engine.rollDice(state)

        val map = GameStateCodec.toFirestoreMap(state)
        val decoded = GameStateCodec.fromFirestoreMap(map)

        assertNotNull(decoded)
        assertEquals(state.playerCount, decoded!!.playerCount)
        assertEquals(state.difficulty, decoded.difficulty)
        assertEquals(state.culpritId, decoded.culpritId)
        assertEquals(state.phase, decoded.phase)
        assertEquals(state.chosenAction, decoded.chosenAction)
        assertEquals(state.rollsUsed, decoded.rollsUsed)
        assertEquals(state.foxPosition, decoded.foxPosition)
        assertEquals(state.clueTiles.size, decoded.clueTiles.size)
        assertEquals(state.suspects.size, decoded.suspects.size)
        assertEquals(state.detectives.map { it.name }, decoded.detectives.map { it.name })
    }
}
