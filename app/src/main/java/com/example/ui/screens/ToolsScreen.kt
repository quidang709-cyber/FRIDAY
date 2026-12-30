package com.example.ui.screens

import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.DeviceControlEngine
import com.example.data.FetchedWebPage
import com.example.data.PickedFileInfo
import com.example.model.PendingDeviceAction
import com.example.ui.components.GlassCard
import com.example.ui.components.GlowPillChip
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NodeMemoryBlue
import com.example.ui.theme.NodeSkillsGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

private enum class ToolsTab(val label: String) {
    DEVICE("Device Control"),
    RESEARCH("Web Research"),
    FILES("File Assistant")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsScreen(
    deviceControl: DeviceControlEngine,
    researchBusy: Boolean,
    lastWebPage: FetchedWebPage?,
    webSummary: String,
    pickedFile: PickedFileInfo?,
    fileSummary: String,
    onBack: () -> Unit,
    onRequestDeviceAction: (PendingDeviceAction) -> Unit,
    onResearchUrl: (String) -> Unit,
    onOpenDocumentUri: (android.net.Uri) -> Unit,
    onSummarizeFile: () -> Unit,
    onExportText: (android.net.Uri, String) -> Unit
) {
    var activeTab by remember { mutableStateOf(ToolsTab.DEVICE) }
    var urlInput by remember { mutableStateOf("") }
    var reminderTitle by remember { mutableStateOf("") }
    var smsBody by remember { mutableStateOf("") }
    var draftContent by remember { mutableStateOf("") }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onOpenDocumentUri(uri) }

    val saveDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            val content = fileSummary.ifBlank { draftContent }.ifBlank { "Created by FRIDAY AI." }
            onExportText(uri, content)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "Device & Tools",
            subtitle = "Authorized Android Intents, Web Research & File Picker",
            accentColor = NodeSkillsGreen,
            onBack = onBack
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            ToolsTab.entries.forEach { tab ->
                GlowPillChip(
                    label = tab.label,
                    accent = NodeSkillsGreen,
                    selected = activeTab == tab,
                    onClick = { activeTab = tab }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                ToolsTab.DEVICE -> {
                    item {
                        GlassCard(borderColor = NodeSkillsGreen.copy(alpha = 0.35f)) {
                            Text("Quick Android Controls", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Every action asks confirmation and runs through authorized Android Intents.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GlowPillChip(
                                    label = "YouTube",
                                    accent = NeonCyan,
                                    icon = Icons.Default.OpenInBrowser,
                                    onClick = {
                                        onRequestDeviceAction(
                                            deviceControl.confirmOpenApp("Open YouTube", "com.google.android.youtube", "https://www.youtube.com")
                                        )
                                    }
                                )
                                GlowPillChip(
                                    label = "Browser",
                                    accent = NeonCyan,
                                    icon = Icons.Default.Language,
                                    onClick = {
                                        onRequestDeviceAction(deviceControl.confirmOpenUrl("Open Browser", "https://www.google.com"))
                                    }
                                )
                                GlowPillChip(
                                    label = "Camera",
                                    accent = NeonCyan,
                                    icon = Icons.Default.CameraAlt,
                                    onClick = {
                                        onRequestDeviceAction(
                                            PendingDeviceAction(
                                                id = "cam",
                                                title = "Launch Camera",
                                                description = "Opens your device camera app.",
                                                execute = {
                                                    deviceControl.parseCommand("open camera", 1f)
                                                        .let { cmd ->
                                                            if (cmd is com.example.data.ParsedVoiceCommand.DeviceAction) cmd.pending.execute()
                                                            else Result.failure(IllegalStateException("Camera intent unavailable"))
                                                        }
                                                }
                                            )
                                        )
                                    }
                                )
                                GlowPillChip(
                                    label = "Settings",
                                    accent = NodeSkillsGreen,
                                    icon = Icons.Default.Settings,
                                    onClick = {
                                        onRequestDeviceAction(deviceControl.confirmSettings("Open Settings", Settings.ACTION_SETTINGS))
                                    }
                                )
                                GlowPillChip(
                                    label = "Wi-Fi",
                                    accent = NodeSkillsGreen,
                                    onClick = {
                                        onRequestDeviceAction(deviceControl.confirmSettings("Open Wi-Fi Settings", Settings.ACTION_WIFI_SETTINGS))
                                    }
                                )
                                GlowPillChip(
                                    label = "Bluetooth",
                                    accent = NodeSkillsGreen,
                                    onClick = {
                                        onRequestDeviceAction(deviceControl.confirmSettings("Open Bluetooth Settings", Settings.ACTION_BLUETOOTH_SETTINGS))
                                    }
                                )
                                GlowPillChip(
                                    label = "Set Alarm",
                                    accent = NodeMemoryBlue,
                                    icon = Icons.Default.Alarm,
                                    onClick = {
                                        onRequestDeviceAction(deviceControl.createAlarmAction(8, 0, "FRIDAY Alarm"))
                                    }
                                )
                            }
                        }
                    }
                    item {
                        GlassCard {
                            Text("Create Calendar Reminder", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = reminderTitle,
                                onValueChange = { reminderTitle = it },
                                placeholder = { Text("Reminder title...") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    onRequestDeviceAction(deviceControl.createReminderAction(reminderTitle.ifBlank { "FRIDAY Reminder" }))
                                    reminderTitle = ""
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NodeSkillsGreen, contentColor = VoidBlack),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Prepare Reminder")
                            }
                        }
                    }
                    item {
                        GlassCard {
                            Text("Prepare SMS Message", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = smsBody,
                                onValueChange = { smsBody = it },
                                placeholder = { Text("Message draft...") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    onRequestDeviceAction(deviceControl.prepareSmsAction("", smsBody))
                                    smsBody = ""
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Message, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open SMS Composer")
                            }
                        }
                    }
                }

                ToolsTab.RESEARCH -> {
                    item {
                        GlassCard(borderColor = NeonCyan.copy(alpha = 0.35f)) {
                            Text("Grounded Web Research", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Enter an HTTPS URL to fetch its real page text and summarize with citations. FRIDAY never invents unverified links.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = urlInput,
                                onValueChange = { urlInput = it },
                                placeholder = { Text("https://developer.android.com/compose") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("research_url_input")
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { onResearchUrl(urlInput) },
                                enabled = !researchBusy && urlInput.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = VoidBlack),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (researchBusy) {
                                    CircularProgressIndicator(modifier = Modifier.width(18.dp).height(18.dp), strokeWidth = 2.dp, color = VoidBlack)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Fetching & Summarizing...")
                                } else {
                                    Text("Fetch & Summarize")
                                }
                            }
                        }
                    }
                    if (lastWebPage != null) {
                        item {
                            GlassCard {
                                Text(lastWebPage.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text("Source: ${lastWebPage.url} (HTTP ${lastWebPage.statusCode})", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                                Spacer(modifier = Modifier.height(8.dp))
                                if (webSummary.isNotBlank()) {
                                    Text(webSummary, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = { onRequestDeviceAction(deviceControl.confirmOpenUrl("Open Source", lastWebPage.url)) }
                                ) {
                                    Text("Open in Browser")
                                }
                            }
                        }
                    }
                }

                ToolsTab.FILES -> {
                    item {
                        GlassCard(borderColor = NodeMemoryBlue.copy(alpha = 0.35f)) {
                            Text("File Assistant (SAF Zero-Permission)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Pick documents or source files using Android's system file picker without broad storage permissions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { openDocLauncher.launch(arrayOf("text/*", "application/json", "*/*")) },
                                    colors = ButtonDefaults.buttonColors(containerColor = NodeMemoryBlue, contentColor = VoidBlack),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Description, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Open File")
                                }
                                OutlinedButton(
                                    onClick = { saveDocLauncher.launch("friday_note.txt") },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Export TXT")
                                }
                            }
                        }
                    }
                    if (pickedFile != null) {
                        item {
                            GlassCard {
                                Text(pickedFile.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text("${pickedFile.mimeType} • ${pickedFile.sizeBytes} chars loaded", style = MaterialTheme.typography.labelSmall, color = NodeMemoryBlue)
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = onSummarizeFile,
                                    enabled = !researchBusy,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (researchBusy) "Summarizing..." else "Summarize with FRIDAY")
                                }
                                if (fileSummary.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(fileSummary, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                } else {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(pickedFile.textContent.take(800), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                        }
                    }
                    item {
                        GlassCard {
                            Text("Quick Note Export", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = draftContent,
                                onValueChange = { draftContent = it },
                                placeholder = { Text("Write text content to export as a file...") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}
