package com.example

import com.example.game.multiplayer.DEFAULT_LOCAL_DETECTIVE_NAMES
import com.example.game.multiplayer.MAX_PLAYER_NAME_LENGTH
import com.example.game.multiplayer.sanitizePlayerName
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerNameManagerTest {

    @Test
    fun sanitizePlayerNameTrimsCollapsesAndLimitsLength() {
        assertEquals("Fox Hunter", sanitizePlayerName("  Fox\n\t  Hunter  "))
        assertEquals("Detective", sanitizePlayerName("   \n\t ", fallback = "Detective"))
        assertEquals(MAX_PLAYER_NAME_LENGTH, sanitizePlayerName("A".repeat(40)).length)
    }

    @Test
    fun defaultLocalDetectiveNamesHasFourUniqueSeats() {
        assertEquals(4, DEFAULT_LOCAL_DETECTIVE_NAMES.size)
        assertEquals(4, DEFAULT_LOCAL_DETECTIVE_NAMES.toSet().size)
    }
}
