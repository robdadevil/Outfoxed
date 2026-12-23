package com.example.game.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.model.DieState
import com.example.game.model.GameState
import com.example.game.model.TurnAction
import com.example.game.model.TurnPhase
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.ClueGreen
import com.example.ui.theme.ClueRed
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.FoxRusset
import com.example.ui.theme.ParchmentCream
import com.example.ui.theme.ParchmentWarm
import com.example.ui.theme.SlateTeal
import com.example.ui.theme.WalnutMuted

@Composable
fun DiceAndActionPanel(
    game: GameState,
    isMyTurn: Boolean = true,
    onChooseAction: (TurnAction) -> Unit,
    onRollDice: () -> Unit,
    onAcknowledgeFox: () -> Unit,
    onFinishTurnEarly: () -> Unit,
    onOpenSuspectsTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeDetective = game.currentDetective

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = ParchmentCream,
        tonalElevation = 6.dp,
    ) {
        Column(
            modifier = Modifier
                .border(1.5.dp, BrassGold.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Turn Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (activeDetective != null) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(activeDetective.color)
                                .border(1.5.dp, EspressoInk.copy(alpha = 0.25f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${activeDetective.index + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ParchmentCream,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = "Turn ${game.turnNumber} • ${activeDetective?.name ?: "Detective"}",
                        style = MaterialTheme.typography.titleMedium,
                        color = EspressoInk,
                    )
                }

                if (game.phase == TurnPhase.ROLLING) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (i in 0 until game.maxRolls) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (i < game.rollsUsed) BrassGold else ParchmentWarm
                                    )
                                    .border(1.dp, BrassGold, CircleShape),
                            )
                        }
                    }
                }
            }

            // Status hint text
            Text(
                text = if (!isMyTurn && game.phase != TurnPhase.GAME_OVER) {
                    "Waiting for ${activeDetective?.name ?: "another detective"}... • ${game.statusBanner}"
                } else game.statusBanner,
                style = MaterialTheme.typography.bodyMedium,
                color = WalnutMuted,
            )

            when (game.phase) {
                TurnPhase.CHOOSE_ACTION -> {
                    val cluesLeft = game.clueTiles.any { !it.isCollected }
                    val hiddenSuspectsLeft = game.suspects.any { !it.isRevealed }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { onChooseAction(TurnAction.CLUES) },
                            enabled = isMyTurn && cluesLeft,
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("action_search_clues"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = FoxRusset,
                                contentColor = ParchmentCream,
                            ),
                        ) {
                            PawPrintIcon(size = 18.dp, color = ParchmentCream)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Clues",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }

                        Button(
                            onClick = { onChooseAction(TurnAction.SUSPECTS) },
                            enabled = isMyTurn && hiddenSuspectsLeft,
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("action_reveal_suspects"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SlateTeal,
                                contentColor = ParchmentCream,
                            ),
                        ) {
                            EyeClueIcon(size = 18.dp, color = ParchmentCream)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Suspects",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }

                TurnPhase.ROLLING -> {
                    DiceRow(dice = game.dice, rollSerial = game.rollSerial)
                    val targetLabel = if (game.chosenAction == TurnAction.CLUES) "3 Paw Prints" else "3 Eyes"
                    Button(
                        onClick = onRollDice,
                        enabled = isMyTurn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("roll_dice_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ForestGreen,
                            contentColor = ParchmentCream,
                        ),
                    ) {
                        Icon(Icons.Rounded.Casino, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (game.rollsUsed == 0) "Roll for $targetLabel"
                            else "Re-roll Unlocked (${game.maxRolls - game.rollsUsed} left)",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                TurnPhase.MOVING_DETECTIVE -> {
                    DiceRow(dice = game.dice, rollSerial = game.rollSerial)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            color = BrassGoldBright.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PawPrintIcon(size = 16.dp, color = FoxRusset)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${game.remainingSteps} ${if (game.remainingSteps == 1) "step" else "steps"} left",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EspressoInk,
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onFinishTurnEarly,
                            enabled = isMyTurn,
                            modifier = Modifier.testTag("finish_turn_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("End Move", color = EspressoInk)
                        }
                    }
                }

                TurnPhase.REVEALING_SUSPECTS -> {
                    DiceRow(dice = game.dice, rollSerial = game.rollSerial)
                    Button(
                        onClick = onOpenSuspectsTab,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("go_reveal_suspects_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SlateTeal,
                            contentColor = ParchmentCream,
                        ),
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (isMyTurn) "Flip ${game.suspectsToReveal} Face-Down ${if (game.suspectsToReveal == 1) "Suspect" else "Suspects"}"
                            else "View Suspects (${game.suspectsToReveal} left)"
                        )
                    }
                }

                TurnPhase.FOX_ADVANCING -> {
                    DiceRow(dice = game.dice, rollSerial = game.rollSerial)
                    Button(
                        onClick = onAcknowledgeFox,
                        enabled = isMyTurn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("acknowledge_fox_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ClueRed,
                            contentColor = ParchmentCream,
                        ),
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Fox Moved +${game.difficulty.foxStep} • Next Turn")
                    }
                }

                TurnPhase.DECODING_CLUE,
                TurnPhase.GAME_OVER -> Unit
            }
        }
    }
}

@Composable
private fun DiceRow(
    dice: List<DieState>,
    rollSerial: Int,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        dice.forEach { die ->
            DieTile(die = die, rollSerial = rollSerial)
        }
    }
}

@Composable
private fun DieTile(
    die: DieState,
    rollSerial: Int,
) {
    val rotation = remember { Animatable(0f) }
    val scale = remember { Animatable(1f) }

    LaunchedEffect(rollSerial) {
        if (rollSerial > 0 && !die.locked) {
            rotation.snapTo(if (die.index % 2 == 0) -14f else 14f)
            scale.snapTo(0.86f)
            rotation.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
        }
        if (rollSerial > 0) {
            scale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium))
        }
    }

    val borderColor = if (die.locked) ClueGreen else BrassGold.copy(alpha = 0.55f)
    val bgColor = if (die.locked) Color(0xFFEDF8F1) else Color(0xFFFFFCF3)

    Box(
        modifier = Modifier
            .size(66.dp)
            .graphicsLayer {
                rotationZ = rotation.value
                scaleX = scale.value
                scaleY = scale.value
            }
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(if (die.locked) 3.dp else 1.5.dp, borderColor, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) {
        when (val face = die.face) {
            null -> {
                Text(
                    text = "?",
                    style = MaterialTheme.typography.headlineMedium,
                    color = WalnutMuted.copy(alpha = 0.5f),
                )
            }
            else -> {
                if (face.isEye) {
                    EyeClueIcon(size = 36.dp, color = SlateTeal)
                } else if (face.pawCount == 1) {
                    PawPrintIcon(size = 32.dp, color = FoxRusset)
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PawPrintIcon(size = 24.dp, color = FoxRusset)
                        PawPrintIcon(size = 24.dp, color = FoxRusset)
                    }
                }
            }
        }
        if (die.locked) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(ClueGreen),
            )
        }
    }
}
