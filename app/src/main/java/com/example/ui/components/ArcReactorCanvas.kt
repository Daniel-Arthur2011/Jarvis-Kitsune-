package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.ReactorShape
import com.example.ui.theme.ArcOrange
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonCore
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GraphiteBorder
import com.example.ui.theme.StarkGold
import com.example.viewmodel.AssistantStatus
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ArcReactorCanvas(
    status: AssistantStatus,
    shape: ReactorShape,
    rmsLevel: Float,
    onToggleShape: () -> Unit,
    modifier: Modifier = Modifier,
    diameter: Dp = 186.dp
) {
    val primaryColor by animateColorAsState(
        targetValue = when (status) {
            AssistantStatus.IDLE -> StarkGold
            AssistantStatus.LISTENING -> ArcOrange
            AssistantStatus.THINKING -> CrimsonBright
            AssistantStatus.SPEAKING -> GoldBright
        },
        animationSpec = tween(durationMillis = 360),
        label = "reactor_primary_color"
    )

    val secondaryColor by animateColorAsState(
        targetValue = when (status) {
            AssistantStatus.IDLE -> CrimsonCore
            AssistantStatus.LISTENING -> GoldBright
            AssistantStatus.THINKING -> ArcOrange
            AssistantStatus.SPEAKING -> CrimsonCore
        },
        animationSpec = tween(durationMillis = 360),
        label = "reactor_secondary_color"
    )

    val rotationDurationMs = when (status) {
        AssistantStatus.IDLE -> 14000
        AssistantStatus.LISTENING -> 6000
        AssistantStatus.THINKING -> 2800
        AssistantStatus.SPEAKING -> 4600
    }

    val pulseDurationMs = when (status) {
        AssistantStatus.IDLE -> 2200
        AssistantStatus.LISTENING -> 900
        AssistantStatus.THINKING -> 620
        AssistantStatus.SPEAKING -> 760
    }

    val infiniteTransition = rememberInfiniteTransition(label = "jarvis_reactor_loop")

    val outerRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = rotationDurationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_rotation"
    )

    val innerRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (rotationDurationMs * 0.72f).toInt(), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_rotation"
    )

    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.86f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = pulseDurationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "core_pulse"
    )

    val smoothRms by animateFloatAsState(
        targetValue = if (status == AssistantStatus.LISTENING) rmsLevel.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "smooth_rms"
    )

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(diameter)
            .testTag("arc_reactor_core")
            .semantics {
                contentDescription = "Reator central Iron Kitsune. Toque para alternar entre formato circular e triangular."
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onToggleShape
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f
            val energyBoost = 1f + smoothRms * 0.14f

            // Soft radial ambient glow (lightweight gradient — no blur shaders)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.24f * pulse * energyBoost),
                        secondaryColor.copy(alpha = 0.08f * pulse),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )

            // Outer structural graphite ring
            drawCircle(
                color = GraphiteBorder.copy(alpha = 0.85f),
                radius = radius * 0.90f,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Rotating telemetry ticks ring
            rotate(degrees = outerRotation, pivot = center) {
                val tickOuter = radius * 0.88f
                val tickCount = 36
                for (i in 0 until tickCount) {
                    val angleRad = (i * (360f / tickCount)) * (PI / 180.0)
                    val isMajor = i % 3 == 0
                    val tickInner = if (isMajor) radius * 0.80f else radius * 0.84f
                    val color = if (isMajor) primaryColor.copy(alpha = 0.85f) else secondaryColor.copy(alpha = 0.42f)
                    drawLine(
                        color = color,
                        start = Offset(
                            x = center.x + (cos(angleRad) * tickInner).toFloat(),
                            y = center.y + (sin(angleRad) * tickInner).toFloat()
                        ),
                        end = Offset(
                            x = center.x + (cos(angleRad) * tickOuter).toFloat(),
                            y = center.y + (sin(angleRad) * tickOuter).toFloat()
                        ),
                        strokeWidth = if (isMajor) 2.dp.toPx() else 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Segmented outer energy arcs
                val arcRadius = radius * 0.74f
                val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
                val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
                listOf(0f to 68f, 120f to 68f, 240f to 68f).forEach { (start, sweep) ->
                    drawArc(
                        color = primaryColor.copy(alpha = 0.78f),
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // Counter-rotating inner ring segments
            rotate(degrees = innerRotation, pivot = center) {
                val innerArcRadius = radius * 0.62f
                val arcSize = Size(innerArcRadius * 2f, innerArcRadius * 2f)
                val arcTopLeft = Offset(center.x - innerArcRadius, center.y - innerArcRadius)
                listOf(24f to 42f, 114f to 42f, 204f to 42f, 294f to 42f).forEach { (start, sweep) ->
                    drawArc(
                        color = secondaryColor.copy(alpha = 0.72f),
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // Central Core (Triangular Mark I / Kitsune OR Circular Arc Core)
            if (shape == ReactorShape.TRIANGULAR) {
                drawTriangularCore(center, radius * 0.50f * pulse * energyBoost, primaryColor, secondaryColor)
            } else {
                drawCircularCore(center, radius * 0.46f * pulse * energyBoost, primaryColor, secondaryColor)
            }
        }
    }
}

private fun DrawScope.drawTriangularCore(
    center: Offset,
    coreRadius: Float,
    primary: Color,
    secondary: Color
) {
    val outerPath = Path().apply {
        val angles = listOf(90.0, 210.0, 330.0)
        angles.forEachIndexed { idx, deg ->
            val rad = deg * (PI / 180.0)
            val x = center.x + (cos(rad) * coreRadius).toFloat()
            val y = center.y + (sin(rad) * coreRadius).toFloat()
            if (idx == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    drawPath(
        path = outerPath,
        color = primary.copy(alpha = 0.16f)
    )
    drawPath(
        path = outerPath,
        color = secondary,
        style = Stroke(width = 4.dp.toPx(), join = StrokeJoin.Round)
    )

    val innerTriangleRadius = coreRadius * 0.72f
    val innerPath = Path().apply {
        val angles = listOf(90.0, 210.0, 330.0)
        angles.forEachIndexed { idx, deg ->
            val rad = deg * (PI / 180.0)
            val x = center.x + (cos(rad) * innerTriangleRadius).toFloat()
            val y = center.y + (sin(rad) * innerTriangleRadius).toFloat()
            if (idx == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
    drawPath(
        path = innerPath,
        color = primary,
        style = Stroke(width = 2.5.dp.toPx(), join = StrokeJoin.Round)
    )

    // Hot energy center ring & dot
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFF6DC), primary, Color.Transparent),
            center = center,
            radius = coreRadius * 0.36f
        ),
        radius = coreRadius * 0.36f,
        center = center
    )
    drawCircle(
        color = primary,
        radius = coreRadius * 0.24f,
        center = center,
        style = Stroke(width = 2.dp.toPx())
    )
}

private fun DrawScope.drawCircularCore(
    center: Offset,
    coreRadius: Float,
    primary: Color,
    secondary: Color
) {
    // 10 radial coils like the classic Mark I ring
    val coilCount = 10
    for (i in 0 until coilCount) {
        val rad = (i * (360f / coilCount)) * (PI / 180.0)
        val inner = coreRadius * 0.62f
        val outer = coreRadius * 0.98f
        drawLine(
            color = secondary.copy(alpha = 0.85f),
            start = Offset(
                center.x + (cos(rad) * inner).toFloat(),
                center.y + (sin(rad) * inner).toFloat()
            ),
            end = Offset(
                center.x + (cos(rad) * outer).toFloat(),
                center.y + (sin(rad) * outer).toFloat()
            ),
            strokeWidth = 3.5.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    drawCircle(
        color = primary.copy(alpha = 0.9f),
        radius = coreRadius * 0.64f,
        center = center,
        style = Stroke(width = 2.5.dp.toPx())
    )

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFF6DC), primary, secondary.copy(alpha = 0.15f), Color.Transparent),
            center = center,
            radius = coreRadius * 0.56f
        ),
        radius = coreRadius * 0.56f,
        center = center
    )
}
