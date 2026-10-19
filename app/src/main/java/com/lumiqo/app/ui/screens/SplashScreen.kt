package com.lumiqo.app.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onLoadingComplete: () -> Unit) {
    var startAnimation by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }

    // Logo animations
    val scale by animateFloatAsState(
        targetValue = if (startAnimation) 1f else 0.5f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "LogoScale"
    )
    
    val logoAlpha by animateFloatAsState(
        targetValue = if (startAnimation) 1f else 0f,
        animationSpec = tween(1000),
        label = "LogoAlpha"
    )

    // Loading progress animation
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 2500, easing = FastOutSlowInEasing),
        label = "ProgressAnimation"
    )

    LaunchedEffect(Unit) {
        startAnimation = true
        delay(500)
        progress = 1f
        delay(2700) 
        onLoadingComplete()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        BackgroundWaves()

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Animated Logo
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        alpha = logoAlpha
                    )
            ) {
                // Glow Effect
                Box(
                    modifier = Modifier
                        .size(130.dp)
                        .blur(35.dp)
                        .clip(RoundedCornerShape(35.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                )

                // Logo Container
                Surface(
                    modifier = Modifier.size(110.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        LogoDrawing(startAnimation)
                    }
                }
            }

            Spacer(Modifier.height(32.dp))

            // Brand Name with slide-up fade and shimmer
            AnimatedVisibility(
                visible = startAnimation,
                enter = fadeIn(tween(1200, 600)) + slideInVertically(tween(1200, 600)) { it / 2 }
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val infiniteTransition = rememberInfiniteTransition(label = "Shimmer")
                    val shimmerAlpha by infiniteTransition.animateFloat(
                        initialValue = 0.6f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1500, easing = LinearEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "ShimmerAlpha"
                    )

                    Text(
                        text = "Lumiqo",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = shimmerAlpha),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp
                    )
                    Text(
                        text = "Read Smarter",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = shimmerAlpha),
                        fontWeight = FontWeight.Light,
                        letterSpacing = 3.sp
                    )
                }
            }
        }

        // Animated Loading Bar at the bottom
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 80.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(220.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(animatedProgress)
                        .background(
                            Brush.horizontalGradient(
                                listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                            )
                        )
                )
            }
            
            Spacer(Modifier.height(18.dp))
            
            val statusText = when {
                animatedProgress < 0.3f -> "Initializing..."
                animatedProgress < 0.6f -> "Synchronizing..."
                animatedProgress < 0.9f -> "Optimizing..."
                animatedProgress < 1f -> "Finishing..."
                else -> "Ready"
            }
            
            Text(
                text = statusText,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                letterSpacing = 1.2.sp
            )
        }
    }
}

@Composable
private fun LogoDrawing(isVisible: Boolean) {
    val pathProgress by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(1500, 300, FastOutSlowInEasing),
        label = "PathProgress"
    )

    val docPath = remember { Path() }
    val lPath = remember { Path() }
    val animatedLPath = remember { android.graphics.Path() }
    val pathMeasure = remember { android.graphics.PathMeasure() }
    val cornerPath = remember { Path() }

    val strokeColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)

    Canvas(modifier = Modifier.size(55.dp)) {
        val strokeWidth = 4.dp.toPx()
        
        docPath.reset()
        docPath.moveTo(size.width * 0.2f, size.height * 0.2f)
        docPath.lineTo(size.width * 0.6f, size.height * 0.2f)
        docPath.lineTo(size.width * 0.8f, size.height * 0.4f)
        docPath.lineTo(size.width * 0.8f, size.height * 0.8f)
        docPath.lineTo(size.width * 0.2f, size.height * 0.8f)
        docPath.close()
        
        drawPath(
            path = docPath,
            color = strokeColor,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        
        lPath.reset()
        lPath.moveTo(size.width * 0.4f, size.height * 0.4f)
        lPath.lineTo(size.width * 0.4f, size.height * 0.65f)
        lPath.lineTo(size.width * 0.62f, size.height * 0.65f)
        
        pathMeasure.setPath(lPath.asAndroidPath(), false)
        val lLength = pathMeasure.length
        animatedLPath.reset()
        pathMeasure.getSegment(0f, lLength * pathProgress, animatedLPath, true)
        
        drawPath(
            path = animatedLPath.asComposePath(),
            color = Color(0xFF9C85FF),
            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
        )
        
        if (pathProgress > 0.8f) {
            cornerPath.reset()
            cornerPath.moveTo(size.width * 0.6f, size.height * 0.2f)
            cornerPath.lineTo(size.width * 0.6f, size.height * 0.4f)
            cornerPath.lineTo(size.width * 0.8f, size.height * 0.4f)
            drawPath(cornerPath, color = Color(0xFF9C85FF).copy(alpha = (pathProgress - 0.8f) * 5f))
        }
    }
}

@Composable
private fun BackgroundWaves() {
    val infiniteTransition = rememberInfiniteTransition(label = "Waves")
    val waveOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 100f,
        animationSpec = infiniteRepeatable(
            animation = tween(10000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "WaveOffset"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        for (i in 0..12) {
            val path = Path()
            path.moveTo(size.width * (0.4f + i * 0.06f), size.height)
            path.quadraticBezierTo(
                size.width * (0.7f + (waveOffset / 1000f)), size.height * 0.75f,
                size.width + (waveOffset), size.height * (0.5f + i * 0.06f)
            )
            drawPath(
                path = path,
                color = Color(0xFF7C5CFC).copy(alpha = 0.04f),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
    }
}
