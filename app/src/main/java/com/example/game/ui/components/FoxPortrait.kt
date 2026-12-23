package com.example.game.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.game.model.Suspect
import com.example.game.model.Trait
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.FoxRusset
import com.example.ui.theme.ParchmentCream
import com.example.ui.theme.ParchmentWarm
import com.example.ui.theme.SlateTeal
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Illustrated storybook fox suspect portrait whose drawn accessories match
 * the suspect's exact 3 traits with zero overlap collisions.
 */
@Composable
fun FoxPortrait(
    suspect: Suspect,
    modifier: Modifier = Modifier,
    isRuledOut: Boolean = false,
) {
    val bgTop = if (isRuledOut) Color(0xFFD5CFC3) else ParchmentWarm
    val bgBottom = if (isRuledOut) Color(0xFFC1BBB0) else Color(0xFFEBD9B8)
    val traitsList = suspect.traits.joinToString(", ") { it.displayName }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
            .border(1.dp, if (isRuledOut) Color.Gray.copy(alpha = 0.4f) else BrassGold.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .semantics { contentDescription = "Portrait of ${suspect.name} wearing $traitsList" },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.50f
            val stroke = (w * 0.022f).coerceAtLeast(1.2f)
            val ink = EspressoInk.copy(alpha = if (isRuledOut) 0.45f else 0.85f)

            val fur = if (isRuledOut) suspect.furColor.copy(alpha = 0.5f) else suspect.furColor
            val furDark = if (isRuledOut) suspect.furShadow.copy(alpha = 0.45f) else suspect.furShadow
            val cream = if (isRuledOut) ParchmentCream.copy(alpha = 0.65f) else suspect.furHighlight
            val vest = if (isRuledOut) suspect.vestColor.copy(alpha = 0.45f) else suspect.vestColor

            // Soft vignette arch behind portrait
            drawCircle(
                color = if (isRuledOut) Color.White.copy(alpha = 0.16f) else Color(0xFFFDF8EC),
                radius = w * 0.42f,
                center = Offset(cx, h * 0.48f),
            )

            // Back accessory: Umbrella (left side) or Cane (right side)
            if (Trait.UMBRELLA in suspect.traits) {
                val uColor = if (isRuledOut) SlateTeal.copy(alpha = 0.5f) else SlateTeal
                val canopy = Path().apply {
                    moveTo(w * 0.02f, h * 0.46f)
                    quadraticTo(w * 0.18f, h * 0.18f, w * 0.36f, h * 0.46f)
                    close()
                }
                drawPath(canopy, color = uColor)
                drawPath(canopy, color = ink, style = Stroke(stroke))
                drawLine(ink, Offset(w * 0.19f, h * 0.31f), Offset(w * 0.19f, h * 0.80f), stroke * 1.15f, StrokeCap.Round)
            }

            if (Trait.CANE in suspect.traits) {
                val caneColor = if (isRuledOut) Color(0xFF7B4121).copy(alpha = 0.5f) else Color(0xFF7B4121)
                val cane = Path().apply {
                    moveTo(w * 0.78f, h * 0.46f)
                    cubicTo(w * 0.78f, h * 0.31f, w * 0.94f, h * 0.31f, w * 0.93f, h * 0.46f)
                    lineTo(w * 0.85f, h * 0.94f)
                }
                drawPath(cane, color = caneColor, style = Stroke(stroke * 2.1f, cap = StrokeCap.Round))
            }

            // Shoulders / Vest
            val body = Path().apply {
                moveTo(w * 0.10f, h * 1.02f)
                quadraticTo(w * 0.14f, h * 0.68f, cx, h * 0.66f)
                quadraticTo(w * 0.86f, h * 0.68f, w * 0.90f, h * 1.02f)
                close()
            }
            drawPath(body, color = vest)
            drawPath(body, color = ink, style = Stroke(stroke))

            // White shirt V-front
            val shirt = Path().apply {
                moveTo(cx - w * 0.14f, h * 0.68f)
                lineTo(cx, h * 0.95f)
                lineTo(cx + w * 0.14f, h * 0.68f)
                close()
            }
            drawPath(shirt, color = ParchmentCream.copy(alpha = if (isRuledOut) 0.5f else 0.95f))

            // Briefcase held at lower right
            if (Trait.BRIEFCASE in suspect.traits) {
                val bagColor = if (isRuledOut) Color(0xFF8C562C).copy(alpha = 0.5f) else Color(0xFF8C562C)
                drawArc(
                    color = bagColor,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.68f, h * 0.64f),
                    size = Size(w * 0.16f, h * 0.12f),
                    style = Stroke(stroke * 1.2f),
                )
                drawRoundRect(
                    color = bagColor,
                    topLeft = Offset(w * 0.60f, h * 0.70f),
                    size = Size(w * 0.34f, h * 0.25f),
                    cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
                )
                drawRoundRect(
                    color = ink,
                    topLeft = Offset(w * 0.60f, h * 0.70f),
                    size = Size(w * 0.34f, h * 0.25f),
                    cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
                    style = Stroke(stroke * 0.9f),
                )
                drawRect(
                    color = BrassGoldBright,
                    topLeft = Offset(w * 0.74f, h * 0.79f),
                    size = Size(w * 0.06f, h * 0.05f),
                )
            }

            // Ears (tuck slightly lower if wearing Top Hat)
            val earTopY = if (Trait.TOP_HAT in suspect.traits) h * 0.22f else h * 0.12f
            val leftEar = Path().apply {
                moveTo(w * 0.24f, h * 0.44f)
                lineTo(w * 0.21f, earTopY)
                lineTo(w * 0.41f, h * 0.32f)
                close()
            }
            val rightEar = Path().apply {
                moveTo(w * 0.76f, h * 0.44f)
                lineTo(w * 0.79f, earTopY)
                lineTo(w * 0.59f, h * 0.32f)
                close()
            }
            drawPath(leftEar, color = furDark)
            drawPath(rightEar, color = furDark)
            drawPath(leftEar, color = ink, style = Stroke(stroke, join = StrokeJoin.Round))
            drawPath(rightEar, color = ink, style = Stroke(stroke, join = StrokeJoin.Round))

            val innerLeft = Path().apply {
                moveTo(w * 0.28f, h * 0.40f)
                lineTo(w * 0.25f, earTopY + h * 0.08f)
                lineTo(w * 0.37f, h * 0.33f)
                close()
            }
            val innerRight = Path().apply {
                moveTo(w * 0.72f, h * 0.40f)
                lineTo(w * 0.75f, earTopY + h * 0.08f)
                lineTo(w * 0.63f, h * 0.33f)
                close()
            }
            drawPath(innerLeft, color = suspect.earInnerColor.copy(alpha = if (isRuledOut) 0.5f else 1f))
            drawPath(innerRight, color = suspect.earInnerColor.copy(alpha = if (isRuledOut) 0.5f else 1f))

            // Head shape (classic storybook diamond-oval fox face)
            val head = Path().apply {
                moveTo(cx, h * 0.72f)
                quadraticTo(w * 0.17f, h * 0.60f, w * 0.23f, h * 0.38f)
                quadraticTo(cx, h * 0.24f, w * 0.77f, h * 0.38f)
                quadraticTo(w * 0.83f, h * 0.60f, cx, h * 0.72f)
                close()
            }
            drawPath(head, color = fur)

            // Cheek fluff in warm cream
            val leftCheek = Path().apply {
                moveTo(cx, h * 0.72f)
                quadraticTo(w * 0.20f, h * 0.62f, w * 0.21f, h * 0.49f)
                quadraticTo(w * 0.38f, h * 0.50f, cx, h * 0.61f)
                close()
            }
            val rightCheek = Path().apply {
                moveTo(cx, h * 0.72f)
                quadraticTo(w * 0.80f, h * 0.62f, w * 0.79f, h * 0.49f)
                quadraticTo(w * 0.62f, h * 0.50f, cx, h * 0.61f)
                close()
            }
            drawPath(leftCheek, color = cream)
            drawPath(rightCheek, color = cream)
            drawPath(head, color = ink, style = Stroke(stroke, join = StrokeJoin.Round))

            // Eyes & Nose
            val eyeY = h * 0.47f
            drawCircle(color = ink, radius = w * 0.036f, center = Offset(w * 0.38f, eyeY))
            drawCircle(color = ink, radius = w * 0.036f, center = Offset(w * 0.62f, eyeY))
            drawCircle(color = Color.White, radius = w * 0.013f, center = Offset(w * 0.37f, eyeY - w * 0.01f))
            drawCircle(color = Color.White, radius = w * 0.013f, center = Offset(w * 0.61f, eyeY - w * 0.01f))
            drawOval(color = ink, topLeft = Offset(cx - w * 0.045f, h * 0.61f), size = Size(w * 0.09f, h * 0.055f))

            // Subtle smile whiskers
            drawLine(ink.copy(alpha = 0.45f), Offset(w * 0.28f, h * 0.58f), Offset(w * 0.16f, h * 0.56f), stroke * 0.6f)
            drawLine(ink.copy(alpha = 0.45f), Offset(w * 0.72f, h * 0.58f), Offset(w * 0.84f, h * 0.56f), stroke * 0.6f)

            // TOP HAT (sits neatly above ears/forehead)
            if (Trait.TOP_HAT in suspect.traits) {
                val hatColor = if (isRuledOut) Color(0xFF4A4440) else Color(0xFF231D24)
                drawRoundRect(
                    color = hatColor,
                    topLeft = Offset(w * 0.31f, h * 0.04f),
                    size = Size(w * 0.38f, h * 0.25f),
                    cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
                )
                drawRect(
                    color = if (isRuledOut) Color.Gray else BrassGoldBright,
                    topLeft = Offset(w * 0.31f, h * 0.22f),
                    size = Size(w * 0.38f, h * 0.045f),
                )
                drawRoundRect(
                    color = hatColor,
                    topLeft = Offset(w * 0.20f, h * 0.26f),
                    size = Size(w * 0.60f, h * 0.058f),
                    cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
                )
            }

            // GLASSES (disjoint from MONOCLE)
            if (Trait.GLASSES in suspect.traits) {
                val gStroke = Stroke(width = stroke * 1.15f)
                val lensColor = Color(0x44C8EDF5)
                val r = w * 0.095f
                drawCircle(lensColor, r, Offset(w * 0.38f, eyeY))
                drawCircle(lensColor, r, Offset(w * 0.62f, eyeY))
                drawCircle(ink, r, Offset(w * 0.38f, eyeY), style = gStroke)
                drawCircle(ink, r, Offset(w * 0.62f, eyeY), style = gStroke)
                drawLine(ink, Offset(w * 0.475f, eyeY), Offset(w * 0.525f, eyeY), stroke * 1.15f)
            }

            // MONOCLE (disjoint from GLASSES)
            if (Trait.MONOCLE in suspect.traits) {
                val brass = if (isRuledOut) BrassGold.copy(alpha = 0.5f) else BrassGoldBright
                val r = w * 0.105f
                drawCircle(Color(0x55C8EDF5), r, Offset(w * 0.62f, eyeY))
                drawCircle(brass, r, Offset(w * 0.62f, eyeY), style = Stroke(stroke * 1.35f))
                val chain = Path().apply {
                    moveTo(w * 0.725f, eyeY + r * 0.2f)
                    quadraticTo(w * 0.84f, h * 0.58f, w * 0.70f, h * 0.72f)
                }
                drawPath(chain, color = brass, style = Stroke(stroke * 0.7f))
            }

            // NECKLACE (pearls draped around collar)
            if (Trait.NECKLACE in suspect.traits) {
                val count = 7
                for (i in 0 until count) {
                    val t = i.toFloat() / (count - 1)
                    val angle = (22.0 + t * 136.0) * PI / 180.0
                    val px = cx + (cos(angle) * w * 0.20f).toFloat()
                    val py = h * 0.69f + (sin(angle) * h * 0.14f).toFloat()
                    drawCircle(color = Color(0xFFFFFCF3), radius = w * 0.032f, center = Offset(px, py))
                    drawCircle(color = ink.copy(alpha = 0.5f), radius = w * 0.032f, center = Offset(px, py), style = Stroke(stroke * 0.5f))
                }
            }

            // SCARF (disjoint from BOWTIE)
            if (Trait.SCARF in suspect.traits) {
                val scarfColor = if (isRuledOut) FoxRusset.copy(alpha = 0.5f) else FoxRusset
                drawRoundRect(
                    color = scarfColor,
                    topLeft = Offset(w * 0.24f, h * 0.67f),
                    size = Size(w * 0.52f, h * 0.10f),
                    cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
                )
                drawRoundRect(
                    color = scarfColor,
                    topLeft = Offset(w * 0.54f, h * 0.74f),
                    size = Size(w * 0.14f, h * 0.22f),
                    cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
                )
                drawLine(ParchmentCream.copy(alpha = 0.8f), Offset(w * 0.54f, h * 0.87f), Offset(w * 0.68f, h * 0.87f), stroke * 1.1f)
            }

            // BOWTIE (disjoint from SCARF)
            if (Trait.BOWTIE in suspect.traits) {
                val bowColor = if (isRuledOut) SlateTeal.copy(alpha = 0.5f) else SlateTeal
                val left = Path().apply {
                    moveTo(cx, h * 0.75f)
                    lineTo(cx - w * 0.15f, h * 0.68f)
                    lineTo(cx - w * 0.15f, h * 0.82f)
                    close()
                }
                val right = Path().apply {
                    moveTo(cx, h * 0.75f)
                    lineTo(cx + w * 0.15f, h * 0.68f)
                    lineTo(cx + w * 0.15f, h * 0.82f)
                    close()
                }
                drawPath(left, bowColor)
                drawPath(right, bowColor)
                drawCircle(BrassGoldBright, w * 0.035f, Offset(cx, h * 0.75f))
            }

            // FLOWER on left lapel
            if (Trait.FLOWER in suspect.traits) {
                val fCenter = Offset(w * 0.29f, h * 0.81f)
                val petal = if (isRuledOut) Color(0xFFE8A838).copy(alpha = 0.55f) else Color(0xFFF2B63D)
                for (i in 0 until 6) {
                    val angle = (i * 60.0) * PI / 180.0
                    drawCircle(
                        color = petal,
                        radius = w * 0.042f,
                        center = Offset(
                            fCenter.x + (cos(angle) * w * 0.068f).toFloat(),
                            fCenter.y + (sin(angle) * w * 0.068f).toFloat(),
                        ),
                    )
                }
                drawCircle(Color(0xFF7B4A23), w * 0.04f, fCenter)
            }

            // WATCH pinned on chest
            if (Trait.WATCH in suspect.traits) {
                val wCenter = Offset(w * 0.44f, h * 0.88f)
                drawCircle(if (isRuledOut) BrassGold.copy(alpha = 0.5f) else BrassGoldBright, w * 0.072f, wCenter)
                drawCircle(ParchmentCream, w * 0.052f, wCenter)
                drawLine(ink, wCenter, Offset(wCenter.x, wCenter.y - w * 0.036f), stroke * 0.7f)
                drawLine(ink, wCenter, Offset(wCenter.x + w * 0.028f, wCenter.y + w * 0.01f), stroke * 0.7f)
            }

            // GLOVES tucked up at bottom left
            if (Trait.GLOVES in suspect.traits) {
                val gloveColor = if (isRuledOut) ParchmentCream.copy(alpha = 0.6f) else Color(0xFFFFFDF8)
                drawOval(gloveColor, Offset(w * 0.14f, h * 0.82f), Size(w * 0.16f, h * 0.17f))
                drawOval(ink, Offset(w * 0.14f, h * 0.82f), Size(w * 0.16f, h * 0.17f), style = Stroke(stroke * 0.85f))
                drawLine(ink, Offset(w * 0.20f, h * 0.83f), Offset(w * 0.20f, h * 0.90f), stroke * 0.55f)
                drawLine(ink, Offset(w * 0.24f, h * 0.83f), Offset(w * 0.24f, h * 0.90f), stroke * 0.55f)
            }
        }
    }
}
