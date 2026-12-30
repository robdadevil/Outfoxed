package com.example.game.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.SavedSearch
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.game.achievements.AchievementId
import com.example.game.achievements.AchievementRecord
import com.example.game.achievements.AchievementSnapshot
import com.example.ui.theme.BerryPlum
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.BrassGoldLight
import com.example.ui.theme.ClueGreen
import com.example.ui.theme.ClueGreenLight
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.ForestGreenDeep
import com.example.ui.theme.ForestGreenLight
import com.example.ui.theme.FoxRusset
import com.example.ui.theme.ParchmentCream
import com.example.ui.theme.ParchmentDark
import com.example.ui.theme.ParchmentWarm
import com.example.ui.theme.SlateTeal
import com.example.ui.theme.WalnutMuted
import java.text.DateFormat
import java.util.Date

fun AchievementId.icon(): ImageVector = when (this) {
    AchievementId.OUTFOXED_THE_FOX -> Icons.Rounded.Verified
    AchievementId.OUTFOXED_BY_FOX -> Icons.Rounded.Pets
    AchievementId.ALL_CLUES_FOUND -> Icons.Rounded.SavedSearch
    AchievementId.SUSPECTS_RULED_OUT -> Icons.Rounded.FactCheck
    AchievementId.NO_CLUES_VICTORY -> Icons.Rounded.Psychology
}

fun AchievementId.accentColor(): Color = when (this) {
    AchievementId.OUTFOXED_THE_FOX -> ClueGreen
    AchievementId.OUTFOXED_BY_FOX -> FoxRusset
    AchievementId.ALL_CLUES_FOUND -> SlateTeal
    AchievementId.SUSPECTS_RULED_OUT -> ForestGreenLight
    AchievementId.NO_CLUES_VICTORY -> BerryPlum
}

@Composable
fun AchievementBadgeMedallion(
    achievementId: AchievementId,
    unlocked: Boolean,
    size: Dp = 52.dp,
    modifier: Modifier = Modifier,
) {
    val accent = achievementId.accentColor()
    val outerBrush = if (unlocked) {
        Brush.linearGradient(listOf(BrassGoldBright, BrassGold))
    } else {
        Brush.linearGradient(listOf(ParchmentDark, ParchmentDark.copy(alpha = 0.7f)))
    }
    val innerColor = if (unlocked) accent else Color(0xFFC5BDAF)
    val iconTint = if (unlocked) ParchmentCream else EspressoInk.copy(alpha = 0.45f)

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(outerBrush)
            .padding(3.5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size - 7.dp)
                .clip(CircleShape)
                .background(innerColor)
                .border(
                    width = 1.dp,
                    color = if (unlocked) ParchmentCream.copy(alpha = 0.65f) else WalnutMuted.copy(alpha = 0.25f),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (unlocked) achievementId.icon() else Icons.Rounded.Lock,
                contentDescription = if (unlocked) achievementId.title else "${achievementId.title} locked",
                tint = iconTint,
                modifier = Modifier.size(size * 0.46f),
            )
        }
    }
}

@Composable
fun AchievementsDialog(
    snapshot: AchievementSnapshot,
    isCloudSynced: Boolean,
    onDismiss: () -> Unit,
) {
    val progress = if (snapshot.totalCount > 0) {
        snapshot.unlockedCount.toFloat() / snapshot.totalCount.toFloat()
    } else 0f

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ParchmentCream,
            tonalElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(2.dp, BrassGold, RoundedCornerShape(24.dp)),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(ForestGreen),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = BrassGoldBright,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.achievements_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = EspressoInk,
                            )
                            Text(
                                text = "${snapshot.unlockedCount} of ${snapshot.totalCount} badges earned",
                                style = MaterialTheme.typography.bodySmall,
                                color = WalnutMuted,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_achievements_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close achievements",
                            tint = EspressoInk,
                        )
                    }
                }

                // Summary Progress Bar
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ForestGreenDeep,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Detective Trophy Case",
                                style = MaterialTheme.typography.labelLarge,
                                color = BrassGoldBright,
                            )
                            if (isCloudSynced) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudDone,
                                        contentDescription = "Synced to your Google account",
                                        tint = ClueGreenLight,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "Synced",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ClueGreenLight,
                                    )
                                }
                            } else {
                                Text(
                                    text = "Saved locally",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ParchmentCream.copy(alpha = 0.72f),
                                )
                            }
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            color = BrassGoldBright,
                            trackColor = ParchmentCream.copy(alpha = 0.2f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                        )
                    }
                }

                // Scrollable badge list
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    snapshot.orderedRecords.forEach { record ->
                        AchievementCard(record = record)
                    }
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("achievements_done_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ForestGreen,
                        contentColor = ParchmentCream,
                    ),
                ) {
                    Text("Done", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun AchievementCard(record: AchievementRecord) {
    val dateFormatter = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
    val bgColor = if (record.unlocked) BrassGoldLight.copy(alpha = 0.7f) else ParchmentWarm
    val borderColor = if (record.unlocked) BrassGold else ParchmentDark
    val target = record.id.targetProgress

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        modifier = Modifier
            .fillMaxWidth()
            .border(if (record.unlocked) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(16.dp))
            .testTag("achievement_card_${record.id.name.lowercase()}"),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AchievementBadgeMedallion(
                achievementId = record.id,
                unlocked = record.unlocked,
                size = 50.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = record.id.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (record.unlocked) EspressoInk else WalnutMuted,
                        fontWeight = FontWeight.Bold,
                    )
                    if (record.unlocked) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Unlocked",
                            tint = ClueGreen,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Text(
                    text = record.id.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = WalnutMuted,
                )
                if (record.unlocked) {
                    val detailText = buildString {
                        if (record.unlockedAtMillis > 0L) {
                            append("Earned ")
                            append(dateFormatter.format(Date(record.unlockedAtMillis)))
                        } else {
                            append("Unlocked")
                        }
                        if (record.timesUnlocked > 1) {
                            append(" • ${record.timesUnlocked}×")
                        }
                    }
                    Text(
                        text = detailText,
                        style = MaterialTheme.typography.labelSmall,
                        color = record.id.accentColor(),
                        fontWeight = FontWeight.SemiBold,
                    )
                } else if (target != null && record.bestProgress > 0) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LinearProgressIndicator(
                            progress = { (record.bestProgress.toFloat() / target).coerceIn(0f, 1f) },
                            color = record.id.accentColor(),
                            trackColor = ParchmentDark,
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                        )
                        Text(
                            text = "Best ${record.bestProgress}/$target",
                            style = MaterialTheme.typography.labelSmall,
                            color = WalnutMuted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AchievementUnlockBanner(
    achievementId: AchievementId?,
    onClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = achievementId != null,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier,
    ) {
        val current = achievementId ?: return@AnimatedVisibility
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = ForestGreenDeep,
            tonalElevation = 12.dp,
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(2.dp, BrassGoldBright, RoundedCornerShape(18.dp))
                .clickable(onClick = onClick)
                .testTag("achievement_unlock_banner"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AchievementBadgeMedallion(
                    achievementId = current,
                    unlocked = true,
                    size = 42.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.achievement_unlocked),
                        style = MaterialTheme.typography.labelSmall,
                        color = BrassGoldBright,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = current.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = ParchmentCream,
                        fontWeight = FontWeight.Bold,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss achievement banner",
                        tint = ParchmentCream.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
