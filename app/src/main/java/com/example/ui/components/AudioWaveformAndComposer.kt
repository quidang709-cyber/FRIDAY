package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AvatarState
import com.example.model.VoiceMode
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.HoloViolet
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusListening
import com.example.ui.theme.StatusLive
import com.example.ui.theme.StatusSpeaking
import com.example.ui.theme.StatusThinking
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun AudioWaveformBar(
    avatarState: AvatarState,
    audioLevel: Float,
    modifier: Modifier = Modifier
) {
    val active = avatarState == AvatarState.LISTENING ||
        avatarState == AvatarState.SPEAKING ||
        avatarState == AvatarState.THINKING

    val transition = rememberInfiniteTransition(label = "waveform")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (active) 950 else 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val waveColor = when (avatarState) {
        AvatarState.LISTENING -> StatusListening
        AvatarState.THINKING -> StatusThinking
        AvatarState.SPEAKING -> StatusSpeaking
        AvatarState.ERROR -> StatusError
        AvatarState.IDLE -> NeonCyan.copy(alpha = 0.45f)
    }

    Canvas(modifier = modifier.height(22.dp)) {
        val barCount = 24
        val gap = 3.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2f)
        val midY = size.height / 2f

        for (i in 0 until barCount) {
            val centerBias = 1f - abs((i - barCount / 2f) / (barCount / 2f))
            val dynamicHeight = when (avatarState) {
                AvatarState.LISTENING -> (0.2f + (0.35f + audioLevel * 0.65f) * centerBias * (0.45f + 0.55f * abs(sin(phase + i * 0.48f))))
                AvatarState.SPEAKING -> (0.22f + 0.72f * centerBias * abs(sin(phase * 1.4f + i * 0.55f)))
                AvatarState.THINKING -> (0.18f + 0.42f * abs(sin(phase + i * 0.35f)))
                AvatarState.ERROR -> 0.14f
                AvatarState.IDLE -> 0.10f + 0.08f * centerBias * abs(sin(phase * 0.5f + i * 0.4f))
            }
            val barH = (size.height * dynamicHeight.coerceIn(0.08f, 1f))
            val x = i * (barWidth + gap)
            drawRoundRect(
                color = waveColor.copy(alpha = if (active) 0.9f else 0.35f),
                topLeft = Offset(x, midY - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

/**
 * Reference-inspired glassmorphic bottom composer featuring:
 * - Attach file (+) button
 * - Text prompt input ("Message FRIDAY...")
 * - Normal Mic (tap to speak single command)
 * - Real-time Mic (continuous live voice conversation)
 * - Send button
 * - Contextual Stop Speaking button & animated audio waveform
 */
@Composable
fun FridayBottomComposer(
    inputText: String,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onAttachFile: () -> Unit,
    onNormalMicClick: () -> Unit,
    onRealtimeMicClick: () -> Unit,
    onStopClick: () -> Unit,
    avatarState: AvatarState,
    voiceMode: VoiceMode,
    audioLevel: Float,
    statusSubtitle: String,
    modifier: Modifier = Modifier
) {
    val isBusyOrSpeaking = avatarState == AvatarState.SPEAKING ||
        avatarState == AvatarState.THINKING ||
        avatarState == AvatarState.LISTENING

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Status & Waveform Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                val dotColor = when (avatarState) {
                    AvatarState.LISTENING -> StatusListening
                    AvatarState.THINKING -> StatusThinking
                    AvatarState.SPEAKING -> StatusSpeaking
                    AvatarState.ERROR -> StatusError
                    AvatarState.IDLE -> NeonCyan.copy(alpha = 0.7f)
                }
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = statusSubtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            AudioWaveformBar(
                avatarState = avatarState,
                audioLevel = audioLevel,
                modifier = Modifier
                    .width(96.dp)
                    .padding(horizontal = 6.dp)
            )

            AnimatedVisibility(visible = isBusyOrSpeaking) {
                Surface(
                    onClick = onStopClick,
                    shape = CircleShape,
                    color = StatusError.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, StatusError.copy(alpha = 0.5f)),
                    modifier = Modifier.testTag("stop_speaking_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = "Stop speaking or cancel",
                            tint = StatusError,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Stop",
                            style = MaterialTheme.typography.labelMedium,
                            color = StatusError
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Main Glassmorphic Composer Card (matching attached reference image)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = GlassSurface,
            border = BorderStroke(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        NeonCyan.copy(alpha = if (voiceMode == VoiceMode.REALTIME_LIVE) 0.7f else 0.25f),
                        HoloViolet.copy(alpha = if (voiceMode == VoiceMode.REALTIME_LIVE) 0.7f else 0.28f),
                        Color.White.copy(alpha = 0.1f)
                    )
                )
            )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                // Input Row
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = "Message FRIDAY...",
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextTertiary
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = onInputChange,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                        cursorBrush = SolidColor(NeonCyan),
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { if (inputText.isNotBlank()) onSend() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("message_input")
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Action Row: + | Normal Mic | Real-time Mic | Send
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Attach File (+)
                    IconButton(
                        onClick = onAttachFile,
                        modifier = Modifier
                            .background(Color.White.copy(alpha = 0.06f), CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.1f), CircleShape)
                            .testTag("attach_file_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Attach file or open tools",
                            tint = TextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // Dual Mic Controls (Center)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        val normalActive = voiceMode == VoiceMode.NORMAL_MIC && avatarState == AvatarState.LISTENING
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                onClick = onNormalMicClick,
                                shape = CircleShape,
                                color = if (normalActive) StatusListening.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(
                                    width = if (normalActive) 1.8.dp else 1.dp,
                                    color = if (normalActive) StatusListening else Color.White.copy(alpha = 0.18f)
                                ),
                                modifier = Modifier.testTag("normal_mic_button")
                            ) {
                                Box(
                                    modifier = Modifier.size(48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Mic,
                                        contentDescription = "Normal Mic: tap to speak a command",
                                        tint = if (normalActive) StatusListening else TextPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Normal Mic",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (normalActive) StatusListening else TextSecondary
                            )
                        }

                        // Subtle vertical divider echoing reference image
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(34.dp)
                                .background(Color.White.copy(alpha = 0.12f))
                        )

                        val liveActive = voiceMode == VoiceMode.REALTIME_LIVE
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                onClick = onRealtimeMicClick,
                                shape = CircleShape,
                                color = if (liveActive) HoloViolet.copy(alpha = 0.35f) else ElectricBlue.copy(alpha = 0.18f),
                                border = BorderStroke(
                                    width = if (liveActive) 2.dp else 1.4.dp,
                                    color = if (liveActive) StatusLive else HoloViolet.copy(alpha = 0.65f)
                                ),
                                modifier = Modifier.testTag("realtime_mic_button")
                            ) {
                                Box(
                                    modifier = Modifier.size(54.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.GraphicEq,
                                        contentDescription = "Real-time Live Mic for continuous voice conversation",
                                        tint = if (liveActive) Color.White else NeonCyan,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (liveActive) "LIVE" else "Real-time Mic",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (liveActive) NeonCyan else TextSecondary
                            )
                        }
                    }

                    // Send Button
                    Surface(
                        onClick = onSend,
                        enabled = inputText.isNotBlank(),
                        shape = CircleShape,
                        color = if (inputText.isNotBlank()) HoloViolet else Color.White.copy(alpha = 0.08f),
                        modifier = Modifier.testTag("send_message_button")
                    ) {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send message",
                                tint = if (inputText.isNotBlank()) Color.White else TextTertiary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
