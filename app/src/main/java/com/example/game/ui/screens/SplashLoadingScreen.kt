package com.example.game.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.BrassGoldLight
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.ForestGreenDeep
import com.example.ui.theme.FoxAmber
import com.example.ui.theme.ParchmentCream
import com.example.ui.theme.ParchmentDark
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

private data class FireflySeed(
    val xFraction: Float,
    val yFraction: Float,
    val radiusDp: Float,
    val speed: Float,
    val phase: Float,
    val driftAmplitude: Float,
)

private val SplashFireflies = listOf(
    FireflySeed(0.14f, 0.20f, 2.2f, 0.9f, 0.1f, 0.020f),
    FireflySeed(0.84f, 0.18f, 2.8f, 0.7f, 1.4f, 0.025f),
    FireflySeed(0.22f, 0.44f, 1.9f, 1.1f, 2.2f, 0.018f),
    FireflySeed(0.76f, 0.36f, 2.4f, 0.85f, 3.0f, 0.022f),
    FireflySeed(0.12f, 0.68f, 2.6f, 0.75f, 4.1f, 0.020f),
    FireflySeed(0.88f, 0.62f, 2.0f, 1.05f, 5.2f, 0.024f),
    FireflySeed(0.32f, 0.14f, 1.7f, 1.25f, 0.8f, 0.016f),
    FireflySeed(0.68f, 0.24f, 2.1f, 0.95f, 3.8f, 0.019f),
    FireflySeed(0.46f, 0.78f, 2.3f, 0.8f, 2.7f, 0.021f),
    FireflySeed(0.92f, 0.82f, 1.8f, 1.15f, 1.9f, 0.015f),
    FireflySeed(0.08f, 0.84f, 2.0f, 0.9f, 4.7f, 0.018f),
)

/**
 * Pure helper mapping normalized loading progress [0f..1f] to a status step index [0..5].
 */
internal fun loadingStepIndexForProgress(progress: Float): Int = when {
    progress < 0.20f -> 0
    progress < 0.40f -> 1
    progress < 0.62f -> 2
    progress < 0.82f -> 3
    progress < 0.99f -> 4
    else -> 5
}

/**
 * Full-screen storybook splash title screen paired with an animated loading sequence.
 * Tracks real audio synthesis readiness so the progress bar finishes in sync with app warmup.
 */
@Composable
fun SplashLoadingScreen(
    isAudioReady: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestAudioReady by rememberUpdatedState(isAudioReady)
    val latestOnFinished by rememberUpdatedState(onFinished)

    var showTitle by remember { mutableStateOf(false) }
    var showLoader by remember { mutableStateOf(false) }
    var showSkipHint by remember { mutableStateOf(false) }
    var finishedSent by remember { mutableStateOf(false) }

    val logoScale = remember { Animatable(0.62f) }
    val logoAlpha = remember { Animatable(0f) }
    var targetProgress by remember { mutableFloatStateOf(0f) }

    val smoothProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "splash_progress_fill",
    )

    // Choreographed splash reveal -> loading progression -> completion handoff
    LaunchedEffect(Unit) {
        showTitle = true
        logoAlpha.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
        logoScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow,
            ),
        )
    }

    LaunchedEffect(Unit) {
        delay(420L)
        showLoader = true
        delay(380L)
        showSkipHint = true
    }

    LaunchedEffect(Unit) {
        // Brief title-first showcase before the loading bar fills
        delay(480L)
        val steps = listOf(
            0.14f to 220L,
            0.30f to 260L,
            0.48f to 280L,
            0.66f to 260L,
            0.84f to 280L,
        )
        for ((goal, waitMs) in steps) {
            targetProgress = goal
            delay(waitMs)
        }

        // Hold gently up to 1.5s if background audio synthesis is still wrapping up
        var waitedMs = 0L
        while (!latestAudioReady && waitedMs < 1500L) {
            targetProgress = (0.84f + (waitedMs / 1500f) * 0.10f).coerceAtMost(0.94f)
            delay(60L)
            waitedMs += 60L
        }

        targetProgress = 1f
        delay(480L)
        if (!finishedSent) {
            finishedSent = true
            latestOnFinished()
        }
    }

    val skipNow = {
        if (!finishedSent) {
            finishedSent = true
            targetProgress = 1f
            latestOnFinished()
        }
    }

    // Subtle atmospheric background loops
    val infiniteTransition = rememberInfiniteTransition(label = "splash_ambient")
    val backdropScale by infiniteTransition.animateFloat(
        initialValue = 1.04f,
        targetValue = 1.13f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "splash_ken_burns",
    )
    val ambientPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "splash_firefly_phase",
    )
    val shimmerFraction by infiniteTransition.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "splash_bar_shimmer",
    )
    val haloPulse by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "splash_halo_pulse",
    )

    val statusText = when (loadingStepIndexForProgress(smoothProgress)) {
        0 -> stringResource(R.string.splash_loading_step_cards)
        1 -> stringResource(R.string.splash_loading_step_decoder)
        2 -> stringResource(R.string.splash_loading_step_audio)
        3 -> stringResource(R.string.splash_loading_step_tracks)
        4 -> stringResource(R.string.splash_loading_step_case)
        else -> stringResource(R.string.splash_ready)
    }
    val percent = (smoothProgress * 100f).toInt().coerceIn(0, 100)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ForestGreenDeep)
            .testTag("splash_screen"),
    ) {
        // Moonlit village artwork with gentle Ken Burns zoom
        Image(
            painter = painterResource(id = R.drawable.img_hero_outfoxed),
            contentDescription = stringResource(R.string.splash_backdrop_cd),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = backdropScale
                    scaleY = backdropScale
                },
        )

        // Rich forest-green radial + vertical vignette for legibility and storybook mood
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to ForestGreenDeep.copy(alpha = 0.78f),
                            0.35f to ForestGreenDeep.copy(alpha = 0.56f),
                            0.68f to ForestGreenDeep.copy(alpha = 0.76f),
                            1.0f to ForestGreenDeep.copy(alpha = 0.94f),
                        ),
                    ),
                ),
        )

        // Floating golden lantern motes
        Canvas(modifier = Modifier.fillMaxSize()) {
            SplashFireflies.forEach { seed ->
                val wave = ambientPhase * seed.speed + seed.phase
                val cx = size.width * (seed.xFraction + sin(wave * 0.8f) * seed.driftAmplitude)
                val cy = size.height * (seed.yFraction + sin(wave) * seed.driftAmplitude)
                val twinkle = 0.30f + 0.55f * ((sin(wave * 1.4f) + 1f) * 0.5f)
                val r = seed.radiusDp.dp.toPx()

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            BrassGoldLight.copy(alpha = twinkle * 0.85f),
                            BrassGoldBright.copy(alpha = twinkle * 0.30f),
                            Color.Transparent,
                        ),
                        center = Offset(cx, cy),
                        radius = r * 4.8f,
                    ),
                    radius = r * 4.8f,
                    center = Offset(cx, cy),
                )
                drawCircle(
                    color = BrassGoldLight.copy(alpha = twinkle),
                    radius = r,
                    center = Offset(cx, cy),
                )
            }
        }

        // Brass storybook corner frame ornaments inside safe area
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(14.dp),
        ) {
            val stroke = 1.6.dp.toPx()
            val len = 26.dp.toPx()
            val brass = BrassGoldBright.copy(alpha = 0.45f)

            // Subtle outer frame
            drawRoundRect(
                color = BrassGold.copy(alpha = 0.22f),
                cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                style = Stroke(width = 1.dp.toPx()),
            )
            // Top-left corner bracket
            drawLine(brass, Offset(0f, len), Offset(0f, 8.dp.toPx()), stroke, StrokeCap.Round)
            drawLine(brass, Offset(8.dp.toPx(), 0f), Offset(len, 0f), stroke, StrokeCap.Round)
            // Top-right corner bracket
            drawLine(brass, Offset(size.width - len, 0f), Offset(size.width - 8.dp.toPx(), 0f), stroke, StrokeCap.Round)
            drawLine(brass, Offset(size.width, 8.dp.toPx()), Offset(size.width, len), stroke, StrokeCap.Round)
            // Bottom-left corner bracket
            drawLine(brass, Offset(0f, size.height - len), Offset(0f, size.height - 8.dp.toPx()), stroke, StrokeCap.Round)
            drawLine(brass, Offset(8.dp.toPx(), size.height), Offset(len, size.height), stroke, StrokeCap.Round)
            // Bottom-right corner bracket
            drawLine(brass, Offset(size.width - len, size.height), Offset(size.width - 8.dp.toPx(), size.height), stroke, StrokeCap.Round)
            drawLine(brass, Offset(size.width, size.height - 8.dp.toPx()), Offset(size.width, size.height - len), stroke, StrokeCap.Round)
        }

        // Main Splash Content
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 28.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top breathing space
            Spacer(modifier = Modifier.height(12.dp))

            // Centerpiece: Medallion + Title + Flourish
            Column(
                modifier = Modifier.widthIn(max = 460.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Pulsing brass halo around Fox Detective medallion
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(168.dp)
                        .graphicsLayer {
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                            alpha = logoAlpha.value
                        }
                        .testTag("splash_logo"),
                ) {
                    // Warm ambient glow halo
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .scale(haloPulse),
                    ) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    BrassGoldBright.copy(alpha = 0.42f),
                                    FoxAmber.copy(alpha = 0.16f),
                                    Color.Transparent,
                                ),
                            ),
                            radius = size.minDimension / 2f,
                        )
                    }

                    // Outer dashed ornamental brass ring
                    Canvas(modifier = Modifier.size(148.dp)) {
                        drawCircle(
                            color = BrassGoldBright.copy(alpha = 0.55f),
                            radius = size.minDimension / 2f,
                            style = Stroke(width = 1.5.dp.toPx()),
                        )
                    }

                    // Circular Fox Detective Badge
                    Surface(
                        shape = CircleShape,
                        color = ForestGreenDeep,
                        shadowElevation = 14.dp,
                        modifier = Modifier
                            .size(134.dp)
                            .border(3.dp, BrassGoldBright, CircleShape)
                            .shadow(10.dp, CircleShape, ambientColor = BrassGoldBright, spotColor = FoxAmber),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_fox_badge),
                            contentDescription = stringResource(R.string.splash_logo_cd),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape),
                        )
                    }
                }

                // Title Reveal
                AnimatedVisibility(
                    visible = showTitle,
                    enter = fadeIn(tween(520)) + slideInVertically(tween(520)) { it / 3 },
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 48.sp,
                                lineHeight = 52.sp,
                                shadow = Shadow(
                                    color = EspressoInk.copy(alpha = 0.85f),
                                    offset = Offset(0f, 5f),
                                    blurRadius = 14f,
                                ),
                            ),
                            color = ParchmentCream,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("splash_title"),
                        )

                        // Ornamental brass diamond divider
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.widthIn(max = 220.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(1.5.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color.Transparent, BrassGoldBright),
                                        ),
                                    ),
                            )
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = BrassGoldBright,
                                modifier = Modifier.size(16.dp),
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(1.5.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(BrassGoldBright, Color.Transparent),
                                        ),
                                    ),
                            )
                        }

                        Text(
                            text = stringResource(R.string.tagline),
                            style = MaterialTheme.typography.titleMedium.copy(
                                letterSpacing = 0.4.sp,
                            ),
                            color = BrassGoldLight,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // Bottom Loading Dock + Skip Affordance
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AnimatedVisibility(
                    visible = showLoader,
                    enter = fadeIn(tween(420)) + slideInVertically(tween(420)) { it / 2 },
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = ForestGreenDeep.copy(alpha = 0.88f),
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.5.dp, BrassGold.copy(alpha = 0.8f), RoundedCornerShape(20.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = BrassGoldBright,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    AnimatedContent(
                                        targetState = statusText,
                                        transitionSpec = {
                                            fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                                        },
                                        label = "splash_status_text",
                                    ) { label ->
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = ParchmentCream,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            modifier = Modifier.testTag("splash_loading_status"),
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Text(
                                    text = "$percent%",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = BrassGoldBright,
                                    modifier = Modifier.testTag("splash_loading_percent"),
                                )
                            }

                            // Brass Clue-Track Progress Bar
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(ForestGreen.copy(alpha = 0.9f))
                                    .border(1.dp, BrassGold.copy(alpha = 0.7f), RoundedCornerShape(7.dp))
                                    .semantics {
                                        contentDescription = "Loading progress $percent percent"
                                        progressBarRangeInfo = ProgressBarRangeInfo(
                                            current = smoothProgress.coerceIn(0f, 1f),
                                            range = 0f..1f,
                                        )
                                    }
                                    .testTag("splash_loading_bar"),
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val clamped = smoothProgress.coerceIn(0f, 1f)
                                    val fillWidth = size.width * clamped
                                    val radius = size.height / 2f

                                    if (fillWidth > 0f) {
                                        drawRoundRect(
                                            brush = Brush.horizontalGradient(
                                                colors = listOf(FoxAmber, BrassGold, BrassGoldBright),
                                                startX = 0f,
                                                endX = fillWidth.coerceAtLeast(1f),
                                            ),
                                            size = Size(fillWidth, size.height),
                                            cornerRadius = CornerRadius(radius, radius),
                                        )

                                        // Shimmer sweep clipped inside filled bar
                                        val shimmerCenter = fillWidth * shimmerFraction
                                        val bandWidth = size.height * 3.2f
                                        val shimmerPath = Path().apply {
                                            addRoundRect(
                                                androidx.compose.ui.geometry.RoundRect(
                                                    left = 0f,
                                                    top = 0f,
                                                    right = fillWidth,
                                                    bottom = size.height,
                                                    cornerRadius = CornerRadius(radius, radius),
                                                ),
                                            )
                                        }
                                        drawPath(
                                            path = shimmerPath,
                                            brush = Brush.horizontalGradient(
                                                colors = listOf(
                                                    Color.Transparent,
                                                    ParchmentCream.copy(alpha = 0.50f),
                                                    Color.Transparent,
                                                ),
                                                startX = shimmerCenter - bandWidth,
                                                endX = shimmerCenter + bandWidth,
                                            ),
                                        )

                                        // Bright leading lens spark
                                        drawCircle(
                                            color = ParchmentCream.copy(alpha = 0.92f),
                                            radius = (size.height * 0.28f),
                                            center = Offset((fillWidth - radius * 0.7f).coerceAtLeast(radius * 0.7f), size.height / 2f),
                                        )
                                    }
                                }
                            }

                            // 5 Checkpoint clue dots
                            val activeStep = loadingStepIndexForProgress(smoothProgress)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                repeat(5) { idx ->
                                    val lit = activeStep > idx || smoothProgress >= 0.99f
                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = 5.dp)
                                            .size(if (lit) 7.dp else 5.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (lit) BrassGoldBright else ParchmentDark.copy(alpha = 0.28f),
                                            ),
                                    )
                                }
                            }
                        }
                    }
                }

                // Subtle skip affordance with guaranteed 48.dp touch target
                Box(
                    modifier = Modifier
                        .alpha(if (showSkipHint) 1f else 0f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(
                            enabled = showSkipHint,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = BrassGoldBright),
                            onClick = skipNow,
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("splash_skip_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.splash_skip),
                        style = MaterialTheme.typography.labelMedium,
                        color = BrassGoldLight.copy(alpha = 0.8f),
                    )
                }
            }
        }
    }
}
