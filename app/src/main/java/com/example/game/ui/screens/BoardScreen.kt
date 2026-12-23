package com.example.game.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.logic.BoardLayout
import com.example.game.model.ClueStatus
import com.example.game.model.ClueTile
import com.example.game.model.Detective
import com.example.game.model.GameState
import com.example.game.model.GridPos
import com.example.game.model.TurnAction
import com.example.game.model.TurnPhase
import com.example.game.ui.components.DiceAndActionPanel
import com.example.game.ui.components.TraitVectorIcon
import com.example.ui.theme.BoardClueTile
import com.example.ui.theme.BoardSquareGold
import com.example.ui.theme.BoardTileEven
import com.example.ui.theme.BoardTileOdd
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.ClueGreen
import com.example.ui.theme.ClueGreenLight
import com.example.ui.theme.ClueRed
import com.example.ui.theme.ClueRedLight
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.ParchmentCream
import com.example.ui.theme.WalnutMuted

@Composable
fun BoardScreen(
    game: GameState,
    isMyTurn: Boolean = true,
    onTileClick: (GridPos) -> Unit,
    onChooseAction: (TurnAction) -> Unit,
    onRollDice: () -> Unit,
    onAcknowledgeFox: () -> Unit,
    onFinishTurnEarly: () -> Unit,
    onOpenSuspectsTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activePos = game.currentDetective?.position
    val reachable = remember(activePos, game.remainingSteps, game.phase, isMyTurn) {
        if (isMyTurn && game.phase == TurnPhase.MOVING_DETECTIVE && activePos != null) {
            BoardLayout.reachablePositions(activePos, game.remainingSteps)
        } else emptySet()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Wooden-framed 5x5 Town Board
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF4A2E1B), Color(0xFF2E1B10))
                    )
                )
                .border(2.dp, BrassGold, RoundedCornerShape(20.dp))
                .padding(8.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (row in 0 until BoardLayout.GRID_SIZE) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        for (col in 0 until BoardLayout.GRID_SIZE) {
                            val pos = GridPos(row, col)
                            val clue = game.clueTiles.firstOrNull { it.position == pos }
                            val pawnsHere = game.detectives.filter { it.position == pos }
                            val isReachable = pos in reachable
                            val isCenter = pos == BoardLayout.TOWN_SQUARE

                            BoardCell(
                                pos = pos,
                                clue = clue,
                                pawns = pawnsHere,
                                activeDetectiveIndex = game.currentDetectiveIndex,
                                isCenter = isCenter,
                                isReachable = isReachable,
                                onClick = { if (isReachable) onTileClick(pos) },
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f),
                            )
                        }
                    }
                }
            }
        }

        // Dice & Action Controls
        DiceAndActionPanel(
            game = game,
            isMyTurn = isMyTurn,
            onChooseAction = onChooseAction,
            onRollDice = onRollDice,
            onAcknowledgeFox = onAcknowledgeFox,
            onFinishTurnEarly = onFinishTurnEarly,
            onOpenSuspectsTab = onOpenSuspectsTab,
        )

        // Decoded Clues Quick Strip
        DecodedCluesStrip(game = game)

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun BoardCell(
    pos: GridPos,
    clue: ClueTile?,
    pawns: List<Detective>,
    activeDetectiveIndex: Int,
    isCenter: Boolean,
    isReachable: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val baseBg = when {
        isCenter -> BoardSquareGold
        clue != null && !clue.isCollected -> BoardClueTile
        clue != null && clue.matchesCulprit == true -> ClueGreenLight
        clue != null && clue.matchesCulprit == false -> ClueRedLight
        (pos.row + pos.col) % 2 == 0 -> BoardTileEven
        else -> BoardTileOdd
    }
    val cellBg by animateColorAsState(
        targetValue = if (isReachable) Color(0xFFFFF3CC) else baseBg,
        label = "cell_bg",
    )
    val borderColor = when {
        isReachable -> BrassGoldBright
        isCenter -> BrassGold
        clue != null && !clue.isCollected -> ForestGreen.copy(alpha = 0.55f)
        else -> EspressoInk.copy(alpha = 0.14f)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(cellBg)
            .border(if (isReachable) 2.5.dp else 1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(enabled = isReachable, onClick = onClick)
            .testTag("board_cell_${pos.row}_${pos.col}"),
        contentAlignment = Alignment.Center,
    ) {
        if (isCenter && pawns.isEmpty()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = "Town Square",
                    tint = BrassGold,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Square",
                    fontSize = 8.sp,
                    color = WalnutMuted,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        if (clue != null) {
            if (!clue.isCollected) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(2.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(ForestGreen),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Uncollected clue at ${clue.landmark}",
                            tint = BrassGoldBright,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Text(
                        text = clue.landmark,
                        fontSize = 7.5.sp,
                        lineHeight = 9.sp,
                        color = EspressoInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Medium,
                    )
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    TraitVectorIcon(trait = clue.trait, size = 20.dp)
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(if (clue.matchesCulprit == true) ClueGreen else ClueRed),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (clue.matchesCulprit == true) Icons.Rounded.Check else Icons.Rounded.Close,
                            contentDescription = null,
                            tint = ParchmentCream,
                            modifier = Modifier.size(8.dp),
                        )
                    }
                }
            }
        }

        if (isReachable && clue == null && pawns.isEmpty()) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(BrassGold.copy(alpha = 0.65f)),
            )
        }

        // Render detective pawns sitting on this tile
        if (pawns.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp),
                contentAlignment = Alignment.BottomEnd,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy((-6).dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    pawns.forEach { pawn ->
                        val isActive = pawn.index == activeDetectiveIndex
                        Box(
                            modifier = Modifier
                                .size(if (isActive) 22.dp else 18.dp)
                                .clip(CircleShape)
                                .background(pawn.color)
                                .border(
                                    width = if (isActive) 2.dp else 1.2.dp,
                                    color = if (isActive) BrassGoldBright else ParchmentCream,
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${pawn.index + 1}",
                                fontSize = if (isActive) 10.sp else 8.sp,
                                color = ParchmentCream,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DecodedCluesStrip(game: GameState) {
    val decoded = game.decodedTraits.entries.filter { it.value != ClueStatus.UNKNOWN }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = ParchmentCream.copy(alpha = 0.94f),
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, BrassGold.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Decoded Clues",
                    style = MaterialTheme.typography.titleSmall,
                    color = EspressoInk,
                )
                Text(
                    text = "${decoded.size} / 12",
                    style = MaterialTheme.typography.labelMedium,
                    color = WalnutMuted,
                )
            }
            if (decoded.isEmpty()) {
                Text(
                    text = "Land on green magnifying tiles to decode traits.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WalnutMuted,
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    decoded.forEach { (trait, status) ->
                        val isMatch = status == ClueStatus.PRESENT
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isMatch) ClueGreenLight else ClueRedLight)
                                .border(
                                    1.dp,
                                    if (isMatch) ClueGreen.copy(alpha = 0.6f) else ClueRed.copy(alpha = 0.5f),
                                    RoundedCornerShape(10.dp),
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TraitVectorIcon(trait = trait, size = 16.dp)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = trait.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isMatch) ClueGreen else ClueRed,
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Icon(
                                imageVector = if (isMatch) Icons.Rounded.Check else Icons.Rounded.Close,
                                contentDescription = null,
                                tint = if (isMatch) ClueGreen else ClueRed,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
