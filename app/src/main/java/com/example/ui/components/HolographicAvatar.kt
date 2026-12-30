package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.model.AvatarState
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.HoloViolet
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NodeCharacterRed
import com.example.ui.theme.NodeMemoryBlue
import com.example.ui.theme.NodeSettingsWhite
import com.example.ui.theme.NodeSkillsGreen
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusListening
import com.example.ui.theme.StatusSpeaking
import com.example.ui.theme.StatusThinking
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Central futuristic holographic AI orb/avatar inspired by the reference UI,
 * combining iridescent plasma waves, glowing orbital rings, subtle female neural silhouette,
 * synaptic network lines, and synchronized speaking mouth-wave animation.
 */
@Composable
fun HolographicAvatar(
    state: AvatarState,
    audioLevel: Float,
    holographicEffects: Boolean,
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "holo_avatar")

    val phase by if (animationsEnabled) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (state) {
                        AvatarState.THINKING -> 2600
                        AvatarState.LISTENING -> 3200
                        AvatarState.SPEAKING -> 1800
                        AvatarState.ERROR -> 1600
                        AvatarState.IDLE -> 6000
                    },
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "phase"
        )
    } else {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(tween(1000)),
            label = "phase_static"
        )
    }

    val breathe by if (animationsEnabled) {
        infiniteTransition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = if (state == AvatarState.LISTENING || state == AvatarState.SPEAKING) 900 else 2800,
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "breathe"
        )
    } else {
        infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1000)),
            label = "breathe_static"
        )
    }

    val orbitAngle by if (animationsEnabled) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = if (state == AvatarState.THINKING) 5500 else 13000,
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "orbit"
        )
    } else {
        infiniteTransition.animateFloat(
            initialValue = 25f,
            targetValue = 25f,
            animationSpec = infiniteRepeatable(tween(1000)),
            label = "orbit_static"
        )
    }

    val primaryGlow by animateColorAsState(
        targetValue = when (state) {
            AvatarState.IDLE -> NeonCyan
            AvatarState.LISTENING -> StatusListening
            AvatarState.THINKING -> StatusThinking
            AvatarState.SPEAKING -> StatusSpeaking
            AvatarState.ERROR -> StatusError
        },
        animationSpec = tween(400),
        label = "primary_glow"
    )

    val secondaryGlow by animateColorAsState(
        targetValue = when (state) {
            AvatarState.IDLE -> HoloViolet
            AvatarState.LISTENING -> ElectricBlue
            AvatarState.THINKING -> NeonCyan
            AvatarState.SPEAKING -> HoloViolet
            AvatarState.ERROR -> Color(0xFFF59E0B)
        },
        animationSpec = tween(400),
        label = "secondary_glow"
    )

    val dynamicBoost = (audioLevel.coerceIn(0f, 1f)) * 0.22f

    Canvas(modifier = modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val center = Offset(cx, cy)
        val baseRadius = (minOf(size.width, size.height) * 0.27f) * (breathe + dynamicBoost * 0.5f)

        // 1. Ambient Nebula Aura
        if (holographicEffects) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryGlow.copy(alpha = 0.28f + dynamicBoost * 0.35f),
                        secondaryGlow.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius * 2.5f
                ),
                radius = baseRadius * 2.5f,
                center = center
            )

            // Subtle floating ambient stars/particles
            for (i in 0 until 18) {
                val angle = (i * 0.35f) + phase * (if (i % 2 == 0) 0.18f else -0.14f)
                val dist = baseRadius * (1.35f + (i % 5) * 0.21f)
                val px = cx + cos(angle) * dist
                val py = cy + sin(angle) * dist * 0.88f
                val alpha = 0.25f + 0.45f * ((sin(phase * 1.5f + i) + 1f) / 2f)
                drawCircle(
                    color = if (i % 3 == 0) secondaryGlow.copy(alpha = alpha) else primaryGlow.copy(alpha = alpha),
                    radius = (1.5f + (i % 3) * 1.0f).dp.toPx(),
                    center = Offset(px, py)
                )
            }
        }

        // 2. Neural Network Connections (highlighted in THINKING, LISTENING, SPEAKING)
        if (holographicEffects) {
            val nodeCount = 10
            val nodePoints = List(nodeCount) { idx ->
                val a = (idx.toFloat() / nodeCount) * 2f * PI.toFloat() + phase * 0.1f
                val r = baseRadius * (1.32f + 0.08f * sin(phase + idx * 1.1f))
                Offset(cx + cos(a) * r, cy + sin(a) * r)
            }
            val lineAlpha = when (state) {
                AvatarState.THINKING -> 0.55f
                AvatarState.SPEAKING, AvatarState.LISTENING -> 0.38f
                AvatarState.ERROR -> 0.35f
                AvatarState.IDLE -> 0.18f
            }
            for (i in nodePoints.indices) {
                val p1 = nodePoints[i]
                val p2 = nodePoints[(i + 1) % nodePoints.size]
                drawLine(
                    color = primaryGlow.copy(alpha = lineAlpha * 0.55f),
                    start = p1,
                    end = p2,
                    strokeWidth = 1.dp.toPx()
                )
                if (state == AvatarState.THINKING && i % 2 == 0) {
                    val p3 = nodePoints[(i + 4) % nodePoints.size]
                    drawLine(
                        color = secondaryGlow.copy(alpha = lineAlpha * 0.65f),
                        start = p1,
                        end = p3,
                        strokeWidth = 1.dp.toPx()
                    )
                }
                drawCircle(
                    color = (if (i % 2 == 0) primaryGlow else secondaryGlow).copy(alpha = lineAlpha + 0.25f),
                    radius = (if (state == AvatarState.THINKING) 3.2f else 2.2f).dp.toPx(),
                    center = p1
                )
            }
        }

        // 3. Outer Listening/Speaking Pulse Rings
        if (state == AvatarState.LISTENING || state == AvatarState.SPEAKING || state == AvatarState.ERROR) {
            for (ring in 0 until 2) {
                val ringProgress = ((phase / (2f * PI.toFloat())) + ring * 0.5f) % 1f
                val ringRadius = baseRadius * (1.12f + ringProgress * 0.72f + dynamicBoost * 0.35f)
                val ringAlpha = (1f - ringProgress) * (if (state == AvatarState.ERROR) 0.55f else 0.48f)
                drawCircle(
                    color = primaryGlow.copy(alpha = ringAlpha),
                    radius = ringRadius,
                    center = center,
                    style = Stroke(width = 1.8.dp.toPx())
                )
            }
        }

        // 4. Tilted Holographic Orbital Rings
        rotate(degrees = orbitAngle, pivot = center) {
            drawOval(
                brush = Brush.sweepGradient(
                    colors = listOf(Color.Transparent, primaryGlow.copy(alpha = 0.75f), secondaryGlow.copy(alpha = 0.6f), Color.Transparent),
                    center = center
                ),
                topLeft = Offset(cx - baseRadius * 1.28f, cy - baseRadius * 0.54f),
                size = Size(baseRadius * 2.56f, baseRadius * 1.08f),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
        rotate(degrees = -orbitAngle * 0.75f + 58f, pivot = center) {
            drawOval(
                brush = Brush.sweepGradient(
                    colors = listOf(Color.Transparent, secondaryGlow.copy(alpha = 0.7f), primaryGlow.copy(alpha = 0.4f), Color.Transparent),
                    center = center
                ),
                topLeft = Offset(cx - baseRadius * 1.18f, cy - baseRadius * 0.48f),
                size = Size(baseRadius * 2.36f, baseRadius * 0.96f),
                style = Stroke(width = 1.3.dp.toPx())
            )
        }

        // 5. Core Glass Sphere (echoing reference image orb)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF1A254B),
                    Color(0xFF0C1430),
                    Color(0xFF050814)
                ),
                center = Offset(cx - baseRadius * 0.25f, cy - baseRadius * 0.28f),
                radius = baseRadius * 1.15f
            ),
            radius = baseRadius,
            center = center
        )

        // Internal Plasma Energy Waves
        drawPlasmaWave(
            center = center,
            radius = baseRadius * 0.86f,
            phase = phase,
            amplitude = baseRadius * (if (state == AvatarState.SPEAKING) 0.16f + dynamicBoost * 0.2f else 0.09f),
            color = primaryGlow.copy(alpha = 0.65f),
            frequency = 2.4f
        )
        drawPlasmaWave(
            center = center,
            radius = baseRadius * 0.86f,
            phase = -phase * 1.2f + 1.4f,
            amplitude = baseRadius * (if (state == AvatarState.THINKING) 0.14f else 0.07f),
            color = secondaryGlow.copy(alpha = 0.55f),
            frequency = 3.1f
        )

        // 6. Subtle Holographic Female Neural AI Silhouette Veil
        drawHolographicSilhouette(
            center = center,
            radius = baseRadius,
            primary = primaryGlow,
            secondary = secondaryGlow,
            speaking = state == AvatarState.SPEAKING,
            phase = phase,
            audioLevel = audioLevel
        )

        // 7. Rim Specular Glow & Glass Highlight
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(
                    primaryGlow.copy(alpha = 0.92f),
                    ElectricBlue.copy(alpha = 0.7f),
                    secondaryGlow.copy(alpha = 0.9f),
                    primaryGlow.copy(alpha = 0.5f),
                    primaryGlow.copy(alpha = 0.92f)
                ),
                center = center
            ),
            radius = baseRadius,
            center = center,
            style = Stroke(width = 2.4.dp.toPx())
        )

        // Top-left glossy crescent reflection
        drawOval(
            brush = Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.38f), Color.Transparent),
                startY = cy - baseRadius * 0.88f,
                endY = cy - baseRadius * 0.25f
            ),
            topLeft = Offset(cx - baseRadius * 0.52f, cy - baseRadius * 0.82f),
            size = Size(baseRadius * 0.96f, baseRadius * 0.44f)
        )
    }
}

private fun DrawScope.drawPlasmaWave(
    center: Offset,
    radius: Float,
    phase: Float,
    amplitude: Float,
    color: Color,
    frequency: Float
) {
    val path = Path()
    val steps = 36
    for (i in 0..steps) {
        val t = i.toFloat() / steps
        val x = center.x - radius + (radius * 2f * t)
        val envelope = sin(t * PI.toFloat())
        val y = center.y + sin(t * PI.toFloat() * frequency + phase) * amplitude * envelope
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawHolographicSilhouette(
    center: Offset,
    radius: Float,
    primary: Color,
    secondary: Color,
    speaking: Boolean,
    phase: Float,
    audioLevel: Float
) {
    // Graceful minimal neural face halo inside the orb
    val faceY = center.y - radius * 0.08f
    val faceW = radius * 0.44f
    val faceH = radius * 0.56f
    drawOval(
        brush = Brush.verticalGradient(
            colors = listOf(
                primary.copy(alpha = 0.22f),
                secondary.copy(alpha = 0.08f)
            )
        ),
        topLeft = Offset(center.x - faceW / 2f, faceY - faceH / 2f),
        size = Size(faceW, faceH),
        style = Stroke(width = 1.dp.toPx())
    )

    // Luminous eyes nodes
    val eyeOffsetX = radius * 0.11f
    val eyeY = faceY - radius * 0.05f
    drawCircle(primary.copy(alpha = 0.85f), radius = 2.2.dp.toPx(), center = Offset(center.x - eyeOffsetX, eyeY))
    drawCircle(primary.copy(alpha = 0.85f), radius = 2.2.dp.toPx(), center = Offset(center.x + eyeOffsetX, eyeY))

    // Synchronized vocal aperture / mouth wave
    val mouthY = faceY + radius * 0.14f
    val mouthW = radius * 0.18f
    if (speaking) {
        val amp = (2.5f + 5.5f * ((sin(phase * 3.5f) + 1f) / 2f + audioLevel * 0.6f)).dp.toPx()
        drawRoundRect(
            color = primary.copy(alpha = 0.92f),
            topLeft = Offset(center.x - mouthW / 2f, mouthY - amp / 2f),
            size = Size(mouthW, amp),
            cornerRadius = CornerRadius(amp / 2f, amp / 2f)
        )
    } else {
        drawLine(
            color = primary.copy(alpha = 0.55f),
            start = Offset(center.x - mouthW * 0.4f, mouthY),
            end = Offset(center.x + mouthW * 0.4f, mouthY),
            strokeWidth = 1.4.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Animated circuit lines connecting left-anchored MEMORY (Blue), SKILLS (Green),
 * CHARACTER (Red), and SETTINGS (White) navigation nodes to the central holographic avatar.
 */
@Composable
fun LeftCircuitConnections(
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "circuits")
    val pulse by if (animationsEnabled) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "circuit_pulse"
        )
    } else {
        infiniteTransition.animateFloat(
            initialValue = 0.4f,
            targetValue = 0.4f,
            animationSpec = infiniteRepeatable(tween(1000)),
            label = "circuit_static"
        )
    }

    val nodeColors = listOf(
        NodeMemoryBlue,
        NodeSkillsGreen,
        NodeCharacterRed,
        NodeSettingsWhite
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val target = Offset(size.width * 0.52f, size.height * 0.5f)
        val yPositions = listOf(0.16f, 0.38f, 0.62f, 0.84f)
        val startX = 12.dp.toPx()

        nodeColors.forEachIndexed { idx, color ->
            val startY = size.height * yPositions[idx]
            val elbowX = size.width * (0.19f + (idx % 2) * 0.04f)
            val path = Path().apply {
                moveTo(startX, startY)
                lineTo(elbowX, startY)
                lineTo(target.x - 42.dp.toPx(), target.y + (idx - 1.5f) * 18.dp.toPx())
            }
            drawPath(
                path = path,
                color = color.copy(alpha = 0.28f),
                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
            )
            // Traveling signal dot
            val localT = (pulse + idx * 0.23f) % 1f
            val dotX: Float
            val dotY: Float
            if (localT < 0.45f) {
                val seg = localT / 0.45f
                dotX = startX + (elbowX - startX) * seg
                dotY = startY
            } else {
                val seg = (localT - 0.45f) / 0.55f
                val endX = target.x - 42.dp.toPx()
                val endY = target.y + (idx - 1.5f) * 18.dp.toPx()
                dotX = elbowX + (endX - elbowX) * seg
                dotY = startY + (endY - startY) * seg
            }
            drawCircle(color = color.copy(alpha = 0.92f), radius = 2.6.dp.toPx(), center = Offset(dotX, dotY))
            drawCircle(color = color.copy(alpha = 0.28f), radius = 6.dp.toPx(), center = Offset(dotX, dotY))
        }
    }
}
