package com.example

import com.example.game.model.GameOutcome
import com.example.game.notifications.FoxReminderLevel
import com.example.game.notifications.FoxReminderPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FoxReminderPolicyTest {

    @Test
    fun urgentLevelTriggersOnlyForActiveMatchesWithinThreeSteps() {
        assertEquals(FoxReminderLevel.NONE, FoxReminderPolicy.urgentLevel(0, 10, GameOutcome.ONGOING))
        assertEquals(FoxReminderLevel.NONE, FoxReminderPolicy.urgentLevel(6, 10, GameOutcome.ONGOING))
        assertEquals(FoxReminderLevel.GETTING_CLOSE, FoxReminderPolicy.urgentLevel(7, 10, GameOutcome.ONGOING))
        assertEquals(FoxReminderLevel.ALMOST_GONE, FoxReminderPolicy.urgentLevel(8, 10, GameOutcome.ONGOING))
        assertEquals(FoxReminderLevel.FINAL_STEP, FoxReminderPolicy.urgentLevel(9, 10, GameOutcome.ONGOING))
        assertEquals(FoxReminderLevel.NONE, FoxReminderPolicy.urgentLevel(10, 10, GameOutcome.LOST_FOX_ESCAPED))
        assertEquals(FoxReminderLevel.NONE, FoxReminderPolicy.urgentLevel(9, 10, GameOutcome.WON))
    }

    @Test
    fun backgroundReminderSchedulesOnlyDuringOngoingStartedGameWithFoxMoved() {
        assertFalse(FoxReminderPolicy.shouldScheduleBackgroundReminder(false, GameOutcome.ONGOING, 2, 10))
        assertFalse(FoxReminderPolicy.shouldScheduleBackgroundReminder(true, GameOutcome.ONGOING, 0, 10))
        assertFalse(FoxReminderPolicy.shouldScheduleBackgroundReminder(true, GameOutcome.WON, 4, 10))
        assertFalse(FoxReminderPolicy.shouldScheduleBackgroundReminder(true, GameOutcome.LOST_FOX_ESCAPED, 10, 10))
        assertTrue(FoxReminderPolicy.shouldScheduleBackgroundReminder(true, GameOutcome.ONGOING, 1, 10))
        assertTrue(FoxReminderPolicy.shouldScheduleBackgroundReminder(true, GameOutcome.ONGOING, 9, 10))
    }

    @Test
    fun reminderMessagesIncludeExactRemainingStepCount() {
        assertTrue(FoxReminderPolicy.buildUrgentMessage(1).contains("1 step"))
        assertTrue(FoxReminderPolicy.buildUrgentMessage(2).contains("2 steps"))
        assertTrue(FoxReminderPolicy.buildUrgentMessage(3).contains("3 steps"))
        assertTrue(FoxReminderPolicy.buildBackgroundMessage(1).contains("1 step"))
        assertTrue(FoxReminderPolicy.buildBackgroundMessage(5).contains("5 steps"))
    }

    @Test
    fun inactivityReminderTriggersOnlyAfterTwelveFullHours() {
        val base = 1_000_000L
        val elevenHours59Min = base + FoxReminderPolicy.INACTIVITY_REMINDER_DELAY_MS - 60_000L
        val exactTwelveHours = base + FoxReminderPolicy.INACTIVITY_REMINDER_DELAY_MS
        assertFalse(FoxReminderPolicy.isInactiveForReminder(0L, exactTwelveHours))
        assertFalse(FoxReminderPolicy.isInactiveForReminder(base, elevenHours59Min))
        assertTrue(FoxReminderPolicy.isInactiveForReminder(base, exactTwelveHours))
        assertTrue(FoxReminderPolicy.buildInactivityMessage().contains("12 hours"))
    }
}
