package com.example.game.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.game.model.ClueStatus
import com.example.game.model.SuspectState
import com.example.game.model.Trait
import com.example.ui.theme.BrassGold
import com.example.ui.theme.ClueGreen
import com.example.ui.theme.ClueGreenLight
import com.example.ui.theme.ClueRed
import com.example.ui.theme.ClueRedLight
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.FoxRusset
import com.example.ui.theme.ParchmentCream
import com.example.ui.theme.ParchmentWarm
import com.example.ui.theme.WalnutMuted

@Composable
fun SuspectDetailDialog(
    suspectState: SuspectState,
    decodedTraits: Map<Trait, ClueStatus>,
    canAccuse: Boolean = true,
    onToggleRuleOut: () -> Unit,
    onAccuse: () -> Unit,
    onDismiss: () -> Unit,
) {
    val suspect = suspectState.suspect
    var confirmingAccusation by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ParchmentCream,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(2.dp, BrassGold, RoundedCornerShape(24.dp)),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = suspect.name,
                            style = MaterialTheme.typography.headlineMedium,
                            color = EspressoInk,
                        )
                        Text(
                            text = suspect.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = WalnutMuted,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_suspect_detail"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close suspect details",
                            tint = EspressoInk,
                        )
                    }
                }

                FoxPortrait(
                    suspect = suspect,
                    isRuledOut = suspectState.isRuledOut,
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .aspectRatio(1f),
                )

                // Trait breakdown list
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    suspect.traits.forEach { trait ->
                        val status = decodedTraits[trait] ?: ClueStatus.UNKNOWN
                        val rowBg = when (status) {
                            ClueStatus.PRESENT -> ClueGreenLight
                            ClueStatus.ABSENT -> ClueRedLight
                            ClueStatus.UNKNOWN -> ParchmentWarm
                        }
                        val statusColor = when (status) {
                            ClueStatus.PRESENT -> ClueGreen
                            ClueStatus.ABSENT -> ClueRed
                            ClueStatus.UNKNOWN -> WalnutMuted
                        }
                        val statusLabel = when (status) {
                            ClueStatus.PRESENT -> "Match"
                            ClueStatus.ABSENT -> "Conflict"
                            ClueStatus.UNKNOWN -> "Unknown"
                        }
                        val statusIcon = when (status) {
                            ClueStatus.PRESENT -> Icons.Rounded.Check
                            ClueStatus.ABSENT -> Icons.Rounded.Close
                            ClueStatus.UNKNOWN -> Icons.Rounded.HelpOutline
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(rowBg)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TraitVectorIcon(trait = trait, size = 24.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = trait.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = EspressoInk,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = statusIcon,
                                    contentDescription = statusLabel,
                                    tint = statusColor,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = statusColor,
                                )
                            }
                        }
                    }
                }

                if (confirmingAccusation) {
                    Surface(
                        color = ClueRedLight,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Final Accusation! Are you sure ${suspect.name} stole the pie?",
                                style = MaterialTheme.typography.labelMedium,
                                color = ClueRed,
                                textAlign = TextAlign.Center,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { confirmingAccusation = false },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text("Wait", color = EspressoInk)
                                }
                                Button(
                                    onClick = onAccuse,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("confirm_accuse_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ClueRed,
                                        contentColor = ParchmentCream,
                                    ),
                                ) {
                                    Text("Accuse!")
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                onToggleRuleOut()
                                onDismiss()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("toggle_rule_out_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(
                                imageVector = if (suspectState.isRuledOut) Icons.Rounded.Restore else Icons.Rounded.Close,
                                contentDescription = null,
                                tint = EspressoInk,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (suspectState.isRuledOut) "Keep" else "Rule Out",
                                color = EspressoInk,
                            )
                        }

                        Button(
                            onClick = { confirmingAccusation = true },
                            enabled = canAccuse,
                            modifier = Modifier
                                .weight(1.25f)
                                .height(48.dp)
                                .testTag("accuse_suspect_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (suspectState.isRuledOut) WalnutMuted else FoxRusset,
                                contentColor = ParchmentCream,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Gavel,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Accuse!", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HowToPlayDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ParchmentCream,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(2.dp, BrassGold, RoundedCornerShape(24.dp)),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "How to Play",
                        style = MaterialTheme.typography.headlineMedium,
                        color = EspressoInk,
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close rules", tint = EspressoInk)
                    }
                }

                RuleItem(
                    badge = "1",
                    title = "Pick Your Action",
                    body = "Choose Search Clues (aim for 3 Paw Prints) or Reveal Suspects (aim for 3 Eyes).",
                )
                RuleItem(
                    badge = "2",
                    title = "Roll Up to 3 Times",
                    body = "Matching dice lock automatically! If you miss all 3 rolls, the guilty fox sneaks closer to the den.",
                )
                RuleItem(
                    badge = "3",
                    title = "Decode Clues",
                    body = "Move onto a green clue tile to slide it into the Clue Decoder. Green means the culprit wears it; Red means they do not.",
                )
                RuleItem(
                    badge = "4",
                    title = "Rule Out & Accuse",
                    body = "Eliminate suspects whose outfits conflict with clues. When you know who did it, tap them and press Accuse!",
                )

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ForestGreen,
                        contentColor = ParchmentCream,
                    ),
                ) {
                    Text("Got It!")
                }
            }
        }
    }
}

@Composable
private fun RuleItem(badge: String, title: String, body: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            color = BrassGold,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.size(28.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(badge, style = MaterialTheme.typography.labelLarge, color = EspressoInk)
            }
        }
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, color = EspressoInk)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = WalnutMuted)
        }
    }
}
