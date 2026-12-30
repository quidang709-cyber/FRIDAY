package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.SecureKeyStore
import com.example.core.configureAppCheck
import com.example.core.signOut
import com.example.data.FridayRepository
import com.example.model.AppScreen
import com.example.ui.FridayViewModel
import com.example.ui.components.ObsidianBackground
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CharacterScreen
import com.example.ui.screens.CodingAgentScreen
import com.example.ui.screens.HomeHudScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SkillsScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.FridayTheme
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NodeCharacterRed
import com.example.ui.theme.NodeMemoryBlue
import com.example.ui.theme.NodeSettingsWhite
import com.example.ui.theme.NodeSkillsGreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StatusError
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // STEP 1: Mandatory App Check initialization with launch intent before UI / ViewModels / Firebase calls
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            FridayTheme {
                FridayAppRoot()
            }
        }
    }
}

@Composable
private fun FridayAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = currentUser!!.uid
        val email = currentUser!!.email.orEmpty().ifBlank { "Google Account" }
        key(uid) {
            FridayAuthenticatedShell(
                uid = uid,
                userEmail = email
            )
        }
    }
}

@Composable
private fun FridayAuthenticatedShell(
    uid: String,
    userEmail: String
) {
    val context = LocalContext.current
    val app = context.applicationContext as android.app.Application
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: FridayViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                FridayViewModel(
                    application = app,
                    repository = FridayRepository(app),
                    keyStore = SecureKeyStore(app)
                )
            }
        }
    )

    val settings by vm.settings.collectAsStateWithLifecycle()
    val memories by vm.memories.collectAsStateWithLifecycle()
    val voices by vm.voices.collectAsStateWithLifecycle()
    val skills by vm.skills.collectAsStateWithLifecycle()
    val conversations by vm.conversations.collectAsStateWithLifecycle()
    val activeConvId by vm.activeConversationId.collectAsStateWithLifecycle()
    val messages by vm.messages.collectAsStateWithLifecycle()
    val projects by vm.projects.collectAsStateWithLifecycle()
    val activeProjectId by vm.activeProjectId.collectAsStateWithLifecycle()
    val projectFiles by vm.projectFiles.collectAsStateWithLifecycle()

    val avatarState by vm.avatarState.collectAsStateWithLifecycle()
    val voiceMode by vm.voiceMode.collectAsStateWithLifecycle()
    val audioLevel by vm.audioLevel.collectAsStateWithLifecycle()
    val statusSubtitle by vm.statusSubtitle.collectAsStateWithLifecycle()
    val streamingReply by vm.streamingReply.collectAsStateWithLifecycle()
    val activeBrainLabel by vm.activeBrainLabel.collectAsStateWithLifecycle()
    val partialTranscript by vm.partialTranscript.collectAsStateWithLifecycle()
    val pendingAction by vm.pendingDeviceAction.collectAsStateWithLifecycle()
    val bannerMessage by vm.bannerMessage.collectAsStateWithLifecycle()

    val grokHealth by vm.grokHealth.collectAsStateWithLifecycle()
    val geminiHealth by vm.geminiHealth.collectAsStateWithLifecycle()
    val fishHealth by vm.fishHealth.collectAsStateWithLifecycle()
    val codingBusy by vm.codingBusy.collectAsStateWithLifecycle()
    val analysisReport by vm.analysisReport.collectAsStateWithLifecycle()
    val researchBusy by vm.researchBusy.collectAsStateWithLifecycle()
    val lastWebPage by vm.lastWebPage.collectAsStateWithLifecycle()
    val webSummary by vm.webSummary.collectAsStateWithLifecycle()
    val pickedFile by vm.pickedFile.collectAsStateWithLifecycle()
    val fileSummary by vm.fileSummary.collectAsStateWithLifecycle()

    var currentScreen by remember { mutableStateOf(AppScreen.HOME) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (!granted) {
            scope.launch {
                snackbarHostState.showSnackbar("Microphone permission is needed for voice input.")
            }
        }
    }

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearBanner()
        }
    }

    if (currentScreen != AppScreen.HOME) {
        BackHandler { currentScreen = AppScreen.HOME }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = ObsidianBg,
                drawerContentColor = TextPrimary,
                modifier = Modifier.width(288.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .padding(14.dp)
                ) {
                    Text(
                        text = "FRIDAY AI",
                        style = MaterialTheme.typography.headlineSmall,
                        color = NeonCyan
                    )
                    Text(
                        text = "Ultimate Master Edition 3.0",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            vm.startNewConversation()
                            currentScreen = AppScreen.HOME
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("New Chat")
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Modules", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    NavigationDrawerItem(
                        label = { Text("Memory") },
                        icon = { Icon(Icons.Default.Memory, contentDescription = null, tint = NodeMemoryBlue) },
                        selected = currentScreen == AppScreen.MEMORY,
                        onClick = { currentScreen = AppScreen.MEMORY; scope.launch { drawerState.close() } }
                    )
                    NavigationDrawerItem(
                        label = { Text("Skills") },
                        icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = NodeSkillsGreen) },
                        selected = currentScreen == AppScreen.SKILLS,
                        onClick = { currentScreen = AppScreen.SKILLS; scope.launch { drawerState.close() } }
                    )
                    NavigationDrawerItem(
                        label = { Text("Character") },
                        icon = { Icon(Icons.Default.Person, contentDescription = null, tint = NodeCharacterRed) },
                        selected = currentScreen == AppScreen.CHARACTER,
                        onClick = { currentScreen = AppScreen.CHARACTER; scope.launch { drawerState.close() } }
                    )
                    NavigationDrawerItem(
                        label = { Text("Coding Agent") },
                        icon = { Icon(Icons.Default.Code, contentDescription = null, tint = NeonCyan) },
                        selected = currentScreen == AppScreen.CODING,
                        onClick = { currentScreen = AppScreen.CODING; scope.launch { drawerState.close() } }
                    )
                    NavigationDrawerItem(
                        label = { Text("Device & Tools") },
                        icon = { Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = NodeSkillsGreen) },
                        selected = currentScreen == AppScreen.TOOLS,
                        onClick = { currentScreen = AppScreen.TOOLS; scope.launch { drawerState.close() } }
                    )
                    NavigationDrawerItem(
                        label = { Text("Settings & API Keys") },
                        icon = { Icon(Icons.Default.Settings, contentDescription = null, tint = NodeSettingsWhite) },
                        selected = currentScreen == AppScreen.SETTINGS,
                        onClick = { currentScreen = AppScreen.SETTINGS; scope.launch { drawerState.close() } }
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Recent Chats", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(conversations, key = { it.id }) { conv ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = {
                                        vm.selectConversation(conv.id)
                                        currentScreen = AppScreen.HOME
                                        scope.launch { drawerState.close() }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = conv.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = if (conv.id == activeConvId) NeonCyan else TextPrimary
                                    )
                                }
                                IconButton(onClick = { vm.deleteConversation(conv.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete conversation", tint = StatusError)
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = userEmail,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    ) {
        ObsidianBackground {
            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = innerPadding.calculateBottomPadding())
                ) {
                    when (currentScreen) {
                        AppScreen.HOME -> HomeHudScreen(
                            settings = settings,
                            messages = messages,
                            streamingReply = streamingReply,
                            partialTranscript = partialTranscript,
                            avatarState = avatarState,
                            voiceMode = voiceMode,
                            audioLevel = audioLevel,
                            statusSubtitle = statusSubtitle,
                            activeBrainLabel = activeBrainLabel,
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                            onNewChat = { vm.startNewConversation() },
                            onNavigate = { currentScreen = it },
                            onSendPrompt = { vm.submitPrompt(it, speakReply = true) },
                            onNormalMicClick = {
                                vm.onNormalMicClicked(hasMicPermission) {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            onRealtimeMicClick = {
                                vm.onRealtimeMicClicked(hasMicPermission) {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            onStopClick = { vm.stopAllVoiceAndAi() },
                            onAttachFile = { currentScreen = AppScreen.TOOLS },
                            onToggleDualBrain = {
                                val next = !settings.dualBrainEnabled
                                vm.updateSettings(
                                    mapOf(
                                        "dualBrainEnabled" to next,
                                        "activeProvider" to if (next) "DUAL" else "AUTO"
                                    )
                                )
                            }
                        )
                        AppScreen.MEMORY -> MemoryScreen(
                            memoryEnabled = settings.memoryEnabled,
                            memories = memories,
                            onBack = { currentScreen = AppScreen.HOME },
                            onToggleMasterMemory = { vm.updateSettings(mapOf("memoryEnabled" to it)) },
                            onAddMemory = vm::addMemory,
                            onUpdateMemory = vm::updateMemory,
                            onDeleteMemory = vm::deleteMemory
                        )
                        AppScreen.SKILLS -> SkillsScreen(
                            skills = skills,
                            onBack = { currentScreen = AppScreen.HOME },
                            onToggleSkill = vm::toggleSkill,
                            onAddCustomSkill = vm::addCustomSkill,
                            onDeleteSkill = vm::deleteSkill
                        )
                        AppScreen.CHARACTER -> CharacterScreen(
                            settings = settings,
                            onBack = { currentScreen = AppScreen.HOME },
                            onSaveCharacter = { traits, instructions, lang ->
                                vm.updateSettings(
                                    mapOf(
                                        "personalityTraits" to traits,
                                        "customInstructions" to instructions.trim().take(4000),
                                        "languageCode" to lang
                                    )
                                )
                                currentScreen = AppScreen.HOME
                            }
                        )
                        AppScreen.SETTINGS -> SettingsScreen(
                            settings = settings,
                            voices = voices,
                            keyStore = vm.keyStore,
                            grokHealth = grokHealth,
                            geminiHealth = geminiHealth,
                            fishHealth = fishHealth,
                            hasMicPermission = hasMicPermission,
                            speechServiceAvailable = vm.voiceEngine.isSpeechRecognitionAvailable(),
                            userEmail = userEmail,
                            onBack = { currentScreen = AppScreen.HOME },
                            onUpdateSettings = vm::updateSettings,
                            onSaveApiKey = vm::saveApiKey,
                            onDeleteApiKey = vm::deleteApiKey,
                            onTestGrok = vm::testGrokConnection,
                            onTestGemini = vm::testGeminiConnection,
                            onTestFish = vm::testFishConnection,
                            onAddVoice = vm::addVoiceProfile,
                            onUpdateVoice = vm::updateVoiceProfile,
                            onSetDefaultVoice = vm::setDefaultVoice,
                            onDeleteVoice = vm::deleteVoiceProfile,
                            onTestVoice = vm::testVoiceProfile,
                            onRequestMicPermission = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            onSignOut = {
                                vm.stopAllVoiceAndAi()
                                signOut(credentialManager, scope)
                            }
                        )
                        AppScreen.CODING -> CodingAgentScreen(
                            projects = projects,
                            activeProjectId = activeProjectId,
                            files = projectFiles,
                            busy = codingBusy,
                            analysisReport = analysisReport,
                            onBack = { currentScreen = AppScreen.HOME },
                            onSelectProject = vm::selectProject,
                            onGenerateProject = vm::generateCodingProject,
                            onSaveFile = vm::saveProjectFileEdit,
                            onRunAnalysis = vm::runStaticAnalysis,
                            onFixFile = vm::fixFileWithAi,
                            onDeleteProject = vm::deleteProject,
                            onExportZip = vm::exportProjectZip
                        )
                        AppScreen.TOOLS -> ToolsScreen(
                            deviceControl = vm.deviceControl,
                            researchBusy = researchBusy,
                            lastWebPage = lastWebPage,
                            webSummary = webSummary,
                            pickedFile = pickedFile,
                            fileSummary = fileSummary,
                            onBack = { currentScreen = AppScreen.HOME },
                            onRequestDeviceAction = vm::requestDeviceAction,
                            onResearchUrl = vm::researchUrl,
                            onOpenDocumentUri = vm::openDocumentUri,
                            onSummarizeFile = vm::summarizePickedFile,
                            onExportText = vm::exportTextFile
                        )
                    }
                }
            }
        }
    }

    pendingAction?.let { action ->
        AlertDialog(
            onDismissRequest = { vm.dismissPendingDeviceAction() },
            title = { Text(action.title) },
            text = { Text(action.description) },
            confirmButton = {
                Button(onClick = { vm.confirmPendingDeviceAction() }) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { vm.dismissPendingDeviceAction() }) {
                    Text("Cancel")
                }
            }
        )
    }
}
