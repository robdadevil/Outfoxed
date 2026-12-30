package com.example

import com.example.game.leaderboard.LeaderboardCalculator
import com.example.game.leaderboard.LeaderboardCategory
import com.example.game.leaderboard.LeaderboardEntry
import com.example.game.leaderboard.LeaderboardPeriodClock
import com.example.game.multiplayer.OnlineNameSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class LeaderboardCalculatorTest {

    private fun utcMillis(year: Int, monthOneBased: Int, day: Int): Long {
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, monthOneBased - 1, day, 12, 0, 0)
        }.timeInMillis
    }

    @Test
    fun utcPeriodKeysRollOverCleanlyAcrossYearBoundary() {
        val dec28 = utcMillis(2026, 12, 28) // Monday of ISO week 2026-W53
        val jan4 = utcMillis(2027, 1, 4) // Monday of ISO week 2027-W01
        assertEquals("2026-12", LeaderboardPeriodClock.utcMonthKey(dec28))
        assertEquals("2027-01", LeaderboardPeriodClock.utcMonthKey(jan4))
        assertTrue(LeaderboardPeriodClock.utcWeekKey(jan4) > LeaderboardPeriodClock.utcWeekKey(dec28))
        assertEquals("Jan 2027", LeaderboardPeriodClock.formatMonthLabel("2027-01"))
    }

    @Test
    fun applyMatchOutcomeIncrementsAndRollsOverWeekAndMonth() {
        val start = LeaderboardEntry(
            userId = "u1",
            displayName = "Owl",
            gamesPlayed = 4,
            wins = 3,
            losses = 1,
            weeklyWins = 2,
            weekKey = "2026-W50",
            monthlyWins = 3,
            monthKey = "2026-11",
        )
        val afterLoss = LeaderboardCalculator.applyMatchOutcome(
            current = start,
            won = false,
            displayName = "Owl",
            epochMillis = utcMillis(2026, 12, 24),
        )
        assertEquals(5, afterLoss.gamesPlayed)
        assertEquals(3, afterLoss.wins)
        assertEquals(2, afterLoss.losses)
        assertEquals(0, afterLoss.weeklyWins)
        assertEquals(0, afterLoss.monthlyWins)
        assertEquals("2026-12", afterLoss.monthKey)

        val afterWin = LeaderboardCalculator.applyMatchOutcome(
            current = afterLoss,
            won = true,
            displayName = "Inspector Owl",
            epochMillis = utcMillis(2026, 12, 24),
        )
        assertEquals("Inspector Owl", afterWin.displayName)
        assertEquals(6, afterWin.gamesPlayed)
        assertEquals(4, afterWin.wins)
        assertEquals(2, afterWin.losses)
        assertEquals(1, afterWin.weeklyWins)
        assertEquals(1, afterWin.monthlyWins)
    }

    @Test
    fun mergeEntriesRespectsMonotonicBoundsAndLatestPeriod() {
        val local = LeaderboardEntry(
            userId = "u1",
            displayName = "Owl",
            gamesPlayed = 8,
            wins = 5,
            losses = 3,
            weeklyWins = 2,
            weekKey = "2026-W52",
            monthlyWins = 4,
            monthKey = "2026-12",
        )
        val cloud = LeaderboardEntry(
            userId = "u1",
            displayName = "OldOwl",
            gamesPlayed = 7,
            wins = 6,
            losses = 1,
            weeklyWins = 3,
            weekKey = "2026-W52",
            monthlyWins = 1,
            monthKey = "2026-11",
        )
        val merged = LeaderboardCalculator.mergeEntries(
            local = local,
            cloud = cloud,
            displayName = "Owl",
            currentWeekKey = "2026-W52",
            currentMonthKey = "2026-12",
        )
        assertEquals(6, merged.wins)
        assertEquals(3, merged.losses)
        assertEquals(9, merged.gamesPlayed)
        assertEquals(3, merged.weeklyWins)
        assertEquals(4, merged.monthlyWins)
        assertEquals("2026-12", merged.monthKey)
    }

    @Test
    fun rankingSortsAllFiveCategoriesAndZerosStalePeriodWins() {
        val entries = listOf(
            LeaderboardEntry(
                userId = "a", displayName = "Alice",
                gamesPlayed = 10, wins = 8, losses = 2,
                weeklyWins = 5, weekKey = "2026-W51", // stale week!
                monthlyWins = 6, monthKey = "2026-12",
            ),
            LeaderboardEntry(
                userId = "b", displayName = "Bob",
                gamesPlayed = 14, wins = 4, losses = 10,
                weeklyWins = 3, weekKey = "2026-W52",
                monthlyWins = 4, monthKey = "2026-12",
            ),
            LeaderboardEntry(
                userId = "c", displayName = "Cara",
                gamesPlayed = 7, wins = 5, losses = 2,
                weeklyWins = 4, weekKey = "2026-W52",
                monthlyWins = 7, monthKey = "2026-11", // stale month!
            ),
        )

        val played = LeaderboardCalculator.rankEntries(entries, LeaderboardCategory.GAMES_PLAYED, "b", "2026-W52", "2026-12")
        assertEquals("b", played.first().entry.userId)
        assertTrue(played.first().isCurrentUser)
        assertFalse(played[1].isCurrentUser)

        val wins = LeaderboardCalculator.rankEntries(entries, LeaderboardCategory.MOST_WINS, "a", "2026-W52", "2026-12")
        assertEquals("a", wins.first().entry.userId)

        val losses = LeaderboardCalculator.rankEntries(entries, LeaderboardCategory.MOST_LOSSES, "a", "2026-W52", "2026-12")
        assertEquals("b", losses.first().entry.userId)

        val weekly = LeaderboardCalculator.rankEntries(entries, LeaderboardCategory.WEEKLY_WINS, "c", "2026-W52", "2026-12")
        assertEquals("c", weekly.first().entry.userId)
        assertEquals(0, weekly.last().primaryValue) // Alice's stale week counts as 0

        val monthly = LeaderboardCalculator.rankEntries(entries, LeaderboardCategory.MONTHLY_WINS, "a", "2026-W52", "2026-12")
        assertEquals("a", monthly.first().entry.userId)
        assertEquals(0, monthly.last().primaryValue) // Cara's stale month counts as 0
    }

    @Test
    fun publicLeaderboardUsesPlayGamesTagAndNeverExposesRealGoogleName() {
        val playGamesTag = LeaderboardCalculator.resolvePublicLeaderboardName(
            nameSource = OnlineNameSource.PLAY_GAMES,
            onlinePlayerName = "FoxHunter99",
            userId = "uid_abc123",
        )
        assertEquals("FoxHunter99", playGamesTag)

        val googleFallback = LeaderboardCalculator.resolvePublicLeaderboardName(
            nameSource = OnlineNameSource.GOOGLE_ACCOUNT,
            onlinePlayerName = "Robert RealName",
            userId = "uid_abc123",
        )
        assertFalse(googleFallback.contains("Robert"))
        assertFalse(googleFallback.contains("RealName"))
        assertTrue(googleFallback.startsWith("Detective #"))
        assertTrue(googleFallback.length <= 24)

        val defaultFallback = LeaderboardCalculator.resolvePublicLeaderboardName(
            nameSource = OnlineNameSource.DEFAULT,
            onlinePlayerName = "Detective",
            userId = "uid_abc123",
        )
        assertEquals(googleFallback, defaultFallback) // Deterministic per user
    }
}
