package com.example.game.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.game.model.ClueStatus
import com.example.game.model.Trait
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.ClueGreen
import com.example.ui.theme.ClueGreenLight
import com.example.ui.theme.ClueRed
import com.example.ui.theme.ClueRedLight
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.ParchmentCream
import com.example.ui.theme.ParchmentWarm
import com.example.ui.theme.WalnutMuted

@Composable
fun ClueDecoderDialog(
    trait: Trait,
    isRevealed: Boolean,
    status: ClueStatus,
    isMyTurn: Boolean = true,
    onReveal: () -> Unit,
    onDismiss: () -> Unit,
) {
    var sliderProgress by remember(trait) { mutableFloatStateOf(0f) }
    val shutterFraction by animateFloatAsState(
        targetValue = if (isRevealed) 1f else sliderProgress,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "decoder_shutter",
    )

    Dialog(
        onDismissRequest = { if (isRevealed) onDismiss() },
        properties = DialogProperties(dismissOnBackPress = isRevealed, dismissOnClickOutside = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ParchmentCream,
            tonalElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(2.5.dp, BrassGold, RoundedCornerShape(24.dp)),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Clue Decoder",
                    style = MaterialTheme.typography.headlineMedium,
                    color = EspressoInk,
                )
                Text(
                    text = trait.clueHint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = WalnutMuted,
                )

                // Vintage Decoder Window
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(144.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF472C1B), Color(0xFF2B1B12))
                            )
                        )
                        .border(2.dp, BrassGoldBright, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // Left: Trait Card Slot
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(114.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ParchmentWarm)
                                .border(1.5.dp, BrassGold.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                                .padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            TraitVectorIcon(trait = trait, size = 50.dp)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = trait.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = EspressoInk,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        // Right: Peek Hole Shutter Window
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        !isRevealed -> Color(0xFF1F140E)
                                        status == ClueStatus.PRESENT -> ClueGreenLight
                                        else -> ClueRedLight
                                    }
                                )
                                .border(3.dp, BrassGoldBright, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isRevealed) {
                                this@Column.AnimatedVisibility(
                                    visible = true,
                                    enter = scaleIn(spring(dampingRatio = 0.5f)) + fadeIn(),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (status == ClueStatus.PRESENT) ClueGreen else ClueRed
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = if (status == ClueStatus.PRESENT) {
                                                Icons.Rounded.Check
                                            } else {
                                                Icons.Rounded.Close
                                            },
                                            contentDescription = if (status == ClueStatus.PRESENT) {
                                                "Culprit has this trait"
                                            } else {
                                                "Culprit does not have this trait"
                                            },
                                            tint = ParchmentCream,
                                            modifier = Modifier.size(38.dp),
                                        )
                                    }
                                }
                            } else {
                                // Sliding brass shutter cover
                                Box(
                                    modifier = Modifier
                                        .size(88.dp)
                                        .offset(x = (shutterFraction * 72f).dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.radialGradient(
                                                listOf(Color(0xFF9F2A2A), Color(0xFF5D1818))
                                            )
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LockOpen,
                                        contentDescription = "Locked decoder lens",
                                        tint = BrassGoldBright.copy(alpha = 0.85f),
                                        modifier = Modifier.size(32.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                if (!isRevealed) {
                    if (isMyTurn) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Slide the brass tab or tap to reveal",
                                style = MaterialTheme.typography.labelMedium,
                                color = WalnutMuted,
                            )
                            Slider(
                                value = sliderProgress,
                                onValueChange = { value ->
                                    sliderProgress = value
                                    if (value >= 0.88f) onReveal()
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = BrassGoldBright,
                                    activeTrackColor = BrassGold,
                                    inactiveTrackColor = ParchmentWarm,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("decoder_slider"),
                            )
                            Button(
                                onClick = onReveal,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("decode_reveal_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BrassGold,
                                    contentColor = EspressoInk,
                                ),
                            ) {
                                Text("Slide to Decode", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    } else {
                        Text(
                            text = "Waiting for the active detective to slide the decoder...",
                            style = MaterialTheme.typography.labelMedium,
                            color = WalnutMuted,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    val isMatch = status == ClueStatus.PRESENT
                    Surface(
                        color = if (isMatch) ClueGreenLight else ClueRedLight,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (isMatch) {
                                "MATCH! The guilty fox wears a ${trait.displayName}."
                            } else {
                                "NO MATCH. Rule out suspects with a ${trait.displayName}."
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isMatch) ClueGreen else ClueRed,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                    if (isMyTurn) {
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("decoder_done_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ForestGreen,
                                contentColor = ParchmentCream,
                            ),
                        ) {
                            Text("Record Clue & Continue", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        Text(
                            text = "Continuing shortly...",
                            style = MaterialTheme.typography.labelMedium,
                            color = WalnutMuted,
                        )
                    }
                }
            }
        }
    }
}
