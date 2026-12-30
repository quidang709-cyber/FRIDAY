package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.WebView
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.StaticAnalysisReport
import com.example.model.CodingProject
import com.example.model.ProjectFile
import com.example.model.ProjectLanguage
import com.example.ui.components.GlassCard
import com.example.ui.components.GlowPillChip
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NodeSkillsGreen
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

private enum class WorkspaceTab(val label: String) {
    BUILD("Builder"),
    CODE("Editor"),
    CONSOLE("Console"),
    PREVIEW("Preview")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CodingAgentScreen(
    projects: List<CodingProject>,
    activeProjectId: String?,
    files: List<ProjectFile>,
    busy: Boolean,
    analysisReport: StaticAnalysisReport?,
    onBack: () -> Unit,
    onSelectProject: (String) -> Unit,
    onGenerateProject: (String, ProjectLanguage) -> Unit,
    onSaveFile: (String, ProjectFile, String) -> Unit,
    onRunAnalysis: () -> Unit,
    onFixFile: (String, ProjectFile, String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onExportZip: (android.net.Uri) -> Unit
) {
    var activeTab by remember { mutableStateOf(WorkspaceTab.BUILD) }
    var prompt by remember { mutableStateOf("") }
    var targetLang by remember { mutableStateOf(ProjectLanguage.Kotlin) }
    var selectedFileId by remember { mutableStateOf<String?>(null) }
    var editorText by remember { mutableStateOf("") }
    var fixInstruction by remember { mutableStateOf("") }

    val activeProject = projects.firstOrNull { it.id == activeProjectId }
    val selectedFile = files.firstOrNull { it.id == selectedFileId } ?: files.firstOrNull()

    LaunchedEffect(selectedFile?.id, selectedFile?.content) {
        editorText = selectedFile?.content.orEmpty()
    }

    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) onExportZip(uri)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "Coding Agent",
            subtitle = activeProject?.name ?: "Autonomous multi-file software workspace",
            accentColor = NeonCyan,
            onBack = onBack,
            trailing = {
                if (activeProject != null && files.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            val safeName = activeProject.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "friday_project" }
                            exportZipLauncher.launch("$safeName.zip")
                        },
                        modifier = Modifier.testTag("export_project_zip_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = "Export project as ZIP", tint = NeonCyan)
                    }
                }
            }
        )

        // Workspace Tab Strip
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(WorkspaceTab.entries) { tab ->
                GlowPillChip(
                    label = tab.label,
                    accent = NeonCyan,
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
                WorkspaceTab.BUILD -> {
                    item {
                        GlassCard(borderColor = NeonCyan.copy(alpha = 0.4f)) {
                            Text("Generate New Project", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Describe an app, website, or script. FRIDAY plans architecture and generates real multi-file source code.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = prompt,
                                onValueChange = { prompt = it },
                                placeholder = { Text("e.g., Build a responsive dark portfolio website with HTML/CSS/JS") },
                                minLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("coding_prompt_input")
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ProjectLanguage.entries.forEach { lang ->
                                    GlowPillChip(
                                        label = lang.name,
                                        accent = NeonCyan,
                                        selected = targetLang == lang,
                                        onClick = { targetLang = lang }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    onGenerateProject(prompt, targetLang)
                                    prompt = ""
                                },
                                enabled = !busy && prompt.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = VoidBlack),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("generate_project_button")
                            ) {
                                if (busy) {
                                    CircularProgressIndicator(modifier = Modifier.width(20.dp).height(20.dp), strokeWidth = 2.dp, color = VoidBlack)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Generating project...")
                                } else {
                                    Icon(Icons.Default.Build, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Plan & Generate Files")
                                }
                            }
                        }
                    }

                    if (projects.isNotEmpty()) {
                        item {
                            Text("Saved Projects", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        items(projects, key = { it.id }) { proj ->
                            GlassCard(
                                borderColor = if (proj.id == activeProjectId) NeonCyan.copy(alpha = 0.7f) else androidx.compose.ui.graphics.Color.White.copy(alpha = 0.1f)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(proj.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        Text(
                                            "${proj.language} • ${proj.status}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NeonCyan
                                        )
                                        if (proj.plan.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                proj.plan.take(220),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary
                                            )
                                        }
                                    }
                                    Row {
                                        OutlinedButton(onClick = {
                                            onSelectProject(proj.id)
                                            activeTab = WorkspaceTab.CODE
                                        }) {
                                            Text("Open")
                                        }
                                        IconButton(onClick = { onDeleteProject(proj.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete project", tint = StatusError)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                WorkspaceTab.CODE -> {
                    item {
                        if (activeProject == null || files.isEmpty()) {
                            GlassCard {
                                Text("No project files selected", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text("Generate or open a project in the Builder tab.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        } else {
                            // Project Explorer strip
                            Text("Project Explorer (${files.size} files)", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
                            Spacer(modifier = Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(files, key = { it.id }) { file ->
                                    GlowPillChip(
                                        label = file.path,
                                        accent = NeonCyan,
                                        selected = selectedFile?.id == file.id,
                                        onClick = { selectedFileId = file.id }
                                    )
                                }
                            }
                        }
                    }

                    if (activeProject != null && selectedFile != null) {
                        item {
                            GlassCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        selectedFile.path,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = NeonCyan
                                    )
                                    Button(
                                        onClick = { onSaveFile(activeProject.id, selectedFile, editorText) },
                                        colors = ButtonDefaults.buttonColors(containerColor = NodeSkillsGreen, contentColor = VoidBlack)
                                    ) {
                                        Icon(Icons.Default.Save, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Save")
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = editorText,
                                    onValueChange = { editorText = it },
                                    textStyle = TextStyle(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp,
                                        color = TextPrimary
                                    ),
                                    minLines = 14,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("code_editor_input")
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = fixInstruction,
                                    onValueChange = { fixInstruction = it },
                                    placeholder = { Text("Describe bug fix or improvement for AI...") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        onFixFile(
                                            activeProject.id,
                                            selectedFile,
                                            fixInstruction.ifBlank { "Audit and fix syntax or logic issues in this file." }
                                        )
                                        fixInstruction = ""
                                    },
                                    enabled = !busy,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.AutoFixHigh, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Fix / Improve with FRIDAY")
                                }
                            }
                        }
                    }
                }

                WorkspaceTab.CONSOLE -> {
                    item {
                        GlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Build & Error Console", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Button(
                                    onClick = onRunAnalysis,
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = VoidBlack)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Run Check")
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            if (analysisReport == null) {
                                Text(
                                    "Tap Run Check to validate syntax structure across project files. Native Gradle/APK compilation requires external Android SDK tools after exporting the ZIP.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            } else {
                                Text(
                                    text = if (analysisReport.passed) "STATIC CHECK PASSED" else "ISSUES DETECTED (${analysisReport.errors.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (analysisReport.passed) StatusSuccess else StatusError
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                analysisReport.errors.forEach { err ->
                                    Text("ERROR: $err", style = MaterialTheme.typography.labelSmall, color = StatusError)
                                }
                                analysisReport.warnings.forEach { warn ->
                                    Text("WARN: $warn", style = MaterialTheme.typography.labelSmall, color = StatusWarning)
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = analysisReport.log,
                                    style = TextStyle(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = TextSecondary,
                                        lineHeight = 16.sp
                                    )
                                )
                            }
                        }
                    }
                }

                WorkspaceTab.PREVIEW -> {
                    item {
                        val htmlFile = files.firstOrNull { it.path.endsWith(".html", ignoreCase = true) }
                        if (htmlFile == null) {
                            GlassCard {
                                Text("No HTML Preview Available", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    "Generate a web project containing index.html to preview it safely inside this sandboxed window.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        } else {
                            GlassCard {
                                Text("Sandboxed Preview: ${htmlFile.path}", style = MaterialTheme.typography.labelMedium, color = NeonCyan)
                                Spacer(modifier = Modifier.height(8.dp))
                                HtmlPreviewWebView(
                                    htmlContent = htmlFile.content,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(420.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun HtmlPreviewWebView(htmlContent: String, modifier: Modifier = Modifier) {
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = false // Safe sandboxed static preview (no untrusted script execution)
                settings.allowFileAccess = false
                settings.allowContentAccess = false
            }
        },
        update = { webView ->
            webView.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
        },
        modifier = modifier
    )
}
