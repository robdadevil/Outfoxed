package com.example.game.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SentimentDissatisfied
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.game.leaderboard.LeaderboardCalculator
import com.example.game.leaderboard.LeaderboardCategory
import com.example.game.leaderboard.LeaderboardPeriodClock
import com.example.game.leaderboard.LeaderboardRankedRow
import com.example.game.leaderboard.LeaderboardUiState
import com.example.game.multiplayer.GoogleSignInButton
import com.example.game.multiplayer.OnlineNameSource
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.BrassGoldLight
import com.example.ui.theme.ClueGreen
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.ForestGreenDeep
import com.example.ui.theme.FoxRusset
import com.example.ui.theme.ParchmentCream
import com.example.ui.theme.ParchmentDark
import com.example.ui.theme.ParchmentWarm
import com.example.ui.theme.WalnutMuted

@Composable
fun LeaderboardDialog(
    state: LeaderboardUiState,
    isSignedIn: Boolean,
    currentUid: String?,
    publicDisplayName: String = "Detective",
    nameSource: OnlineNameSource = OnlineNameSource.DEFAULT,
    isPlayGamesConfigured: Boolean = false,
    onSyncPlayGamesName: () -> Unit = {},
    onSelectCategory: (LeaderboardCategory) -> Unit,
    onRefresh: () -> Unit,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val rows = remember(state.entries, state.selectedCategory, currentUid, state.currentWeekKey, state.currentMonthKey) {
        state.rankedRows(currentUid)
    }
    val myRank = remember(rows) { rows.firstOrNull { it.isCurrentUser }?.rank }
    val localWeekWins = LeaderboardCalculator.effectiveWeeklyWins(state.localStats, state.currentWeekKey)
    val localMonthWins = LeaderboardCalculator.effectiveMonthlyWins(state.localStats, state.currentMonthKey)

    val periodHint = when (state.selectedCategory) {
        LeaderboardCategory.GAMES_PLAYED -> "Total matches completed"
        LeaderboardCategory.MOST_WINS -> "All-time foxes caught"
        LeaderboardCategory.MOST_LOSSES -> "All-time escapes & wrong accusations"
        LeaderboardCategory.WEEKLY_WINS -> LeaderboardPeriodClock.formatWeekLabel(state.currentWeekKey)
        LeaderboardCategory.MONTHLY_WINS -> LeaderboardPeriodClock.formatMonthLabel(state.currentMonthKey)
    }

    val pulseTransition = rememberInfiniteTransition(label = "live_dot_pulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "live_dot_alpha",
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ParchmentCream,
            tonalElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .widthIn(max = 560.dp)
                .heightIn(max = 680.dp)
                .border(2.dp, BrassGoldBright, RoundedCornerShape(24.dp))
                .testTag("leaderboard_dialog"),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ForestGreenDeep)
                        .padding(start = 18.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(ForestGreen)
                                    .border(1.5.dp, BrassGoldBright, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Leaderboard,
                                    contentDescription = null,
                                    tint = BrassGoldBright,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "Leaderboard",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = ParchmentCream,
                                    )
                                    if (isSignedIn) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = ClueGreen.copy(alpha = if (state.isLiveConnected) 0.28f else 0.16f),
                                            modifier = Modifier.border(
                                                1.dp,
                                                if (state.isLiveConnected) ClueGreen else BrassGold.copy(alpha = 0.5f),
                                                RoundedCornerShape(10.dp),
                                            ),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .alpha(if (state.isLiveConnected) dotAlpha else 0.6f)
                                                        .clip(CircleShape)
                                                        .background(if (state.isLiveConnected) ClueGreen else BrassGoldBright),
                                                )
                                                Text(
                                                    text = if (state.isLiveConnected) "LIVE" else "SYNC",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (state.isLiveConnected) ParchmentCream else BrassGoldLight,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = periodHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BrassGoldLight.copy(alpha = 0.85f),
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isSignedIn) {
                                IconButton(
                                    onClick = onRefresh,
                                    modifier = Modifier.testTag("leaderboard_refresh_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Refresh leaderboard",
                                        tint = BrassGoldBright,
                                    )
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("leaderboard_close_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close leaderboard",
                                    tint = ParchmentCream,
                                )
                            }
                        }
                    }
                }

                // Body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Personal Summary Ribbon
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ForestGreen,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, BrassGold.copy(alpha = 0.65f), RoundedCornerShape(14.dp)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PersonalStatChip("Rank", myRank?.let { "#$it" } ?: "—", highlight = true)
                            PersonalStatChip("Played", "${state.localStats.gamesPlayed}")
                            PersonalStatChip("Wins", "${state.localStats.wins}")
                            PersonalStatChip("Losses", "${state.localStats.losses}")
                            PersonalStatChip("Week", "$localWeekWins")
                            PersonalStatChip("Month", "$localMonthWins")
                        }
                    }

                    // Public Identity / Privacy Strip (Play Games gamer tag vs anonymous tag)
                    if (isSignedIn) {
                        val usingPlayGames = nameSource == OnlineNameSource.PLAY_GAMES
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (usingPlayGames) ClueGreen.copy(alpha = 0.14f) else ParchmentWarm,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (usingPlayGames) ClueGreen.copy(alpha = 0.5f) else BrassGold.copy(alpha = 0.4f),
                                    RoundedCornerShape(12.dp),
                                )
                                .testTag("leaderboard_identity_strip"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = if (usingPlayGames) Icons.Rounded.SportsEsports else Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = if (usingPlayGames) ClueGreen else ForestGreen,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = if (usingPlayGames) {
                                            "Play Games tag: $publicDisplayName"
                                        } else {
                                            "Shown as $publicDisplayName (real name hidden)"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EspressoInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (!usingPlayGames && isPlayGamesConfigured) {
                                    TextButton(
                                        onClick = onSyncPlayGamesName,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        colors = ButtonDefaults.textButtonColors(contentColor = ForestGreen),
                                        modifier = Modifier.testTag("leaderboard_sync_play_games_button"),
                                    ) {
                                        Text(
                                            text = "Link Tag",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 5 Scrollable Category Tabs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        LeaderboardCategory.entries.forEach { category ->
                            val selected = category == state.selectedCategory
                            val icon = categoryIcon(category)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) ForestGreenDeep else ParchmentWarm,
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        width = if (selected) 1.8.dp else 1.dp,
                                        color = if (selected) BrassGoldBright else BrassGold.copy(alpha = 0.45f),
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    .clickable { onSelectCategory(category) }
                                    .testTag("leaderboard_tab_${category.name.lowercase()}"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) BrassGoldBright else WalnutMuted,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = category.shortLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) ParchmentCream else EspressoInk,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    // Content Area
                    if (!isSignedIn) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ParchmentWarm,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, BrassGold.copy(alpha = 0.55f), RoundedCornerShape(16.dp)),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = null,
                                    tint = BrassGold,
                                    modifier = Modifier.size(34.dp),
                                )
                                Text(
                                    text = "Join the Live Global Leaderboard",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = EspressoInk,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = "Your local stats are saved on this device. Sign in with Google to compare games played, wins, losses, weekly wins, and monthly wins live with other detectives.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WalnutMuted,
                                    textAlign = TextAlign.Center,
                                )
                                GoogleSignInButton(
                                    onAuthSuccess = onAuthSuccess,
                                    onAuthError = onAuthError,
                                )
                            }
                        }
                    } else if (state.errorMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ParchmentWarm,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, FoxRusset.copy(alpha = 0.6f), RoundedCornerShape(14.dp)),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = state.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = FoxRusset,
                                    textAlign = TextAlign.Center,
                                )
                                TextButton(
                                    onClick = onRefresh,
                                    colors = ButtonDefaults.textButtonColors(contentColor = ForestGreen),
                                ) {
                                    Text("Retry")
                                }
                            }
                        }
                    } else if (state.isLoading && rows.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = ForestGreen)
                        }
                    } else if (rows.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = categoryIcon(state.selectedCategory),
                                    contentDescription = null,
                                    tint = BrassGold,
                                    modifier = Modifier.size(34.dp),
                                )
                                Text(
                                    text = "No ranked detectives yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = EspressoInk,
                                )
                                Text(
                                    text = "Finish a match to claim the #1 spot on the live board!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WalnutMuted,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 180.dp, max = 330.dp)
                                .testTag("leaderboard_list"),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(
                                items = rows,
                                key = { it.entry.userId.ifBlank { "row_${it.rank}" } },
                            ) { row ->
                                LeaderboardRowCard(
                                    row = row,
                                    category = state.selectedCategory,
                                )
                            }
                        }
                    }

                    Text(
                        text = "Updates live • Weekly resets Monday UTC • Monthly resets 1st UTC",
                        style = MaterialTheme.typography.labelSmall,
                        color = WalnutMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun PersonalStatChip(
    label: String,
    value: String,
    highlight: Boolean = false,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            color = if (highlight) BrassGoldBright else ParchmentCream,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ParchmentCream.copy(alpha = 0.72f),
        )
    }
}

@Composable
private fun LeaderboardRowCard(
    row: LeaderboardRankedRow,
    category: LeaderboardCategory,
) {
    val badgeBg = when (row.rank) {
        1 -> Color(0xFFE6B14A) // Gold
        2 -> Color(0xFFC8CDD2) // Silver
        3 -> Color(0xFFCD8B5B) // Bronze
        else -> ParchmentDark
    }
    val badgeTextColor = if (row.rank <= 3) EspressoInk else WalnutMuted
    val containerColor = when {
        row.isCurrentUser -> BrassGoldLight
        row.rank == 1 -> ParchmentWarm
        else -> Color.White.copy(alpha = 0.65f)
    }
    val borderColor = if (row.isCurrentUser) BrassGoldBright else BrassGold.copy(alpha = 0.3f)
    val unitLabel = when (category) {
        LeaderboardCategory.GAMES_PLAYED -> "played"
        LeaderboardCategory.MOST_WINS -> "wins"
        LeaderboardCategory.MOST_LOSSES -> "losses"
        LeaderboardCategory.WEEKLY_WINS -> "wk wins"
        LeaderboardCategory.MONTHLY_WINS -> "mo wins"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .border(if (row.isCurrentUser) 1.8.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
            .testTag("leaderboard_row_${row.rank}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${row.rank}",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = badgeTextColor,
                    fontWeight = FontWeight.Bold,
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = row.entry.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = EspressoInk,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (row.isCurrentUser) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ForestGreen,
                        ) {
                            Text(
                                text = "YOU",
                                style = MaterialTheme.typography.labelSmall,
                                color = BrassGoldBright,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                Text(
                    text = "${row.entry.wins}W – ${row.entry.losses}L • ${row.entry.winRatePercent}% win • ${row.entry.gamesPlayed} played",
                    style = MaterialTheme.typography.labelSmall,
                    color = WalnutMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${row.primaryValue}",
                    style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (category == LeaderboardCategory.MOST_LOSSES) FoxRusset else ForestGreenDeep,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = unitLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = WalnutMuted,
                )
            }
        }
    }
}

private fun categoryIcon(category: LeaderboardCategory): ImageVector = when (category) {
    LeaderboardCategory.GAMES_PLAYED -> Icons.Rounded.SportsEsports
    LeaderboardCategory.MOST_WINS -> Icons.Rounded.EmojiEvents
    LeaderboardCategory.MOST_LOSSES -> Icons.Rounded.SentimentDissatisfied
    LeaderboardCategory.WEEKLY_WINS -> Icons.Rounded.DateRange
    LeaderboardCategory.MONTHLY_WINS -> Icons.Rounded.CalendarMonth
}
