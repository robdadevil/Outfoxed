package com.example.game.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.model.Difficulty
import com.example.game.multiplayer.PlayMode
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.DetectiveColors
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.ForestGreenDeep
import com.example.ui.theme.ParchmentCream
import com.example.ui.theme.ParchmentWarm
import com.example.ui.theme.WalnutMuted

@Composable
fun TitleScreen(
    selectedPlayMode: PlayMode,
    selectedPlayerCount: Int,
    selectedDifficulty: Difficulty,
    onSelectPlayMode: (PlayMode) -> Unit,
    onSelectPlayerCount: (Int) -> Unit,
    onSelectDifficulty: (Difficulty) -> Unit,
    onStartLocalGame: () -> Unit,
    onOpenLobby: (PlayMode) -> Unit,
    onShowRules: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.img_parlor_table),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ForestGreenDeep.copy(alpha = 0.25f),
                            ForestGreenDeep.copy(alpha = 0.65f),
                        )
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Hero Artwork Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(22.dp))
                        .border(2.5.dp, BrassGoldBright, RoundedCornerShape(22.dp)),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_outfoxed),
                        contentDescription = "Cozy village square with a sneaky fox",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.42f),
                                    )
                                )
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp, start = 16.dp, end = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displayLarge,
                            color = ParchmentCream,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.tagline),
                    style = MaterialTheme.typography.titleMedium,
                    color = BrassGoldBright,
                    textAlign = TextAlign.Center,
                )

                // Setup Card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = ParchmentCream,
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, BrassGold, RoundedCornerShape(22.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // Play Mode Selector (Pass & Play / Wi-Fi / Online)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Play Mode",
                                style = MaterialTheme.typography.titleSmall,
                                color = EspressoInk,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                PlayMode.entries.forEach { mode ->
                                    val selected = mode == selectedPlayMode
                                    val icon = when (mode) {
                                        PlayMode.LOCAL -> Icons.Rounded.Group
                                        PlayMode.WIFI_LAN -> Icons.Rounded.Wifi
                                        PlayMode.ONLINE -> Icons.Rounded.Public
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(62.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (selected) ForestGreen else ParchmentWarm)
                                            .border(
                                                width = if (selected) 2.dp else 1.dp,
                                                color = if (selected) BrassGoldBright else BrassGold.copy(alpha = 0.4f),
                                                shape = RoundedCornerShape(12.dp),
                                            )
                                            .clickable { onSelectPlayMode(mode) }
                                            .testTag("play_mode_${mode.name.lowercase()}"),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = mode.label,
                                            tint = if (selected) BrassGoldBright else EspressoInk,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = mode.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) ParchmentCream else EspressoInk,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }

                        if (selectedPlayMode == PlayMode.LOCAL) {
                            // Player Count Selector for Pass & Play
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = stringResource(R.string.detectives_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = EspressoInk,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    (1..4).forEach { count ->
                                        val selected = count == selectedPlayerCount
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (selected) ForestGreen else ParchmentWarm)
                                                .border(
                                                    width = if (selected) 2.dp else 1.dp,
                                                    color = if (selected) BrassGoldBright else BrassGold.copy(alpha = 0.4f),
                                                    shape = RoundedCornerShape(12.dp),
                                                )
                                                .clickable { onSelectPlayerCount(count) }
                                                .testTag("player_count_$count"),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(RoundedCornerShape(5.dp))
                                                        .background(DetectiveColors[count - 1]),
                                                )
                                                Text(
                                                    text = "$count",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = if (selected) ParchmentCream else EspressoInk,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Difficulty Selector
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = stringResource(R.string.difficulty_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = EspressoInk,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Difficulty.entries.forEach { diff ->
                                        val selected = diff == selectedDifficulty
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (selected) ForestGreen else ParchmentWarm)
                                                .border(
                                                    width = if (selected) 2.dp else 1.dp,
                                                    color = if (selected) BrassGoldBright else BrassGold.copy(alpha = 0.4f),
                                                    shape = RoundedCornerShape(12.dp),
                                                )
                                                .clickable { onSelectDifficulty(diff) }
                                                .testTag("difficulty_${diff.name.lowercase()}"),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = diff.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) ParchmentCream else EspressoInk,
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = selectedDifficulty.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WalnutMuted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        } else {
                            Surface(
                                color = ParchmentWarm,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = if (selectedPlayMode == PlayMode.WIFI_LAN) {
                                        "Play with up to 4 phones or tablets on the same Wi-Fi network. No account or internet needed."
                                    } else {
                                        "Create or join a 6-character room code with up to 4 players anywhere over the internet. Sign in with Google to start."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WalnutMuted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }

                        Button(
                            onClick = {
                                if (selectedPlayMode == PlayMode.LOCAL) onStartLocalGame()
                                else onOpenLobby(selectedPlayMode)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("start_game_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrassGoldBright,
                                contentColor = EspressoInk,
                            ),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when (selectedPlayMode) {
                                    PlayMode.LOCAL -> stringResource(R.string.start_investigation)
                                    PlayMode.WIFI_LAN -> "Open Wi-Fi Lobby"
                                    PlayMode.ONLINE -> "Open Online Lobby"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        OutlinedButton(
                            onClick = onShowRules,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("how_to_play_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(
                                Icons.Rounded.HelpOutline,
                                contentDescription = null,
                                tint = EspressoInk,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.how_to_play),
                                color = EspressoInk,
                            )
                        }
                    }
                }
            }
        }
    }
}
