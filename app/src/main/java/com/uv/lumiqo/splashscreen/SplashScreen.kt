package com.uv.lumiqo.splashscreen

import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.uv.lumiqo.MainActivity
import com.uv.lumiqo.splashscreen.ui.theme.LumiqoTheme

import android.app.Activity
import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class SplashScreen : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        //   old way to go in the next activity....
//        Handler(Looper.getMainLooper()).postDelayed({
//            startActivity(
//                Intent(this, MainActivity::class.java)
//
//            )
//            finish()
//        }, 8000)

        // new way for intent...
        lifecycleScope.launch {
            delay(5000)
            startActivity(Intent(this@SplashScreen, MainActivity::class.java))
            finish()
        }

        setContent {
            LumiqoTheme {
                SplashScreenContent()
            }
        }
    }
}



// ============================================================
// COLOR PALETTE
// ============================================================
private object LumiqoColors {
    val Black = Color(0xFF050507)
    val DeepNavy = Color(0xFF0A0A18)
    val NavyMid = Color(0xFF12102A)
    val PurplePrimary = Color(0xFF8B5CF6)
    val PurpleLight = Color(0xFFC4B5FD)
    val PurpleGlow = Color(0xFF7C3AED)
    val PurpleDeep = Color(0xFF4C1D95)
    val TextWhite = Color(0xFFF5F3FF)
}

// ============================================================
// ENTRY POINT
// ============================================================
@Composable
fun SplashScreenContent(
    onNavigateToMain: () -> Unit = {}
) {
    val context = LocalContext.current

    // Overall loading progress 0f..1f driven over 3 seconds
    var loadingProgress by remember { mutableFloatStateOf(0f) }
    var loadingFinished by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val animatable = Animatable(0f)
        animatable.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 3000, easing = LinearEasing)
        ) {
            loadingProgress = this.value
        }
        loadingFinished = true
    }

    LaunchedEffect(loadingFinished) {
        if (loadingFinished) {
            // small buffer so the bar visually completes before navigating
            navigateToMain(context, onNavigateToMain)
        }
    }

    SplashContent(progress = loadingProgress)
}

private fun navigateToMain(context: android.content.Context, fallback: () -> Unit) {
    try {
        val activity = context as? Activity
        val intent = Intent().setClassName(
            context.packageName,
            "${context.packageName}.MainActivity"
        )
        if (activity != null) {
            activity.startActivity(intent)
            activity.finish()
        } else {
            fallback()
        }
    } catch (e: Exception) {
        fallback()
    }
}

// ============================================================
// SPLASH CONTENT — root composable
// ============================================================
@Composable
fun SplashContent(progress: Float) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        LumiqoColors.Black,
                        LumiqoColors.DeepNavy,
                        LumiqoColors.NavyMid,
                        LumiqoColors.DeepNavy,
                        LumiqoColors.Black
                    )
                )
            )
    ) {
        // Layer 1: background effects (rays, particles, shimmer, corner curves)
        BackgroundEffects(modifier = Modifier.fillMaxSize())

        // Layer 2: foreground content
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            AnimatedLogo()

            Box(modifier = Modifier.height(28.dp))

            AnimatedBrandText()
        }

        // Layer 3: loading section pinned to bottom
        LoadingSection(
            progress = progress,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 64.dp)
        )
    }
}

// ============================================================
// ANIMATED LOGO — scale-in + continuous glow pulse
// ============================================================
@Composable
fun AnimatedLogo() {
    // Entry scale animation 0.8x -> 1.0x
    val entryScale = remember { Animatable(0.8f) }
    val entryAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        entryScale.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing)
        )
    }
    LaunchedEffect(Unit) {
        entryAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing)
        )
    }

    // Continuous glow pulse
    val infiniteTransition = rememberInfiniteTransition(label = "logoGlowPulse")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowAlpha"
    )
    val glowScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowScale"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(220.dp)
            .scale(entryScale.value)
            .alpha(entryAlpha.value)
    ) {
        // Outer neon glow halo
        Box(
            modifier = Modifier
                .size(190.dp)
                .scale(glowScale)
                .alpha(glowAlpha)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            LumiqoColors.PurpleGlow.copy(alpha = 0.55f),
                            LumiqoColors.PurplePrimary.copy(alpha = 0.18f),
                            Color.Transparent
                        )
                    ),
                    shape = androidx.compose.foundation.shape.CircleShape
                )
                .blur(40.dp)
        )

        // Secondary tighter glow
        Box(
            modifier = Modifier
                .size(140.dp)
                .alpha(glowAlpha)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            LumiqoColors.PurpleLight.copy(alpha = 0.45f),
                            Color.Transparent
                        )
                    ),
                    shape = androidx.compose.foundation.shape.CircleShape
                )
                .blur(20.dp)
        )

        // Glass card container behind the logo mark (glassmorphism)
        Box(
            modifier = Modifier
                .size(118.dp)
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF15131F).copy(alpha = 0.9f),
                            Color(0xFF0B0A14).copy(alpha = 0.95f)
                        )
                    ),
                    shape = RoundedCornerShape(28.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            LogoMark()
        }
    }
}

/** Vector-drawn "L" document mark, matching the reference logo style. */
@Composable
private fun LogoMark() {
    Canvas(modifier = Modifier.size(64.dp)) {
        val w = size.width
        val h = size.height

        // Folded corner document shape
        val docPath = Path().apply {
            val cornerFold = w * 0.28f
            moveTo(w * 0.18f, 0f)
            lineTo(w - cornerFold, 0f)
            lineTo(w, cornerFold)
            lineTo(w, h * 0.85f)
            quadraticBezierTo(w, h, w - h * 0.15f, h)
            lineTo(w * 0.18f, h)
            quadraticBezierTo(0f, h, 0f, h * 0.85f)
            lineTo(0f, h * 0.15f)
            quadraticBezierTo(0f, 0f, w * 0.18f, 0f)
            close()
        }
        drawPath(
            path = docPath,
            brush = Brush.linearGradient(
                colors = listOf(
                    LumiqoColors.PurpleDeep.copy(alpha = 0.0f),
                    LumiqoColors.PurplePrimary.copy(alpha = 0.0f)
                )
            )
        )

        // Folded corner triangle accent
        val foldPath = Path().apply {
            val cornerFold = w * 0.28f
            moveTo(w - cornerFold, 0f)
            lineTo(w, cornerFold)
            lineTo(w - cornerFold, cornerFold)
            close()
        }
        drawPath(
            path = foldPath,
            brush = Brush.linearGradient(
                colors = listOf(LumiqoColors.PurpleLight, LumiqoColors.PurplePrimary)
            )
        )

        // The "L" letterform
        val lPath = Path().apply {
            val strokeW = w * 0.22f
            val left = w * 0.22f
            val top = h * 0.16f
            val bottom = h * 0.82f
            val right = w * 0.78f
            moveTo(left, top)
            lineTo(left + strokeW, top)
            lineTo(left + strokeW, bottom - strokeW)
            lineTo(right, bottom - strokeW)
            lineTo(right, bottom)
            lineTo(left, bottom)
            close()
        }
        drawPath(
            path = lPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    LumiqoColors.PurpleLight,
                    LumiqoColors.PurplePrimary,
                    LumiqoColors.PurpleGlow
                )
            )
        )
    }
}

// ============================================================
// BRAND TEXT — app name + tagline with fade-in
// ============================================================
@Composable
fun AnimatedBrandText() {
    val textAlpha = remember { Animatable(0f) }
    val textOffset = remember { Animatable(16f) }

    LaunchedEffect(Unit) {
        textAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 900, delayMillis = 350, easing = FastOutSlowInEasing)
        )
    }
    LaunchedEffect(Unit) {
        textOffset.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 900, delayMillis = 350, easing = FastOutSlowInEasing)
        )
    }

    val infiniteTransition = rememberInfiniteTransition(label = "textGlow")
    val titleGlow by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "titleGlow"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .alpha(textAlpha.value)
    ) {
        Box(contentAlignment = Alignment.Center) {
            // Glow shadow text
            Text(
                text = "Lumiqo",
                fontSize = 42.sp,
                fontWeight = FontWeight.ExtraBold,
                color = LumiqoColors.PurplePrimary.copy(alpha = titleGlow),
                modifier = Modifier.blur(14.dp)
            )
            // Crisp gradient text
            Text(
                text = "Lumiqo",
                fontSize = 42.sp,
                fontWeight = FontWeight.ExtraBold,
                style = androidx.compose.ui.text.TextStyle(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            LumiqoColors.TextWhite,
                            LumiqoColors.PurpleLight,
                            LumiqoColors.PurplePrimary
                        )
                    )
                )
            )
        }

        Box(modifier = Modifier.height(10.dp))

        Text(
            text = "Read Smarter",
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = LumiqoColors.PurpleLight.copy(alpha = 0.85f),
            letterSpacing = 4.sp,
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
    }
}


@Composable
fun LoadingSection(progress: Float, modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "dotsTransition")
    val dotCount by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dotCount"
    )
    val dots = ".".repeat((dotCount.toInt().coerceIn(0, 3)))

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.width(220.dp)
    ) {
        // Track
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(
                    color = Color.White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(50)
                )
        ) {
            // Animated fill
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = progress.coerceIn(0f, 1f))
                    .height(4.dp)
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                LumiqoColors.PurpleDeep,
                                LumiqoColors.PurplePrimary,
                                LumiqoColors.PurpleLight
                            )
                        ),
                        shape = RoundedCornerShape(50)
                    )
            )
        }

        Box(modifier = Modifier.height(14.dp))

        Text(
            text = "Loading$dots",
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = LumiqoColors.PurpleLight.copy(alpha = 0.8f),
            textAlign = TextAlign.Center
        )
    }
}

// ============================================================
// BACKGROUND EFFECTS — rays, particles, shimmer, corner curves
// ============================================================
private data class Particle(
    val x: Float,
    val y: Float,
    val radius: Float,
    val speed: Float,
    val phase: Float
)

@Composable
fun BackgroundEffects(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "bgEffects")

    // Shimmer sweep
    val shimmerProgress by infiniteTransition.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerProgress"
    )

    // Light ray rotation/pulse
    val rayAlpha by infiniteTransition.animateFloat(
        initialValue = 0.06f,
        targetValue = 0.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rayAlpha"
    )

    // Particle float animation driver
    val particleTime by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particleTime"
    )

    val particles = remember {
        List(28) {
            Particle(
                x = Random.nextFloat(),
                y = Random.nextFloat(),
                radius = Random.nextFloat() * 2.5f + 1f,
                speed = Random.nextFloat() * 0.6f + 0.3f,
                phase = Random.nextFloat() * 6.28f
            )
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val center = Offset(w / 2f, h * 0.42f)

        // ---- Central radial purple glow behind logo ----
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    LumiqoColors.PurpleGlow.copy(alpha = 0.22f),
                    LumiqoColors.PurpleDeep.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = center,
                radius = w * 0.9f
            ),
            size = Size(w, h)
        )

        // ---- Subtle light rays radiating from center ----
        val rayCount = 8
        for (i in 0 until rayCount) {
            val angle = (360f / rayCount) * i
            val rad = Math.toRadians(angle.toDouble())
            val length = w * 1.1f
            val endX = center.x + (cos(rad) * length).toFloat()
            val endY = center.y + (sin(rad) * length).toFloat()
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(
                        LumiqoColors.PurplePrimary.copy(alpha = rayAlpha),
                        Color.Transparent
                    ),
                    start = center,
                    end = Offset(endX, endY)
                ),
                start = center,
                end = Offset(endX, endY),
                strokeWidth = 2.dp.toPx()
            )
        }

        // ---- Floating particles ----
        particles.forEach { p ->
            val animatedY = (p.y + particleTime * p.speed) % 1.05f
            val flicker = (sin(particleTime * 6.28f + p.phase) * 0.3f + 0.55f).coerceIn(0.1f, 0.9f)
            drawCircle(
                color = LumiqoColors.PurpleLight.copy(alpha = flicker * 0.55f),
                radius = p.radius.dp.toPx(),
                center = Offset(p.x * w, animatedY * h)
            )
        }

        // ---- Diagonal shimmer sweep ----
        val shimmerX = w * shimmerProgress
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    LumiqoColors.PurpleLight.copy(alpha = 0.05f),
                    Color.Transparent
                ),
                start = Offset(shimmerX - 150f, 0f),
                end = Offset(shimmerX + 150f, h)
            ),
            size = Size(w, h)
        )

        // ---- Decorative curved line patterns: bottom-left ----
        drawCornerArcs(
            origin = Offset(0f, h),
            isLeft = true,
            baseRadius = w * 0.55f
        )

        // ---- Decorative curved line patterns: bottom-right ----
        drawCornerArcs(
            origin = Offset(w, h),
            isLeft = false,
            baseRadius = w * 0.6f
        )
    }
}

/** Draws a fan of concentric, faint arcs anchored at a corner. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCornerArcs(
    origin: Offset,
    isLeft: Boolean,
    baseRadius: Float
) {
    val arcCount = 6
    val startAngle = if (isLeft) -90f else 180f
    val sweepAngle = 90f

    for (i in 1..arcCount) {
        val r = baseRadius * (i / arcCount.toFloat())
        val alpha = 0.05f + (0.02f * (arcCount - i))
        drawArc(
            color = LumiqoColors.PurplePrimary.copy(alpha = alpha.coerceIn(0.02f, 0.1f)),
            startAngle = startAngle,
            sweepAngle = sweepAngle,
            useCenter = false,
            topLeft = Offset(origin.x - r, origin.y - r),
            size = Size(r * 2, r * 2),
            style = Stroke(width = 1.2.dp.toPx())
        )
    }
}