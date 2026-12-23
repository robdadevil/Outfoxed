package com.example.game.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.game.model.ClueStatus
import com.example.game.model.GameState
import com.example.game.model.Trait
import com.example.game.ui.components.TraitVectorIcon
import com.example.ui.theme.BrassGold
import com.example.ui.theme.ClueGreen
import com.example.ui.theme.ClueGreenLight
import com.example.ui.theme.ClueRed
import com.example.ui.theme.ClueRedLight
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.ParchmentCream
import com.example.ui.theme.ParchmentWarm
import com.example.ui.theme.WalnutMuted

@Composable
fun CluesScreen(
    game: GameState,
    modifier: Modifier = Modifier,
) {
    val allTraits = Trait.entries
    val rows = allTraits.chunked(3)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Clue Matrix Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ParchmentCream,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, BrassGold, RoundedCornerShape(20.dp)),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Evidence Board",
                        style = MaterialTheme.typography.headlineMedium,
                        color = EspressoInk,
                    )
                    Text(
                        text = "${game.decodedCount} / 12 Decoded",
                        style = MaterialTheme.typography.labelMedium,
                        color = WalnutMuted,
                    )
                }

                rows.forEach { rowTraits ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowTraits.forEach { trait ->
                            val status = game.decodedTraits[trait] ?: ClueStatus.UNKNOWN
                            ClueMatrixTile(
                                trait = trait,
                                status = status,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        // Case Log Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ParchmentCream,
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BrassGold.copy(alpha = 0.6f), RoundedCornerShape(20.dp)),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Detective's Log",
                    style = MaterialTheme.typography.titleLarge,
                    color = EspressoInk,
                )
                game.logs.take(12).forEach { entry ->
                    val dotColor = when {
                        entry.isSuccess -> ClueGreen
                        entry.isAlert -> ClueRed
                        else -> BrassGold
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ParchmentWarm.copy(alpha = 0.7f))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "T${entry.turn}",
                            style = MaterialTheme.typography.labelSmall,
                            color = WalnutMuted,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = entry.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = EspressoInk,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun ClueMatrixTile(
    trait: Trait,
    status: ClueStatus,
    modifier: Modifier = Modifier,
) {
    val bg = when (status) {
        ClueStatus.PRESENT -> ClueGreenLight
        ClueStatus.ABSENT -> ClueRedLight
        ClueStatus.UNKNOWN -> ParchmentWarm
    }
    val border = when (status) {
        ClueStatus.PRESENT -> ClueGreen
        ClueStatus.ABSENT -> ClueRed
        ClueStatus.UNKNOWN -> BrassGold.copy(alpha = 0.35f)
    }
    val label = when (status) {
        ClueStatus.PRESENT -> "HAS IT"
        ClueStatus.ABSENT -> "NOPE"
        ClueStatus.UNKNOWN -> "Unfound"
    }
    val badgeIcon = when (status) {
        ClueStatus.PRESENT -> Icons.Rounded.Check
        ClueStatus.ABSENT -> Icons.Rounded.Close
        ClueStatus.UNKNOWN -> Icons.Rounded.HelpOutline
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.5.dp, border, RoundedCornerShape(14.dp))
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TraitVectorIcon(trait = trait, size = 28.dp)
        Text(
            text = trait.displayName,
            style = MaterialTheme.typography.labelSmall,
            color = EspressoInk,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = badgeIcon,
                contentDescription = label,
                tint = if (status == ClueStatus.UNKNOWN) WalnutMuted else border,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (status == ClueStatus.UNKNOWN) WalnutMuted else border,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
