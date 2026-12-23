package com.example.game.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.ClueRed
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.ForestGreenDeep
import com.example.ui.theme.FoxRusset
import com.example.ui.theme.ParchmentCream
import com.example.ui.theme.ParchmentWarm
import kotlin.math.roundToInt

@Composable
fun FoxTrackBar(
    foxPosition: Int,
    trackLength: Int,
    modifier: Modifier = Modifier,
) {
    val progress by animateFloatAsState(
        targetValue = (foxPosition.toFloat() / trackLength.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow),
        label = "fox_track_progress",
    )
    val danger = foxPosition >= trackLength - 3

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = ForestGreenDeep.copy(alpha = 0.88f),
        tonalElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier
                .border(
                    width = 1.dp,
                    color = if (danger) ClueRed.copy(alpha = 0.8f) else BrassGold.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(16.dp),
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FoxHeadToken(size = 18.dp, furColor = if (danger) ClueRed else FoxRusset)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (danger) "Fox nearing the den!" else "Fox Escape Track",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (danger) Color(0xFFFFB4AB) else ParchmentCream,
                    )
                }
                Text(
                    text = "$foxPosition / $trackLength",
                    style = MaterialTheme.typography.labelMedium,
                    color = BrassGoldBright,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                val trackWidthPx = constraints.maxWidth.toFloat()
                val tokenSizeDp = 24.dp
                val tokenPx = with(androidx.compose.ui.platform.LocalDensity.current) { tokenSizeDp.toPx() }
                val usablePx = (trackWidthPx - tokenPx).coerceAtLeast(1f)

                // Track background rail
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f)),
                ) {
                    // Danger trail fill
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(10.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(BrassGold, FoxRusset, ClueRed)
                                )
                            ),
                    )
                }

                // Stepping stone dots
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (step in 0..trackLength) {
                        val reached = step <= foxPosition
                        Box(
                            modifier = Modifier
                                .size(if (step % 3 == 0) 6.dp else 4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (reached) ParchmentCream else Color.White.copy(alpha = 0.35f)
                                ),
                        )
                    }
                }

                // Foxhole Den at end
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(ParchmentWarm)
                        .border(1.5.dp, FoxRusset, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Home,
                        contentDescription = "Foxhole den",
                        tint = EspressoInk,
                        modifier = Modifier.size(14.dp),
                    )
                }

                // Moving Fox Token
                Box(
                    modifier = Modifier
                        .offset { IntOffset((progress * usablePx).roundToInt(), 0) }
                        .size(tokenSizeDp)
                        .clip(CircleShape)
                        .background(ParchmentCream)
                        .border(2.dp, if (danger) ClueRed else FoxRusset, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    FoxHeadToken(size = 16.dp, furColor = FoxRusset)
                }
            }
        }
    }
}
