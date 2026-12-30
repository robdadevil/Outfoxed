package com.example.game.leaderboard

import androidx.annotation.Keep
import com.example.game.multiplayer.OnlineNameSource
import com.example.game.multiplayer.sanitizePlayerName
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

enum class LeaderboardCategory(
    val shortLabel: String,
    val fullTitle: String,
) {
    MOST_WINS("Wins", "Most Wins"),
    GAMES_PLAYED("Played", "Games Played"),
    MOST_LOSSES("Losses", "Most Losses"),
    WEEKLY_WINS("Weekly", "Weekly Wins"),
    MONTHLY_WINS("Monthly", "Monthly Wins"),
}

/**
 * MinSdk-24-safe UTC period key generator (ISO-8601 week starting Monday UTC & YYYY-MM month).
 */
object LeaderboardPeriodClock {
    private val monthNames = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
    )

    fun utcWeekKey(epochMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = epochMillis
        }
        val week = cal.get(Calendar.WEEK_OF_YEAR)
        val month = cal.get(Calendar.MONTH)
        val calendarYear = cal.get(Calendar.YEAR)
        // Compute ISO week-year without requiring API 24+ getWeekYear() quirks
        val weekYear = when {
            week == 1 && month == Calendar.DECEMBER -> calendarYear + 1
            week >= 52 && month == Calendar.JANUARY -> calendarYear - 1
            else -> calendarYear
        }
        return String.format(Locale.US, "%04d-W%02d", weekYear, week)
    }

    fun utcMonthKey(epochMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = epochMillis
        }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    fun formatWeekLabel(weekKey: String): String {
        val parts = weekKey.split("-W")
        if (parts.size != 2) return weekKey
        val weekNum = parts[1].toIntOrNull() ?: return weekKey
        return "Week $weekNum • ${parts[0]}"
    }

    fun formatMonthLabel(monthKey: String): String {
        val parts = monthKey.split("-")
        if (parts.size != 2) return monthKey
        val monthIdx = (parts[1].toIntOrNull() ?: return monthKey) - 1
        val monthName = monthNames.getOrNull(monthIdx) ?: return monthKey
        return "$monthName ${parts[0]}"
    }
}

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Detective",
    val gamesPlayed: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val weeklyWins: Int = 0,
    val weekKey: String = "2026-W01",
    val monthlyWins: Int = 0,
    val monthKey: String = "2026-01",
    val publicVisible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val winRatePercent: Int
        get() = if (gamesPlayed <= 0) 0 else ((wins.toFloat() / gamesPlayed.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
}

data class LeaderboardRankedRow(
    val rank: Int,
    val entry: LeaderboardEntry,
    val primaryValue: Int,
    val isCurrentUser: Boolean,
)

data class LeaderboardUiState(
    val selectedCategory: LeaderboardCategory = LeaderboardCategory.MOST_WINS,
    val entries: List<LeaderboardEntry> = emptyList(),
    val localStats: LeaderboardEntry = LeaderboardEntry(),
    val currentWeekKey: String = LeaderboardPeriodClock.utcWeekKey(),
    val currentMonthKey: String = LeaderboardPeriodClock.utcMonthKey(),
    val isLoading: Boolean = false,
    val isLiveConnected: Boolean = false,
    val errorMessage: String? = null,
) {
    fun rankedRows(currentUid: String?): List<LeaderboardRankedRow> =
        LeaderboardCalculator.rankEntries(
            entries = entries,
            category = selectedCategory,
            currentUid = currentUid,
            currentWeekKey = currentWeekKey,
            currentMonthKey = currentMonthKey,
        )

    fun currentUserRank(currentUid: String?): Int? {
        if (currentUid.isNullOrBlank()) return null
        return rankedRows(currentUid).firstOrNull { it.isCurrentUser }?.rank
    }
}

object LeaderboardCalculator {
    private const val MAX_STAT = 1_000_000
    private const val MAX_NAME_LEN = 24

    /**
     * Generates a consistent, PII-free fallback gamer tag (e.g., "Detective #4F2A")
     * when Google Play Games is not yet linked, so real Google names are never exposed.
     */
    fun anonymousDetectiveTag(userId: String): String {
        if (userId.isBlank()) return "Detective"
        val hashHex = (userId.hashCode().toUInt() and 0xFFFFu)
            .toString(16)
            .uppercase(Locale.US)
            .padStart(4, '0')
        return "Detective #$hashHex"
    }

    /**
     * Strictly uses the Google Play Games gamer tag on the public leaderboard.
     * Never publishes a Google Account real name or email prefix.
     */
    fun resolvePublicLeaderboardName(
        nameSource: OnlineNameSource,
        onlinePlayerName: String,
        userId: String,
    ): String {
        val anonymous = anonymousDetectiveTag(userId)
        return if (nameSource == OnlineNameSource.PLAY_GAMES && onlinePlayerName.isNotBlank()) {
            sanitizePlayerName(onlinePlayerName, maxLength = MAX_NAME_LEN, fallback = anonymous)
        } else {
            anonymous
        }
    }

    fun effectiveWeeklyWins(entry: LeaderboardEntry, currentWeekKey: String): Int {
        return if (entry.weekKey == currentWeekKey) entry.weeklyWins.coerceIn(0, entry.wins.coerceAtLeast(0)) else 0
    }

    fun effectiveMonthlyWins(entry: LeaderboardEntry, currentMonthKey: String): Int {
        return if (entry.monthKey == currentMonthKey) entry.monthlyWins.coerceIn(0, entry.wins.coerceAtLeast(0)) else 0
    }

    /**
     * Applies one completed match outcome to local or merged stats, rolling over UTC week/month counters.
     */
    fun applyMatchOutcome(
        current: LeaderboardEntry,
        won: Boolean,
        displayName: String,
        epochMillis: Long = System.currentTimeMillis(),
    ): LeaderboardEntry {
        val nowWeek = LeaderboardPeriodClock.utcWeekKey(epochMillis)
        val nowMonth = LeaderboardPeriodClock.utcMonthKey(epochMillis)

        val nextWins = (current.wins + if (won) 1 else 0).coerceIn(0, MAX_STAT)
        val nextLosses = (current.losses + if (won) 0 else 1).coerceIn(0, MAX_STAT)
        val nextGames = maxOf(current.gamesPlayed + 1, nextWins + nextLosses).coerceIn(0, MAX_STAT)

        val baseWeekKey = if (nowWeek >= current.weekKey) nowWeek else current.weekKey
        val baseWeekWins = if (baseWeekKey > current.weekKey) 0 else current.weeklyWins.coerceIn(0, current.wins)
        val nextWeekWins = (baseWeekWins + if (won) 1 else 0).coerceIn(0, nextWins)

        val baseMonthKey = if (nowMonth >= current.monthKey) nowMonth else current.monthKey
        val baseMonthWins = if (baseMonthKey > current.monthKey) 0 else current.monthlyWins.coerceIn(0, current.wins)
        val nextMonthWins = (baseMonthWins + if (won) 1 else 0).coerceIn(0, nextWins)

        return current.copy(
            displayName = displayName.ifBlank { current.displayName }.take(24),
            gamesPlayed = nextGames,
            wins = nextWins,
            losses = nextLosses,
            weeklyWins = nextWeekWins,
            weekKey = baseWeekKey,
            monthlyWins = nextMonthWins,
            monthKey = baseMonthKey,
            publicVisible = true,
        )
    }

    /**
     * Merges a local stats snapshot with a cloud stats snapshot while preserving monotonic rules invariants.
     */
    fun mergeEntries(
        local: LeaderboardEntry,
        cloud: LeaderboardEntry,
        displayName: String,
        currentWeekKey: String = LeaderboardPeriodClock.utcWeekKey(),
        currentMonthKey: String = LeaderboardPeriodClock.utcMonthKey(),
    ): LeaderboardEntry {
        val mergedWins = maxOf(local.wins, cloud.wins).coerceIn(0, MAX_STAT)
        val mergedLosses = maxOf(local.losses, cloud.losses).coerceIn(0, MAX_STAT)
        val mergedGames = maxOf(local.gamesPlayed, cloud.gamesPlayed, mergedWins + mergedLosses).coerceIn(0, MAX_STAT)

        val targetWeek = maxOf(local.weekKey, cloud.weekKey, currentWeekKey)
        val mergedWeeklyWins = maxOf(
            if (local.weekKey == targetWeek) local.weeklyWins else 0,
            if (cloud.weekKey == targetWeek) cloud.weeklyWins else 0,
        ).coerceIn(0, mergedWins)

        val targetMonth = maxOf(local.monthKey, cloud.monthKey, currentMonthKey)
        val mergedMonthlyWins = maxOf(
            if (local.monthKey == targetMonth) local.monthlyWins else 0,
            if (cloud.monthKey == targetMonth) cloud.monthlyWins else 0,
        ).coerceIn(0, mergedWins)

        return LeaderboardEntry(
            id = cloud.id.ifBlank { local.id },
            userId = cloud.userId.ifBlank { local.userId },
            displayName = displayName.ifBlank { cloud.displayName }.ifBlank { local.displayName }.take(24),
            gamesPlayed = mergedGames,
            wins = mergedWins,
            losses = mergedLosses,
            weeklyWins = mergedWeeklyWins,
            weekKey = targetWeek,
            monthlyWins = mergedMonthlyWins,
            monthKey = targetMonth,
            publicVisible = true,
            createdAt = cloud.createdAt,
            updatedAt = cloud.updatedAt,
        )
    }

    fun valueForCategory(
        entry: LeaderboardEntry,
        category: LeaderboardCategory,
        currentWeekKey: String,
        currentMonthKey: String,
    ): Int = when (category) {
        LeaderboardCategory.GAMES_PLAYED -> entry.gamesPlayed
        LeaderboardCategory.MOST_WINS -> entry.wins
        LeaderboardCategory.MOST_LOSSES -> entry.losses
        LeaderboardCategory.WEEKLY_WINS -> effectiveWeeklyWins(entry, currentWeekKey)
        LeaderboardCategory.MONTHLY_WINS -> effectiveMonthlyWins(entry, currentMonthKey)
    }

    fun rankEntries(
        entries: List<LeaderboardEntry>,
        category: LeaderboardCategory,
        currentUid: String?,
        currentWeekKey: String = LeaderboardPeriodClock.utcWeekKey(),
        currentMonthKey: String = LeaderboardPeriodClock.utcMonthKey(),
    ): List<LeaderboardRankedRow> {
        val comparator = when (category) {
            LeaderboardCategory.GAMES_PLAYED -> compareByDescending<LeaderboardEntry> { it.gamesPlayed }
                .thenByDescending { it.wins }
                .thenBy { it.displayName.lowercase(Locale.US) }

            LeaderboardCategory.MOST_WINS -> compareByDescending<LeaderboardEntry> { it.wins }
                .thenByDescending { it.winRatePercent }
                .thenByDescending { it.gamesPlayed }
                .thenBy { it.displayName.lowercase(Locale.US) }

            LeaderboardCategory.MOST_LOSSES -> compareByDescending<LeaderboardEntry> { it.losses }
                .thenByDescending { it.gamesPlayed }
                .thenBy { it.displayName.lowercase(Locale.US) }

            LeaderboardCategory.WEEKLY_WINS -> compareByDescending<LeaderboardEntry> {
                effectiveWeeklyWins(it, currentWeekKey)
            }
                .thenByDescending { it.wins }
                .thenByDescending { it.gamesPlayed }
                .thenBy { it.displayName.lowercase(Locale.US) }

            LeaderboardCategory.MONTHLY_WINS -> compareByDescending<LeaderboardEntry> {
                effectiveMonthlyWins(it, currentMonthKey)
            }
                .thenByDescending { it.wins }
                .thenByDescending { it.gamesPlayed }
                .thenBy { it.displayName.lowercase(Locale.US) }
        }

        val sorted = entries.sortedWith(comparator)
        return sorted.mapIndexed { idx, entry ->
            LeaderboardRankedRow(
                rank = idx + 1,
                entry = entry,
                primaryValue = valueForCategory(entry, category, currentWeekKey, currentMonthKey),
                isCurrentUser = !currentUid.isNullOrBlank() && entry.userId == currentUid,
            )
        }
    }
}
