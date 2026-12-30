package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppScreen
import com.example.model.AvatarState
import com.example.model.ChatMessage
import com.example.model.UserSettings
import com.example.model.VoiceMode
import com.example.ui.components.FridayBottomComposer
import com.example.ui.components.GlowPillChip
import com.example.ui.components.HolographicAvatar
import com.example.ui.components.LeftCircuitConnections
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.HoloViolet
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NodeCharacterRed
import com.example.ui.theme.NodeMemoryBlue
import com.example.ui.theme.NodeSettingsWhite
import com.example.ui.theme.NodeSkillsGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun HomeHudScreen(
    settings: UserSettings,
    messages: List<ChatMessage>,
    streamingReply: String,
    partialTranscript: String,
    avatarState: AvatarState,
    voiceMode: VoiceMode,
    audioLevel: Float,
    statusSubtitle: String,
    activeBrainLabel: String,
    onOpenDrawer: () -> Unit,
    onNewChat: () -> Unit,
    onNavigate: (AppScreen) -> Unit,
    onSendPrompt: (String) -> Unit,
    onNormalMicClick: () -> Unit,
    onRealtimeMicClick: () -> Unit,
    onStopClick: () -> Unit,
    onAttachFile: () -> Unit,
    onToggleDualBrain: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by remember { mutableStateOf("") }
    var showDualDetails by remember { mutableStateOf(true) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, streamingReply) {
        if (messages.isNotEmpty() || streamingReply.isNotEmpty()) {
            listState.animateScrollToItem((messages.size + if (streamingReply.isNotEmpty()) 1 else 0).coerceAtLeast(0))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // Futuristic Top Bar (echoing reference image minimalism)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onOpenDrawer,
                modifier = Modifier.testTag("open_drawer_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Menu,
                    contentDescription = "Open navigation menu and chat history",
                    tint = TextPrimary
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "FRIDAY AI",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = activeBrainLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onNewChat,
                    modifier = Modifier.testTag("new_chat_top_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AddComment,
                        contentDescription = "Start new conversation",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onToggleDualBrain,
                    modifier = Modifier.testTag("toggle_dual_brain_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Toggle Dual Brain comparison mode",
                        tint = if (settings.dualBrainEnabled) HoloViolet else NeonCyan,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Main Holographic Arena (Left Circuit Nodes + Central Avatar)
        val hasMessages = messages.isNotEmpty() || streamingReply.isNotEmpty()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(if (hasMessages) 0.42f else 0.72f)
        ) {
            // Animated circuit lines linking left nav icons to central orb
            LeftCircuitConnections(
                animationsEnabled = settings.animationsEnabled,
                modifier = Modifier.fillMaxSize()
            )

            // Left Vertical Glowing Navigation Nodes (MEMORY Blue, SKILLS Green, CHARACTER Red, SETTINGS White)
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .padding(start = 8.dp),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LeftCircuitNodeButton(
                    label = "MEMORY",
                    icon = Icons.Default.Memory,
                    accent = NodeMemoryBlue,
                    onClick = { onNavigate(AppScreen.MEMORY) },
                    testTag = "node_memory_button"
                )
                LeftCircuitNodeButton(
                    label = "SKILLS",
                    icon = Icons.Default.AutoAwesome,
                    accent = NodeSkillsGreen,
                    onClick = { onNavigate(AppScreen.SKILLS) },
                    testTag = "node_skills_button"
                )
                LeftCircuitNodeButton(
                    label = "CHARACTER",
                    icon = Icons.Default.Person,
                    accent = NodeCharacterRed,
                    onClick = { onNavigate(AppScreen.CHARACTER) },
                    testTag = "node_character_button"
                )
                LeftCircuitNodeButton(
                    label = "SETTINGS",
                    icon = Icons.Default.Settings,
                    accent = NodeSettingsWhite,
                    onClick = { onNavigate(AppScreen.SETTINGS) },
                    testTag = "node_settings_button"
                )
            }

            // Central Holographic AI Avatar
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(start = 52.dp, end = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier.size(if (hasMessages) 156.dp else 230.dp),
                    contentAlignment = Alignment.Center
                ) {
                    HolographicAvatar(
                        state = avatarState,
                        audioLevel = audioLevel,
                        holographicEffects = settings.holographicEffects,
                        animationsEnabled = settings.animationsEnabled
                    )
                }

                AnimatedVisibility(visible = !hasMessages) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (settings.languageCode == "hi") "आज क्या मदद करूँ?" else "What's on your mind today?",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (settings.languageCode == "hi") "मैं FRIDAY हूँ, आपकी पर्सनल AI असिस्टेंट।" else "I'm FRIDAY, your personal AI assistant.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                AnimatedVisibility(visible = partialTranscript.isNotBlank() && avatarState == AvatarState.LISTENING) {
                    Surface(
                        color = GlassSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.4f)),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        Text(
                            text = "\"$partialTranscript\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonCyan,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Quick Module Action Bar (Coding Agent + Device & Tools)
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                GlowPillChip(
                    label = "Coding Agent",
                    accent = NeonCyan,
                    icon = Icons.Default.Code,
                    selected = false,
                    onClick = { onNavigate(AppScreen.CODING) },
                    modifier = Modifier.testTag("chip_coding_agent")
                )
            }
            item {
                GlowPillChip(
                    label = "Device & Tools",
                    accent = NodeSkillsGreen,
                    icon = Icons.Default.PhoneAndroid,
                    selected = false,
                    onClick = { onNavigate(AppScreen.TOOLS) },
                    modifier = Modifier.testTag("chip_device_tools")
                )
            }
            item {
                GlowPillChip(
                    label = if (settings.dualBrainEnabled) "Dual Brain ON" else "Dual Brain OFF",
                    accent = HoloViolet,
                    selected = settings.dualBrainEnabled,
                    onClick = onToggleDualBrain,
                    modifier = Modifier.testTag("chip_dual_brain")
                )
            }
        }

        // Conversation Stream (with Dual Brain Comparison when available)
        if (hasMessages) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.58f)
                    .padding(horizontal = 12.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id.ifBlank { "${it.role}_${it.text.hashCode()}" } }) { msg ->
                    ChatBubble(
                        message = msg,
                        showDualComparison = showDualDetails,
                        onToggleDual = { showDualDetails = !showDualDetails }
                    )
                }
                if (streamingReply.isNotEmpty()) {
                    item(key = "streaming_active") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = GlassSurface,
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth(0.92f)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = activeBrainLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonCyan
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = streamingReply,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Reference-inspired Bottom Dual-Mic Composer
        FridayBottomComposer(
            inputText = inputText,
            onInputChange = { inputText = it },
            onSend = {
                val prompt = inputText
                inputText = ""
                onSendPrompt(prompt)
            },
            onAttachFile = onAttachFile,
            onNormalMicClick = onNormalMicClick,
            onRealtimeMicClick = onRealtimeMicClick,
            onStopClick = onStopClick,
            avatarState = avatarState,
            voiceMode = voiceMode,
            audioLevel = audioLevel,
            statusSubtitle = statusSubtitle
        )
    }
}

@Composable
private fun LeftCircuitNodeButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = accent.copy(alpha = 0.14f),
            border = BorderStroke(1.4.dp, accent.copy(alpha = 0.72f)),
            modifier = Modifier.testTag(testTag)
        ) {
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent.copy(alpha = 0.9f),
            maxLines = 1
        )
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessage,
    showDualComparison: Boolean,
    onToggleDual: () -> Unit
) {
    val isUser = message.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = if (isUser) HoloViolet.copy(alpha = 0.28f) else GlassSurface,
            border = BorderStroke(
                1.dp,
                if (isUser) HoloViolet.copy(alpha = 0.55f) else NeonCyan.copy(alpha = 0.22f)
            ),
            modifier = Modifier.fillMaxWidth(if (isUser) 0.82f else 0.94f)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                if (!isUser && message.providerUsed.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = message.providerUsed,
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan
                        )
                        if (message.grokReply.isNotBlank() && message.geminiReply.isNotBlank()) {
                            Surface(
                                onClick = onToggleDual,
                                shape = CircleShape,
                                color = HoloViolet.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = if (showDualComparison) "Hide Compare" else "Compare",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HoloViolet,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )

                if (showDualComparison && message.grokReply.isNotBlank() && message.geminiReply.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Color.White.copy(alpha = 0.1f))
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "GROK",
                        style = MaterialTheme.typography.labelSmall,
                        color = NodeCharacterRed
                    )
                    Text(
                        text = message.grokReply,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "GEMINI",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan
                    )
                    Text(
                        text = message.geminiReply,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
