package com.example.game.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.game.model.Trait
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.FoxRusset
import com.example.ui.theme.ParchmentCream
import com.example.ui.theme.SlateTeal
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun TraitVectorIcon(
    trait: Trait,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tintOverride: Color? = null,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val ink = tintOverride ?: EspressoInk
        val strokeW = (w * 0.08f).coerceAtLeast(1.6f)
        val stroke = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (trait) {
            Trait.TOP_HAT -> {
                val fill = tintOverride ?: EspressoInk
                val band = tintOverride?.copy(alpha = 0.7f) ?: BrassGoldBright
                drawRoundRect(
                    color = fill,
                    topLeft = Offset(w * 0.24f, h * 0.14f),
                    size = Size(w * 0.52f, h * 0.56f),
                    cornerRadius = CornerRadius(w * 0.07f, w * 0.07f),
                )
                drawRect(
                    color = band,
                    topLeft = Offset(w * 0.24f, h * 0.52f),
                    size = Size(w * 0.52f, h * 0.11f),
                )
                drawRoundRect(
                    color = fill,
                    topLeft = Offset(w * 0.09f, h * 0.68f),
                    size = Size(w * 0.82f, h * 0.14f),
                    cornerRadius = CornerRadius(w * 0.07f, w * 0.07f),
                )
            }

            Trait.SCARF -> {
                val fill = tintOverride ?: FoxRusset
                drawRoundRect(
                    color = fill,
                    topLeft = Offset(w * 0.12f, h * 0.22f),
                    size = Size(w * 0.76f, h * 0.24f),
                    cornerRadius = CornerRadius(w * 0.1f, w * 0.1f),
                )
                drawRoundRect(
                    color = fill,
                    topLeft = Offset(w * 0.52f, h * 0.40f),
                    size = Size(w * 0.24f, h * 0.46f),
                    cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
                )
                drawLine(
                    color = if (tintOverride == null) ParchmentCream else tintOverride.copy(alpha = 0.5f),
                    start = Offset(w * 0.52f, h * 0.64f),
                    end = Offset(w * 0.76f, h * 0.64f),
                    strokeWidth = strokeW,
                )
                drawLine(
                    color = if (tintOverride == null) ParchmentCream else tintOverride.copy(alpha = 0.5f),
                    start = Offset(w * 0.18f, h * 0.34f),
                    end = Offset(w * 0.82f, h * 0.34f),
                    strokeWidth = strokeW * 0.7f,
                )
            }

            Trait.GLASSES -> {
                val r = w * 0.19f
                val cy = h * 0.52f
                drawCircle(
                    color = if (tintOverride == null) BrassGoldLightFill else Color.Transparent,
                    radius = r,
                    center = Offset(w * 0.27f, cy),
                )
                drawCircle(
                    color = if (tintOverride == null) BrassGoldLightFill else Color.Transparent,
                    radius = r,
                    center = Offset(w * 0.73f, cy),
                )
                drawCircle(color = ink, radius = r, center = Offset(w * 0.27f, cy), style = stroke)
                drawCircle(color = ink, radius = r, center = Offset(w * 0.73f, cy), style = stroke)
                drawLine(ink, Offset(w * 0.46f, cy - r * 0.15f), Offset(w * 0.54f, cy - r * 0.15f), strokeW)
                drawLine(ink, Offset(w * 0.08f, cy - r * 0.1f), Offset(w * 0.14f, h * 0.30f), strokeW * 0.85f)
                drawLine(ink, Offset(w * 0.92f, cy - r * 0.1f), Offset(w * 0.86f, h * 0.30f), strokeW * 0.85f)
            }

            Trait.MONOCLE -> {
                val brass = tintOverride ?: BrassGold
                val r = w * 0.27f
                val center = Offset(w * 0.48f, h * 0.42f)
                if (tintOverride == null) {
                    drawCircle(color = Color(0xFFDCEEF2), radius = r, center = center)
                }
                drawCircle(color = brass, radius = r, center = center, style = stroke)
                drawLine(
                    color = if (tintOverride == null) Color.White.copy(alpha = 0.7f) else Color.Transparent,
                    start = Offset(center.x - r * 0.45f, center.y - r * 0.2f),
                    end = Offset(center.x - r * 0.1f, center.y - r * 0.5f),
                    strokeWidth = strokeW * 0.7f,
                    cap = StrokeCap.Round,
                )
                val chain = Path().apply {
                    moveTo(center.x + r, center.y + r * 0.1f)
                    quadraticTo(w * 0.84f, h * 0.66f, w * 0.64f, h * 0.88f)
                }
                drawPath(chain, color = brass, style = Stroke(width = strokeW * 0.75f, cap = StrokeCap.Round))
            }

            Trait.BOWTIE -> {
                val fill = tintOverride ?: SlateTeal
                val left = Path().apply {
                    moveTo(w * 0.5f, h * 0.5f)
                    lineTo(w * 0.12f, h * 0.26f)
                    lineTo(w * 0.12f, h * 0.74f)
                    close()
                }
                val right = Path().apply {
                    moveTo(w * 0.5f, h * 0.5f)
                    lineTo(w * 0.88f, h * 0.26f)
                    lineTo(w * 0.88f, h * 0.74f)
                    close()
                }
                drawPath(left, color = fill)
                drawPath(right, color = fill)
                drawCircle(
                    color = if (tintOverride == null) BrassGoldBright else tintOverride,
                    radius = w * 0.11f,
                    center = Offset(w * 0.5f, h * 0.5f),
                )
            }

            Trait.FLOWER -> {
                val petalColor = tintOverride ?: Color(0xFFE8A838)
                val center = Offset(w * 0.5f, h * 0.46f)
                val petalDist = w * 0.22f
                for (i in 0 until 6) {
                    val angle = (i * 60.0) * PI / 180.0
                    val px = center.x + (cos(angle) * petalDist).toFloat()
                    val py = center.y + (sin(angle) * petalDist).toFloat()
                    drawCircle(color = petalColor, radius = w * 0.13f, center = Offset(px, py))
                }
                drawCircle(
                    color = if (tintOverride == null) Color(0xFF7B4A23) else tintOverride,
                    radius = w * 0.14f,
                    center = center,
                )
                drawLine(
                    color = if (tintOverride == null) Color(0xFF2D7A4D) else tintOverride,
                    start = Offset(w * 0.5f, h * 0.68f),
                    end = Offset(w * 0.5f, h * 0.90f),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round,
                )
            }

            Trait.UMBRELLA -> {
                val dome = tintOverride ?: SlateTeal
                val canopy = Path().apply {
                    moveTo(w * 0.10f, h * 0.50f)
                    quadraticTo(w * 0.50f, h * 0.04f, w * 0.90f, h * 0.50f)
                    close()
                }
                drawPath(canopy, color = dome)
                drawLine(ink, Offset(w * 0.50f, h * 0.15f), Offset(w * 0.50f, h * 0.78f), strokeW)
                drawArc(
                    color = ink,
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.50f, h * 0.68f),
                    size = Size(w * 0.18f, h * 0.18f),
                    style = stroke,
                )
            }

            Trait.CANE -> {
                val caneColor = tintOverride ?: Color(0xFF7B4121)
                val path = Path().apply {
                    moveTo(w * 0.34f, h * 0.30f)
                    cubicTo(w * 0.34f, h * 0.09f, w * 0.70f, h * 0.09f, w * 0.68f, h * 0.30f)
                    lineTo(w * 0.44f, h * 0.88f)
                }
                drawPath(path, color = caneColor, style = Stroke(width = strokeW * 1.45f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawCircle(
                    color = if (tintOverride == null) BrassGoldBright else caneColor,
                    radius = w * 0.07f,
                    center = Offset(w * 0.44f, h * 0.88f),
                )
            }

            Trait.NECKLACE -> {
                val pearl = tintOverride ?: Color(0xFFFFFCF3)
                val outline = tintOverride ?: EspressoInk.copy(alpha = 0.55f)
                val count = 7
                for (i in 0 until count) {
                    val t = i.toFloat() / (count - 1)
                    val angle = (20.0 + t * 140.0) * PI / 180.0
                    val px = w * 0.5f + (cos(angle) * w * 0.36f).toFloat()
                    val py = h * 0.34f + (sin(angle) * h * 0.36f).toFloat()
                    drawCircle(color = pearl, radius = w * 0.095f, center = Offset(px, py))
                    if (tintOverride == null) {
                        drawCircle(
                            color = outline,
                            radius = w * 0.095f,
                            center = Offset(px, py),
                            style = Stroke(width = strokeW * 0.4f),
                        )
                    }
                }
            }

            Trait.WATCH -> {
                val brass = tintOverride ?: BrassGold
                val center = Offset(w * 0.5f, h * 0.56f)
                val r = w * 0.30f
                drawCircle(color = brass, radius = r + strokeW * 0.6f, center = center)
                drawCircle(
                    color = if (tintOverride == null) ParchmentCream else Color.Transparent,
                    radius = r * 0.84f,
                    center = center,
                )
                drawLine(ink, center, Offset(center.x, center.y - r * 0.55f), strokeW * 0.8f, StrokeCap.Round)
                drawLine(ink, center, Offset(center.x + r * 0.42f, center.y + r * 0.12f), strokeW * 0.8f, StrokeCap.Round)
                drawRoundRect(
                    color = brass,
                    topLeft = Offset(w * 0.41f, h * 0.14f),
                    size = Size(w * 0.18f, h * 0.14f),
                    cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
                )
            }

            Trait.GLOVES -> {
                val glove = tintOverride ?: ParchmentCream
                val outline = tintOverride ?: EspressoInk.copy(alpha = 0.7f)
                val palm = Path().apply {
                    moveTo(w * 0.30f, h * 0.88f)
                    lineTo(w * 0.24f, h * 0.52f)
                    lineTo(w * 0.15f, h * 0.42f)
                    lineTo(w * 0.25f, h * 0.34f)
                    lineTo(w * 0.33f, h * 0.46f)
                    lineTo(w * 0.33f, h * 0.18f)
                    lineTo(w * 0.43f, h * 0.14f)
                    lineTo(w * 0.46f, h * 0.40f)
                    lineTo(w * 0.50f, h * 0.13f)
                    lineTo(w * 0.60f, h * 0.16f)
                    lineTo(w * 0.60f, h * 0.42f)
                    lineTo(w * 0.67f, h * 0.22f)
                    lineTo(w * 0.77f, h * 0.27f)
                    lineTo(w * 0.72f, h * 0.58f)
                    lineTo(w * 0.66f, h * 0.88f)
                    close()
                }
                drawPath(palm, color = glove)
                if (tintOverride == null) {
                    drawPath(palm, color = outline, style = Stroke(width = strokeW * 0.75f, join = StrokeJoin.Round))
                }
                drawCircle(
                    color = if (tintOverride == null) BrassGold else tintOverride,
                    radius = w * 0.06f,
                    center = Offset(w * 0.48f, h * 0.76f),
                )
            }

            Trait.BRIEFCASE -> {
                val leather = tintOverride ?: Color(0xFF8C562C)
                val clasp = tintOverride ?: BrassGoldBright
                drawArc(
                    color = leather,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.34f, h * 0.16f),
                    size = Size(w * 0.32f, h * 0.26f),
                    style = Stroke(width = strokeW * 1.15f, cap = StrokeCap.Round),
                )
                drawRoundRect(
                    color = leather,
                    topLeft = Offset(w * 0.12f, h * 0.32f),
                    size = Size(w * 0.76f, h * 0.54f),
                    cornerRadius = CornerRadius(w * 0.1f, w * 0.1f),
                )
                drawLine(
                    color = if (tintOverride == null) EspressoInk.copy(alpha = 0.4f) else tintOverride,
                    start = Offset(w * 0.12f, h * 0.54f),
                    end = Offset(w * 0.88f, h * 0.54f),
                    strokeWidth = strokeW * 0.7f,
                )
                drawRoundRect(
                    color = clasp,
                    topLeft = Offset(w * 0.43f, h * 0.48f),
                    size = Size(w * 0.14f, h * 0.13f),
                    cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
                )
            }
        }
    }
}

private val BrassGoldLightFill = Color(0x88DCEEF2)

@Composable
fun PawPrintIcon(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    color: Color = FoxRusset,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        // Main pad
        drawOval(
            color = color,
            topLeft = Offset(w * 0.24f, h * 0.44f),
            size = Size(w * 0.52f, h * 0.44f),
        )
        // Four toes
        drawOval(color, Offset(w * 0.12f, h * 0.26f), Size(w * 0.18f, h * 0.24f))
        drawOval(color, Offset(w * 0.30f, h * 0.12f), Size(w * 0.18f, h * 0.25f))
        drawOval(color, Offset(w * 0.52f, h * 0.12f), Size(w * 0.18f, h * 0.25f))
        drawOval(color, Offset(w * 0.70f, h * 0.26f), Size(w * 0.18f, h * 0.24f))
    }
}

@Composable
fun EyeClueIcon(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    color: Color = SlateTeal,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val eyePath = Path().apply {
            moveTo(w * 0.06f, h * 0.5f)
            quadraticTo(w * 0.5f, h * 0.06f, w * 0.94f, h * 0.5f)
            quadraticTo(w * 0.5f, h * 0.94f, w * 0.06f, h * 0.5f)
            close()
        }
        drawPath(eyePath, color = ParchmentCream)
        drawPath(eyePath, color = color, style = Stroke(width = w * 0.09f, join = StrokeJoin.Round))
        drawCircle(color = color, radius = w * 0.19f, center = Offset(w * 0.5f, h * 0.5f))
        drawCircle(color = EspressoInk, radius = w * 0.10f, center = Offset(w * 0.5f, h * 0.5f))
        drawCircle(color = Color.White, radius = w * 0.045f, center = Offset(w * 0.45f, h * 0.44f))
    }
}

@Composable
fun FoxHeadToken(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    furColor: Color = FoxRusset,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val leftEar = Path().apply {
            moveTo(w * 0.16f, h * 0.46f)
            lineTo(w * 0.12f, h * 0.08f)
            lineTo(w * 0.44f, h * 0.30f)
            close()
        }
        val rightEar = Path().apply {
            moveTo(w * 0.84f, h * 0.46f)
            lineTo(w * 0.88f, h * 0.08f)
            lineTo(w * 0.56f, h * 0.30f)
            close()
        }
        drawPath(leftEar, color = furColor)
        drawPath(rightEar, color = furColor)
        val face = Path().apply {
            moveTo(w * 0.50f, h * 0.90f)
            quadraticTo(w * 0.10f, h * 0.66f, w * 0.14f, h * 0.40f)
            quadraticTo(w * 0.50f, h * 0.22f, w * 0.86f, h * 0.40f)
            quadraticTo(w * 0.90f, h * 0.66f, w * 0.50f, h * 0.90f)
            close()
        }
        drawPath(face, color = furColor)
        val leftCheek = Path().apply {
            moveTo(w * 0.50f, h * 0.89f)
            quadraticTo(w * 0.14f, h * 0.68f, w * 0.16f, h * 0.54f)
            quadraticTo(w * 0.36f, h * 0.60f, w * 0.50f, h * 0.72f)
            close()
        }
        val rightCheek = Path().apply {
            moveTo(w * 0.50f, h * 0.89f)
            quadraticTo(w * 0.86f, h * 0.68f, w * 0.84f, h * 0.54f)
            quadraticTo(w * 0.64f, h * 0.60f, w * 0.50f, h * 0.72f)
            close()
        }
        drawPath(leftCheek, color = ParchmentCream)
        drawPath(rightCheek, color = ParchmentCream)
        drawCircle(EspressoInk, w * 0.055f, Offset(w * 0.36f, h * 0.49f))
        drawCircle(EspressoInk, w * 0.055f, Offset(w * 0.64f, h * 0.49f))
        drawCircle(EspressoInk, w * 0.07f, Offset(w * 0.50f, h * 0.83f))
    }
}
