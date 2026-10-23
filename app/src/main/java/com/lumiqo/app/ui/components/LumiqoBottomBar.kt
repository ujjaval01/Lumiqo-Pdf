package com.lumiqo.app.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.lumiqo.app.navigation.bottomNavItems
import kotlin.math.roundToInt

@Composable
fun LumiqoBottomBar(navController: NavHostController) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val selectedIndex = bottomNavItems.indexOfFirst { it.dest.route == currentRoute }.let {
        if (it == -1) 0 else it
    }

    var barWidthPx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current

    val itemWidthPx = if (barWidthPx > 0) barWidthPx / bottomNavItems.size else 0f
    val targetXPx = if (itemWidthPx > 0) (selectedIndex * itemWidthPx) + (itemWidthPx / 2f) else 0f

    val animatedXPx by animateFloatAsState(
        targetValue = targetXPx,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "wavePosition",
    )

    val waveHeightDp = 24.dp
    val barHeightDp = 82.dp
    val circleSizeDp = 50.dp

    val isLightMode = MaterialTheme.colorScheme.surface.red > 0.5f
    val surfaceColor = MaterialTheme.colorScheme.surface

    val activeCircleBg = if (isLightMode) {
        Color.White
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val activeIconTint = if (isLightMode) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .onGloballyPositioned { barWidthPx = it.size.width.toFloat() },
    ) {
        // Curved Wave Background Path
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeightDp),
        ) {
            val width = size.width
            val height = size.height
            val waveHeightPx = with(density) { waveHeightDp.toPx() }
            val radiusPx = with(density) { 34.dp.toPx() }

            val path = Path().apply {
                moveTo(0f, waveHeightPx)

                if (animatedXPx > 0f) {
                    val startX = (animatedXPx - (radiusPx * 1.6f)).coerceAtLeast(0f)
                    val endX = (animatedXPx + (radiusPx * 1.6f)).coerceAtMost(width)

                    lineTo(startX, waveHeightPx)

                    // Smooth wave dip curve around active item
                    cubicTo(
                        startX + (radiusPx * 0.5f), waveHeightPx,
                        animatedXPx - (radiusPx * 0.7f), height * 0.55f,
                        animatedXPx, height * 0.55f,
                    )
                    cubicTo(
                        animatedXPx + (radiusPx * 0.7f), height * 0.55f,
                        endX - (radiusPx * 0.5f), waveHeightPx,
                        endX, waveHeightPx,
                    )
                }

                lineTo(width, waveHeightPx)
                lineTo(width, height)
                lineTo(0f, height)
                close()
            }

            drawPath(path = path, color = surfaceColor)
        }

        // Floating Elevated Circle Button for Selected Item
        if (barWidthPx > 0) {
            val activeXPx = animatedXPx - with(density) { (circleSizeDp / 2).toPx() }
            val activeYPx = with(density) { 2.dp.toPx() }

            Box(
                modifier = Modifier
                    .offset { IntOffset(activeXPx.roundToInt(), activeYPx.roundToInt()) }
                    .size(circleSizeDp)
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .background(activeCircleBg),
                contentAlignment = Alignment.Center,
            ) {
                bottomNavItems.getOrNull(selectedIndex)?.let { activeItem ->
                    Icon(
                        imageVector = activeItem.filledIcon,
                        contentDescription = activeItem.label,
                        tint = activeIconTint,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        // 5 Bottom Nav Slots
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeightDp)
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom,
        ) {
            bottomNavItems.forEachIndexed { index, item ->
                val selected = index == selectedIndex
                val interactionSource = remember { MutableInteractionSource() }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                    modifier = Modifier
                        .weight(1f)
                        .height(barHeightDp)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                        ) {
                            if (!selected) {
                                navController.navigate(item.dest.route) {
                                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        }
                        .padding(bottom = 8.dp),
                ) {
                    // Unselected Icon
                    if (!selected) {
                        Icon(
                            imageVector = item.outlinedIcon,
                            contentDescription = item.label,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.height(4.dp))
                    } else {
                        Spacer(Modifier.height(26.dp))
                    }

                    // Label Text for all items
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        },
                        fontSize = 11.sp,
                    )
                }
            }
        }
    }
}
