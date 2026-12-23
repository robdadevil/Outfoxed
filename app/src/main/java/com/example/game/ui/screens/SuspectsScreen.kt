package com.example.game.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.game.model.ClueStatus
import com.example.game.model.GameState
import com.example.game.model.SuspectState
import com.example.game.model.Trait
import com.example.game.model.TurnPhase
import com.example.game.ui.components.FoxHeadToken
import com.example.game.ui.components.FoxPortrait
import com.example.game.ui.components.TraitVectorIcon
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.ClueGreen
import com.example.ui.theme.ClueGreenLight
import com.example.ui.theme.ClueRed
import com.example.ui.theme.ClueRedLight
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.ForestGreenDeep
import com.example.ui.theme.ParchmentCream
import com.example.ui.theme.ParchmentWarm
import com.example.ui.theme.SlateTeal
import com.example.ui.theme.WalnutMuted

@Composable
fun SuspectsScreen(
    game: GameState,
    isMyTurn: Boolean = true,
    onSuspectClick: (String) -> Unit,
    onAutoRuleOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isRevealing = game.phase == TurnPhase.REVEALING_SUSPECTS && isMyTurn
    val remoteRevealing = game.phase == TurnPhase.REVEALING_SUSPECTS && !isMyTurn
    val hasConflictsToClear = game.suspects.any {
        it.isRevealed && !it.isRuledOut && game.conflictsWithDecodedClues(it.suspect)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Header strip
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isRevealing) SlateTeal else ParchmentCream.copy(alpha = 0.94f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .border(
                        width = if (isRevealing) 2.dp else 1.dp,
                        color = if (isRevealing) BrassGoldBright else BrassGold.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(16.dp),
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            isRevealing -> "Tap ${game.suspectsToReveal} Face-Down ${if (game.suspectsToReveal == 1) "Card" else "Cards"}"
                            remoteRevealing -> "${game.currentDetective?.name ?: "Teammate"} is flipping cards..."
                            else -> "${game.activeSuspectCount} Active • ${game.revealedSuspectCount}/16 Revealed"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isRevealing) ParchmentCream else EspressoInk,
                    )
                    Text(
                        text = if (isRevealing) {
                            "Reveal suspects to check their outfits against clues"
                        } else {
                            "Tap any revealed fox to rule out or inspect"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isRevealing) ParchmentCream.copy(alpha = 0.85f) else WalnutMuted,
                    )
                }

                if (!isRevealing && hasConflictsToClear) {
                    Button(
                        onClick = onAutoRuleOut,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ForestGreen,
                            contentColor = ParchmentCream,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("auto_rule_out_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixHigh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Clear", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Responsive 2/3/4 column suspect grid
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val cols = when {
                maxWidth >= 680.dp -> 4
                maxWidth >= 480.dp -> 3
                else -> 2
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(cols),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(game.suspects, key = { it.suspect.id }) { suspectState ->
                    val hasConflict = suspectState.isRevealed &&
                        !suspectState.isRuledOut &&
                        game.conflictsWithDecodedClues(suspectState.suspect)
                    SuspectCard(
                        suspectState = suspectState,
                        decodedTraits = game.decodedTraits,
                        isFlipPrompt = isRevealing && !suspectState.isRevealed,
                        hasClueConflict = hasConflict,
                        onClick = { onSuspectClick(suspectState.suspect.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SuspectCard(
    suspectState: SuspectState,
    decodedTraits: Map<Trait, ClueStatus>,
    isFlipPrompt: Boolean,
    hasClueConflict: Boolean,
    onClick: () -> Unit,
) {
    val suspect = suspectState.suspect

    if (!suspectState.isRevealed) {
        // Ornate face-down suspect card back
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.84f)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            if (isFlipPrompt) SlateTeal else ForestGreen,
                            ForestGreenDeep,
                        )
                    )
                )
                .border(
                    width = if (isFlipPrompt) 2.5.dp else 1.5.dp,
                    color = if (isFlipPrompt) BrassGoldBright else BrassGold.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(16.dp),
                )
                .clickable(enabled = isFlipPrompt, onClick = onClick)
                .padding(10.dp)
                .testTag("suspect_card_hidden_${suspect.id}"),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(11.dp))
                    .border(1.dp, BrassGold.copy(alpha = 0.4f), RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FoxHeadToken(
                        size = 44.dp,
                        furColor = if (isFlipPrompt) BrassGoldBright else BrassGold.copy(alpha = 0.7f),
                    )
                    if (isFlipPrompt) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(BrassGoldBright)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Visibility,
                                contentDescription = "Tap to reveal suspect",
                                tint = EspressoInk,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "Tap to Flip",
                                style = MaterialTheme.typography.labelSmall,
                                color = EspressoInk,
                            )
                        }
                    } else {
                        Text(
                            text = "Unknown",
                            style = MaterialTheme.typography.labelSmall,
                            color = ParchmentCream.copy(alpha = 0.6f),
                        )
                    }
                }
            }
        }
    } else {
        // Revealed Fox Portrait Card
        val cardBg = if (suspectState.isRuledOut) Color(0xFFDAD4C8) else ParchmentCream
        val borderColor = when {
            suspectState.isRuledOut -> Color.Gray.copy(alpha = 0.4f)
            hasClueConflict -> ClueRed.copy(alpha = 0.75f)
            else -> BrassGold
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .border(if (hasClueConflict) 2.dp else 1.5.dp, borderColor, RoundedCornerShape(16.dp))
                .clickable(onClick = onClick)
                .testTag("suspect_card_${suspect.id}"),
            color = cardBg,
            tonalElevation = if (suspectState.isRuledOut) 0.dp else 4.dp,
        ) {
            Box {
                Column(
                    modifier = Modifier.padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FoxPortrait(
                        suspect = suspect,
                        isRuledOut = suspectState.isRuledOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.08f),
                    )

                    Text(
                        text = suspect.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (suspectState.isRuledOut) WalnutMuted else EspressoInk,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textDecoration = if (suspectState.isRuledOut) TextDecoration.LineThrough else null,
                        textAlign = TextAlign.Center,
                    )

                    // Row of 3 Trait Icon Pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    ) {
                        suspect.traits.forEach { trait ->
                            val status = decodedTraits[trait] ?: ClueStatus.UNKNOWN
                            val bg = when (status) {
                                ClueStatus.PRESENT -> ClueGreenLight
                                ClueStatus.ABSENT -> ClueRedLight
                                ClueStatus.UNKNOWN -> ParchmentWarm
                            }
                            val ring = when (status) {
                                ClueStatus.PRESENT -> ClueGreen
                                ClueStatus.ABSENT -> ClueRed
                                ClueStatus.UNKNOWN -> BrassGold.copy(alpha = 0.4f)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(bg)
                                    .border(1.dp, ring, RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                TraitVectorIcon(trait = trait, size = 20.dp)
                            }
                        }
                    }
                }

                // Corner stamp badge for Cleared or Conflict
                if (suspectState.isRuledOut) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .clip(CircleShape)
                            .background(WalnutMuted)
                            .size(22.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Ruled out",
                            tint = ParchmentCream,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                } else if (hasClueConflict) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(ClueRed)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "Conflict",
                            style = MaterialTheme.typography.labelSmall,
                            color = ParchmentCream,
                        )
                    }
                } else if (decodedTraits.values.any { it != ClueStatus.UNKNOWN }) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .clip(CircleShape)
                            .background(ClueGreen)
                            .size(20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Matches decoded clues",
                            tint = ParchmentCream,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
        }
    }
}
