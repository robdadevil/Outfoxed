package com.example.game.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.game.model.GameOutcome
import com.example.game.model.GameState
import com.example.game.ui.components.FoxPortrait
import com.example.game.ui.components.TraitVectorIcon
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.ClueGreen
import com.example.ui.theme.ClueRed
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.ParchmentCream
import com.example.ui.theme.ParchmentWarm
import com.example.ui.theme.WalnutMuted

@Composable
fun GameOverDialog(
    game: GameState,
    onPlayAgain: () -> Unit,
    onReturnToTitle: () -> Unit,
) {
    val won = game.outcome == GameOutcome.WON
    val culprit = game.culprit
    val accused = game.accusedSuspect
    val artworkRes = if (won) R.drawable.img_case_solved else R.drawable.img_fox_den
    val titleText = when (game.outcome) {
        GameOutcome.WON -> "Case Solved!"
        GameOutcome.LOST_FOX_ESCAPED -> "Fox Escaped!"
        GameOutcome.LOST_WRONG_ACCUSATION -> "Wrong Fox!"
        GameOutcome.ONGOING -> ""
    }
    val subtitleText = when (game.outcome) {
        GameOutcome.WON -> "Brilliant deduction! You caught ${culprit?.name ?: "the thief"} before they reached the den."
        GameOutcome.LOST_FOX_ESCAPED -> "The sly culprit disappeared into the foxhole."
        GameOutcome.LOST_WRONG_ACCUSATION -> "${accused?.name ?: "That suspect"} was innocent! The real culprit slipped away."
        GameOutcome.ONGOING -> ""
    }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ParchmentCream,
            tonalElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(2.5.dp, if (won) BrassGoldBright else ClueRed, RoundedCornerShape(24.dp)),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.5.dp, BrassGold, RoundedCornerShape(16.dp)),
                ) {
                    Image(
                        painter = painterResource(id = artworkRes),
                        contentDescription = titleText,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                                )
                            ),
                    )
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.headlineLarge,
                        color = ParchmentCream,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp),
                    )
                }

                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = WalnutMuted,
                    textAlign = TextAlign.Center,
                )

                if (culprit != null) {
                    Surface(
                        color = ParchmentWarm,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            FoxPortrait(
                                suspect = culprit,
                                modifier = Modifier
                                    .width(86.dp)
                                    .aspectRatio(1f),
                            )
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = if (won) "CAUGHT CULPRIT" else "REAL CULPRIT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (won) ClueGreen else ClueRed,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = culprit.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = EspressoInk,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    culprit.traits.forEach { trait ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(ParchmentCream)
                                                .border(1.dp, BrassGold.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                                .padding(4.dp),
                                        ) {
                                            TraitVectorIcon(trait = trait, size = 20.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatChip(label = "Turns", value = "${game.turnNumber}", modifier = Modifier.weight(1f))
                    StatChip(label = "Clues", value = "${game.decodedCount}/12", modifier = Modifier.weight(1f))
                    StatChip(label = "Fox", value = "${game.foxPosition}/${game.foxTrackLength}", modifier = Modifier.weight(1f))
                }

                Button(
                    onClick = onPlayAgain,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("play_again_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ForestGreen,
                        contentColor = ParchmentCream,
                    ),
                ) {
                    Text("Play Again", style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = onReturnToTitle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("main_menu_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("Main Menu", color = EspressoInk)
                }
            }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = ParchmentWarm,
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = EspressoInk)
            Text(label, style = MaterialTheme.typography.labelSmall, color = WalnutMuted)
        }
    }
}
