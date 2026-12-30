package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.ApiKeyProvider
import com.example.core.SecureKeyStore
import com.example.model.AiProviderMode
import com.example.model.ProviderHealth
import com.example.model.TtsEngineMode
import com.example.model.UserSettings
import com.example.model.VoiceProfile
import com.example.ui.components.GlassCard
import com.example.ui.components.GlowPillChip
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.HoloViolet
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NodeMemoryBlue
import com.example.ui.theme.NodeSettingsWhite
import com.example.ui.theme.NodeSkillsGreen
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    voices: List<VoiceProfile>,
    keyStore: SecureKeyStore,
    grokHealth: ProviderHealth,
    geminiHealth: ProviderHealth,
    fishHealth: ProviderHealth,
    hasMicPermission: Boolean,
    speechServiceAvailable: Boolean,
    userEmail: String,
    onBack: () -> Unit,
    onUpdateSettings: (Map<String, Any>) -> Unit,
    onSaveApiKey: (ApiKeyProvider, String) -> Unit,
    onDeleteApiKey: (ApiKeyProvider) -> Unit,
    onTestGrok: () -> Unit,
    onTestGemini: () -> Unit,
    onTestFish: () -> Unit,
    onAddVoice: (String, String, String, Boolean) -> Unit,
    onUpdateVoice: (String, String, String, String) -> Unit,
    onSetDefaultVoice: (String) -> Unit,
    onDeleteVoice: (String) -> Unit,
    onTestVoice: (VoiceProfile) -> Unit,
    onRequestMicPermission: () -> Unit,
    onSignOut: () -> Unit
) {
    var editingKeyProvider by remember { mutableStateOf<ApiKeyProvider?>(null) }
    var showVoiceDialog by remember { mutableStateOf(false) }
    var editingVoice by remember { mutableStateOf<VoiceProfile?>(null) }
    var keyRevision by remember { mutableIntStateOf(0) }
    var sliderSpeed by remember { mutableFloatStateOf(settings.voiceSpeed.toFloat().coerceIn(0.6f, 2.0f)) }
    LaunchedEffect(settings.voiceSpeed) {
        sliderSpeed = settings.voiceSpeed.toFloat().coerceIn(0.6f, 2.0f)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "Settings & API Hub",
            subtitle = "Dual AI brains, encrypted keys, Fish Audio voices & controls",
            accentColor = NodeSettingsWhite,
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. AI BRAIN SETTINGS
            item {
                GlassCard(borderColor = NeonCyan.copy(alpha = 0.35f)) {
                    Text("AI Brain Configuration", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Grok (xAI) is primary when a key is saved; Gemini via Firebase AI Logic backs it up automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AiProviderMode.entries.forEach { mode ->
                            GlowPillChip(
                                label = mode.shortLabel,
                                accent = NeonCyan,
                                selected = settings.activeProvider == mode.name,
                                onClick = {
                                    onUpdateSettings(
                                        mapOf(
                                            "activeProvider" to mode.name,
                                            "dualBrainEnabled" to (mode == AiProviderMode.DUAL)
                                        )
                                    )
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    SettingSwitchRow(
                        title = "Dual Brain Comparison Mode",
                        subtitle = "Ask Grok & Gemini together, compare replies, and synthesize.",
                        checked = settings.dualBrainEnabled,
                        onCheckedChange = {
                            onUpdateSettings(
                                mapOf(
                                    "dualBrainEnabled" to it,
                                    "activeProvider" to if (it) AiProviderMode.DUAL.name else AiProviderMode.AUTO.name
                                )
                            )
                        }
                    )
                    SettingSwitchRow(
                        title = "High Thinking Mode (Gemini 4 Carbon)",
                        subtitle = "Uses deep reasoning for complex queries and coding plans.",
                        checked = settings.highThinkingEnabled,
                        onCheckedChange = { onUpdateSettings(mapOf("highThinkingEnabled" to it)) }
                    )
                }
            }

            // 2. ENCRYPTED API KEY MANAGER
            item {
                GlassCard(borderColor = HoloViolet.copy(alpha = 0.4f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Key, contentDescription = null, tint = HoloViolet)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("API Key Manager (Keystore AES-GCM)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Keys stay encrypted on this device and are never logged or stored in cloud code. Gemini works out of the box via Firebase AI Logic with no key required.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Read keyRevision to refresh masked status after saves/deletes
                    val _rev = keyRevision
                    ApiKeyRow(
                        provider = ApiKeyProvider.GROK,
                        masked = if (_rev >= 0) keyStore.getMaskedKey(ApiKeyProvider.GROK) else "",
                        health = grokHealth,
                        onEdit = { editingKeyProvider = ApiKeyProvider.GROK },
                        onDelete = {
                            onDeleteApiKey(ApiKeyProvider.GROK)
                            keyRevision++
                        },
                        onTest = onTestGrok
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    ApiKeyRow(
                        provider = ApiKeyProvider.GEMINI,
                        masked = if (keyStore.hasKey(ApiKeyProvider.GEMINI)) keyStore.getMaskedKey(ApiKeyProvider.GEMINI) else "Managed by Firebase AI Logic",
                        health = geminiHealth,
                        onEdit = { editingKeyProvider = ApiKeyProvider.GEMINI },
                        onDelete = {
                            onDeleteApiKey(ApiKeyProvider.GEMINI)
                            keyRevision++
                        },
                        onTest = onTestGemini,
                        allowDelete = keyStore.hasKey(ApiKeyProvider.GEMINI)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    ApiKeyRow(
                        provider = ApiKeyProvider.FISH_AUDIO,
                        masked = keyStore.getMaskedKey(ApiKeyProvider.FISH_AUDIO),
                        health = fishHealth,
                        onEdit = { editingKeyProvider = ApiKeyProvider.FISH_AUDIO },
                        onDelete = {
                            onDeleteApiKey(ApiKeyProvider.FISH_AUDIO)
                            keyRevision++
                        },
                        onTest = onTestFish
                    )
                }
            }

            // 3. VOICE SPEED CONTROL (NO Slow preset button per spec!)
            item {
                GlassCard(borderColor = NodeMemoryBlue.copy(alpha = 0.35f)) {
                    Text("Intelligent Voice Speed", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Say \"Friday, speak faster\", \"speak slower\", or \"speak normally\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Playback speed: ${"%.1f".format(sliderSpeed)}x",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonCyan
                        )
                        OutlinedButton(
                            onClick = {
                                sliderSpeed = 1.0f
                                onUpdateSettings(mapOf("voiceSpeed" to 1.0))
                            },
                            modifier = Modifier.testTag("reset_voice_speed_button")
                        ) {
                            Text("Natural (1.0x)")
                        }
                    }
                    Slider(
                        value = sliderSpeed,
                        onValueChange = { sliderSpeed = it },
                        onValueChangeFinished = {
                            onUpdateSettings(mapOf("voiceSpeed" to sliderSpeed.toDouble()))
                        },
                        valueRange = 0.6f..2.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = NeonCyan,
                            activeTrackColor = NeonCyan
                        ),
                        modifier = Modifier.testTag("voice_speed_slider")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Voice Output Engine", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TtsEngineMode.entries.forEach { engine ->
                            GlowPillChip(
                                label = engine.label,
                                accent = NodeMemoryBlue,
                                selected = settings.ttsEngine == engine.name,
                                onClick = { onUpdateSettings(mapOf("ttsEngine" to engine.name)) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingSwitchRow(
                        title = "Auto-listen after speaking",
                        subtitle = "Automatically resume microphone in Real-time Live mode.",
                        checked = settings.autoListenAfterSpeech,
                        onCheckedChange = { onUpdateSettings(mapOf("autoListenAfterSpeech" to it)) }
                    )
                }
            }

            // 4. FISH AUDIO CUSTOM VOICE ID MANAGER
            item {
                GlassCard(borderColor = NodeSkillsGreen.copy(alpha = 0.35f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = NodeSkillsGreen)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Fish Audio Voices", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        IconButton(
                            onClick = { showVoiceDialog = true },
                            modifier = Modifier.testTag("add_voice_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add Fish Audio voice ID", tint = NodeSkillsGreen)
                        }
                    }
                    Text(
                        "Store custom Fish Audio Voice IDs separately from your API key.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (voices.isEmpty()) {
                        Text(
                            "No custom voice profiles yet. Tap + to add a Voice ID.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    } else {
                        voices.forEach { profile ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(profile.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                        if (profile.defaultVoice) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(Icons.Default.CheckCircle, contentDescription = "Default voice", tint = StatusSuccess, modifier = Modifier.width(16.dp))
                                        }
                                    }
                                    Text(
                                        "ID: ${profile.fishVoiceId.take(24)}${if (profile.fishVoiceId.length > 24) "…" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                                Row {
                                    IconButton(onClick = { onTestVoice(profile) }) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = "Test voice", tint = NeonCyan)
                                    }
                                    IconButton(onClick = { onSetDefaultVoice(profile.id) }) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = "Set default voice", tint = if (profile.defaultVoice) StatusSuccess else TextSecondary)
                                    }
                                    IconButton(onClick = { editingVoice = profile }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit voice", tint = TextPrimary)
                                    }
                                    IconButton(onClick = { onDeleteVoice(profile.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete voice", tint = StatusError)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. DEVICE PERMISSIONS, APPEARANCE, LANGUAGE & ACCOUNT
            item {
                GlassCard {
                    Text("Device & Appearance", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Microphone Permission", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Text(
                                if (hasMicPermission) "Granted • Speech API ${if (speechServiceAvailable) "ready" else "unavailable"}" else "Required for Normal & Live Mic",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hasMicPermission) StatusSuccess else StatusError
                            )
                        }
                        if (!hasMicPermission) {
                            OutlinedButton(onClick = onRequestMicPermission) {
                                Text("Grant")
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingSwitchRow(
                        title = "Holographic Glow Effects",
                        subtitle = "Enable ambient nebula and neural node connections.",
                        checked = settings.holographicEffects,
                        onCheckedChange = { onUpdateSettings(mapOf("holographicEffects" to it)) }
                    )
                    SettingSwitchRow(
                        title = "Animations",
                        subtitle = "Enable orbital ring rotation and circuit pulses.",
                        checked = settings.animationsEnabled,
                        onCheckedChange = { onUpdateSettings(mapOf("animationsEnabled" to it)) }
                    )
                    SettingSwitchRow(
                        title = "Memory Enabled",
                        subtitle = "Allow FRIDAY to reference saved personal memories.",
                        checked = settings.memoryEnabled,
                        onCheckedChange = { onUpdateSettings(mapOf("memoryEnabled" to it)) }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Language", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlowPillChip(
                            label = "English",
                            accent = NeonCyan,
                            selected = settings.languageCode == "en",
                            onClick = { onUpdateSettings(mapOf("languageCode" to "en")) }
                        )
                        GlowPillChip(
                            label = "हिन्दी (Hindi)",
                            accent = NeonCyan,
                            selected = settings.languageCode == "hi",
                            onClick = { onUpdateSettings(mapOf("languageCode" to "hi")) }
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Signed in as $userEmail", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onSignOut,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StatusError.copy(alpha = 0.2f),
                            contentColor = StatusError
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sign_out_button")
                    ) {
                        Text("Sign Out")
                    }
                }
            }
        }
    }

    editingKeyProvider?.let { provider ->
        var rawKey by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { editingKeyProvider = null },
            title = { Text("Configure ${provider.label}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Stored locally using Android Keystore AES-256-GCM encryption. Endpoint: ${provider.endpointHint}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = rawKey,
                        onValueChange = { rawKey = it },
                        label = { Text("API Key") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveApiKey(provider, rawKey)
                        keyRevision++
                        editingKeyProvider = null
                    },
                    enabled = rawKey.isNotBlank()
                ) {
                    Text("Encrypt & Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingKeyProvider = null }) { Text("Cancel") }
            }
        )
    }

    if (showVoiceDialog || editingVoice != null) {
        val current = editingVoice
        var name by remember { mutableStateOf(current?.name.orEmpty()) }
        var voiceId by remember { mutableStateOf(current?.fishVoiceId.orEmpty()) }
        var notes by remember { mutableStateOf(current?.notes.orEmpty()) }
        var makeDefault by remember { mutableStateOf(current?.defaultVoice ?: voices.isEmpty()) }

        AlertDialog(
            onDismissRequest = {
                showVoiceDialog = false
                editingVoice = null
            },
            title = { Text(if (current == null) "Add Fish Audio Voice" else "Edit Voice Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Profile Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = voiceId,
                        onValueChange = { voiceId = it },
                        label = { Text("Fish Audio Voice ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (current == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Set as default voice", style = MaterialTheme.typography.bodySmall)
                            Switch(checked = makeDefault, onCheckedChange = { makeDefault = it })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (current == null) onAddVoice(name, voiceId, notes, makeDefault)
                        else onUpdateVoice(current.id, name, voiceId, notes)
                        showVoiceDialog = false
                        editingVoice = null
                    },
                    enabled = name.isNotBlank() && voiceId.isNotBlank()
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showVoiceDialog = false
                    editingVoice = null
                }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ApiKeyRow(
    provider: ApiKeyProvider,
    masked: String,
    health: ProviderHealth,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onTest: () -> Unit,
    allowDelete: Boolean = masked.isNotBlank()
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(provider.label, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text(
                    if (masked.isBlank()) "Not configured" else masked,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (masked.isBlank()) TextSecondary else NeonCyan
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (health.checking) {
                    CircularProgressIndicator(modifier = Modifier.width(18.dp).height(18.dp), strokeWidth = 2.dp)
                } else {
                    TextButton(onClick = onTest) { Text("Test") }
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit API key", tint = TextPrimary)
                }
                if (allowDelete) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete API key", tint = StatusError)
                    }
                }
            }
        }
        val statusText = buildString {
            append(health.status)
            if (health.latencyMs > 0) append(" (${health.latencyMs}ms)")
            if (health.error.isNotBlank()) append(" • ${health.error.take(100)}")
        }
        Text(
            text = statusText,
            style = MaterialTheme.typography.labelSmall,
            color = if (health.available) StatusSuccess else if (health.error.isNotBlank()) StatusError else TextSecondary
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
