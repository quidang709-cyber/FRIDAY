package com.example.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ApiKeyProvider
import com.example.core.SecureKeyStore
import com.example.data.AiBrainRepository
import com.example.data.DeviceControlEngine
import com.example.data.FetchedWebPage
import com.example.data.FridayRepository
import com.example.data.ParsedVoiceCommand
import com.example.data.PickedFileInfo
import com.example.data.StaticAnalysisReport
import com.example.data.VoiceAndAudioEngine
import com.example.data.WebResearchAndFiles
import com.example.model.AiProviderMode
import com.example.model.AvatarState
import com.example.model.ChatMessage
import com.example.model.CodingProject
import com.example.model.Conversation
import com.example.model.MemoryCategory
import com.example.model.MemoryItem
import com.example.model.PendingDeviceAction
import com.example.model.ProjectFile
import com.example.model.ProjectLanguage
import com.example.model.ProjectStatus
import com.example.model.ProviderHealth
import com.example.model.SkillConfig
import com.example.model.TtsEngineMode
import com.example.model.UserSettings
import com.example.model.VoiceMode
import com.example.model.VoiceProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val VM_TAG = "FridayViewModel"

class FridayViewModel(
    application: Application,
    private val repository: FridayRepository,
    val keyStore: SecureKeyStore
) : ViewModel() {

    private val aiBrain = AiBrainRepository(keyStore)
    val voiceEngine = VoiceAndAudioEngine(application, keyStore)
    val deviceControl = DeviceControlEngine(application)
    val webAndFiles = WebResearchAndFiles(application)

    private fun <T> Flow<T>.safeFlow(fallback: T): StateFlow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.e(VM_TAG, "Flow error: ${error.message}", error)
            emitErrorToast(firestoreError?.localizedMessage ?: error.localizedMessage ?: "Cloud sync error.")
            emit(fallback)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), fallback)

    val settings: StateFlow<UserSettings> =
        repository.observeSettings()
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UserSettings())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserSettings())
            .let { raw ->
                val out = MutableStateFlow(UserSettings())
                viewModelScope.launch {
                    raw.collect { value -> if (value != null) out.value = value }
                }
                out.asStateFlow()
            }

    val memories: StateFlow<List<MemoryItem>> = repository.observeMemories().safeFlow(emptyList())
    val voices: StateFlow<List<VoiceProfile>> = repository.observeVoices().safeFlow(emptyList())
    val skills: StateFlow<List<SkillConfig>> = repository.observeSkills().safeFlow(emptyList())
    val conversations: StateFlow<List<Conversation>> = repository.observeConversations().safeFlow(emptyList())
    val projects: StateFlow<List<CodingProject>> = repository.observeProjects().safeFlow(emptyList())

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()
    private var messagesJob: Job? = null

    private val _activeProjectId = MutableStateFlow<String?>(null)
    val activeProjectId: StateFlow<String?> = _activeProjectId.asStateFlow()

    private val _projectFiles = MutableStateFlow<List<ProjectFile>>(emptyList())
    val projectFiles: StateFlow<List<ProjectFile>> = _projectFiles.asStateFlow()
    private var projectFilesJob: Job? = null

    // UI / Voice / Avatar State
    private val _avatarState = MutableStateFlow(AvatarState.IDLE)
    val avatarState: StateFlow<AvatarState> = _avatarState.asStateFlow()

    private val _voiceMode = MutableStateFlow(VoiceMode.NONE)
    val voiceMode: StateFlow<VoiceMode> = _voiceMode.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _statusSubtitle = MutableStateFlow("Ready • Gemini Firebase AI")
    val statusSubtitle: StateFlow<String> = _statusSubtitle.asStateFlow()

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val _activeBrainLabel = MutableStateFlow("AUTO")
    val activeBrainLabel: StateFlow<String> = _activeBrainLabel.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _pendingDeviceAction = MutableStateFlow<PendingDeviceAction?>(null)
    val pendingDeviceAction: StateFlow<PendingDeviceAction?> = _pendingDeviceAction.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    // Provider Health
    private val _grokHealth = MutableStateFlow(ProviderHealth())
    val grokHealth: StateFlow<ProviderHealth> = _grokHealth.asStateFlow()

    private val _geminiHealth = MutableStateFlow(ProviderHealth())
    val geminiHealth: StateFlow<ProviderHealth> = _geminiHealth.asStateFlow()

    private val _fishHealth = MutableStateFlow(ProviderHealth())
    val fishHealth: StateFlow<ProviderHealth> = _fishHealth.asStateFlow()

    // Coding Agent Workspace State
    private val _codingBusy = MutableStateFlow(false)
    val codingBusy: StateFlow<Boolean> = _codingBusy.asStateFlow()

    private val _analysisReport = MutableStateFlow<StaticAnalysisReport?>(null)
    val analysisReport: StateFlow<StaticAnalysisReport?> = _analysisReport.asStateFlow()

    // Web Research & File Assistant State
    private val _researchBusy = MutableStateFlow(false)
    val researchBusy: StateFlow<Boolean> = _researchBusy.asStateFlow()
    private val _lastWebPage = MutableStateFlow<FetchedWebPage?>(null)
    val lastWebPage: StateFlow<FetchedWebPage?> = _lastWebPage.asStateFlow()
    private val _webSummary = MutableStateFlow("")
    val webSummary: StateFlow<String> = _webSummary.asStateFlow()

    private val _pickedFile = MutableStateFlow<PickedFileInfo?>(null)
    val pickedFile: StateFlow<PickedFileInfo?> = _pickedFile.asStateFlow()
    private val _fileSummary = MutableStateFlow("")
    val fileSummary: StateFlow<String> = _fileSummary.asStateFlow()

    private var activeAiJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureDefaultSettings()
        }
        viewModelScope.launch {
            conversations.collect { list ->
                if (_activeConversationId.value == null && list.isNotEmpty()) {
                    selectConversation(list.first().id)
                }
            }
        }
        viewModelScope.launch {
            projects.collect { list ->
                if (_activeProjectId.value == null && list.isNotEmpty()) {
                    selectProject(list.first().id)
                }
            }
        }
        viewModelScope.launch {
            settings.collect { s ->
                val mode = if (s.dualBrainEnabled) "DUAL BRAIN" else {
                    when (AiProviderMode.fromRaw(s.activeProvider)) {
                        AiProviderMode.AUTO -> if (keyStore.hasKey(ApiKeyProvider.GROK)) "GROK → GEMINI" else "GEMINI"
                        AiProviderMode.GROK -> "GROK"
                        AiProviderMode.GEMINI -> if (s.highThinkingEnabled) "GEMINI CARBON" else "GEMINI"
                        AiProviderMode.DUAL -> "DUAL BRAIN"
                    }
                }
                _activeBrainLabel.value = mode
            }
        }
    }

    private fun emitErrorToast(message: String) {
        _bannerMessage.value = message
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    // --- Conversations ---
    fun selectConversation(conversationId: String) {
        if (_activeConversationId.value == conversationId) return
        _activeConversationId.value = conversationId
        messagesJob?.cancel()
        messagesJob = viewModelScope.launch {
            repository.observeMessages(conversationId)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    emitErrorToast(fe?.localizedMessage ?: "Failed to load conversation messages.")
                }
                .collect { _messages.value = it }
        }
    }

    fun startNewConversation() {
        stopAllVoiceAndAi()
        _activeConversationId.value = null
        messagesJob?.cancel()
        _messages.value = emptyList()
        _streamingReply.value = ""
        _statusSubtitle.value = "New session ready"
        _avatarState.value = AvatarState.IDLE
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            repository.deleteConversation(conversationId)
            if (_activeConversationId.value == conversationId) {
                startNewConversation()
            }
        }
    }

    // --- Core Prompt Submission (Text or Voice) ---
    fun submitPrompt(rawText: String, speakReply: Boolean = true) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        _partialTranscript.value = ""

        val currentSpeed = settings.value.voiceSpeed.toFloat().coerceIn(0.6f, 2.0f)
        when (val cmd = deviceControl.parseCommand(text, currentSpeed)) {
            is ParsedVoiceCommand.StopSpeaking -> {
                stopAllVoiceAndAi()
                return
            }
            is ParsedVoiceCommand.VoiceSpeedChange -> {
                val targetSpeed = cmd.newSpeed ?: 1.0f
                viewModelScope.launch {
                    repository.updateSettings(mapOf("voiceSpeed" to targetSpeed.toDouble()))
                    _bannerMessage.value = cmd.description
                    if (speakReply) {
                        speakAssistantText(cmd.description, overrideSpeed = targetSpeed)
                    }
                }
                return
            }
            is ParsedVoiceCommand.DeviceAction -> {
                _pendingDeviceAction.value = cmd.pending
                _statusSubtitle.value = "Awaiting confirmation: ${cmd.pending.title}"
                return
            }
            is ParsedVoiceCommand.ResearchUrl -> {
                researchUrl(cmd.url)
                return
            }
            is ParsedVoiceCommand.CodingRequest -> {
                _bannerMessage.value = "Tip: Open Coding Agent to inspect generated files & live preview."
                generateCodingProject(cmd.prompt, ProjectLanguage.Kotlin)
                return
            }
            ParsedVoiceCommand.None -> Unit
        }

        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            val s = settings.value
            val convId = _activeConversationId.value ?: run {
                val created = repository.createConversation(text.take(44), s.activeProvider)
                val newId = created.getOrNull() ?: run {
                    _avatarState.value = AvatarState.ERROR
                    _statusSubtitle.value = "Cloud error"
                    emitErrorToast(created.exceptionOrNull()?.localizedMessage ?: "Failed to create conversation.")
                    return@launch
                }
                _activeConversationId.value = newId
                selectConversation(newId)
                newId
            }

            val historySnapshot = _messages.value
            repository.appendMessage(convId, role = "user", text = text)

            _avatarState.value = AvatarState.THINKING
            _streamingReply.value = ""
            _statusSubtitle.value = if (s.dualBrainEnabled) "Querying Grok + Gemini..." else "Thinking..."

            val res = aiBrain.generateReply(
                prompt = text,
                history = historySnapshot,
                settings = s,
                memories = memories.value,
                onStreamingChunk = { partial, label ->
                    _streamingReply.value = partial
                    _activeBrainLabel.value = label
                    _statusSubtitle.value = "Streaming • $label"
                }
            )

            res.onSuccess { reply ->
                _streamingReply.value = ""
                _activeBrainLabel.value = reply.providerUsed
                repository.appendMessage(
                    conversationId = convId,
                    role = "assistant",
                    text = reply.text,
                    providerUsed = reply.providerUsed,
                    grokReply = reply.grokReply,
                    geminiReply = reply.geminiReply
                )
                if (reply.switchedFromGrok) {
                    _bannerMessage.value = "Grok unavailable — automatically switched to Gemini backup."
                }
                if (speakReply) {
                    speakAssistantText(reply.text)
                } else {
                    _avatarState.value = AvatarState.IDLE
                    _statusSubtitle.value = "Ready • ${reply.providerUsed}"
                }
            }.onFailure { err ->
                _streamingReply.value = ""
                _avatarState.value = AvatarState.ERROR
                _statusSubtitle.value = "Connection error"
                emitErrorToast(err.localizedMessage ?: "AI request failed.")
            }
        }
    }

    // --- Voice Controls (Normal Mic & Real-time Live Mic) ---
    fun onNormalMicClicked(hasMicPermission: Boolean, requestMicPermission: () -> Unit) {
        if (!hasMicPermission) {
            requestMicPermission()
            return
        }
        if (_voiceMode.value == VoiceMode.NORMAL_MIC && _avatarState.value == AvatarState.LISTENING) {
            voiceEngine.stopListening()
            _voiceMode.value = VoiceMode.NONE
            _avatarState.value = AvatarState.IDLE
            _statusSubtitle.value = "Ready"
            return
        }
        voiceEngine.stopSpeaking()
        _voiceMode.value = VoiceMode.NORMAL_MIC
        startSpeechCapture(continuous = false)
    }

    fun onRealtimeMicClicked(hasMicPermission: Boolean, requestMicPermission: () -> Unit) {
        if (!hasMicPermission) {
            requestMicPermission()
            return
        }
        if (_voiceMode.value == VoiceMode.REALTIME_LIVE) {
            stopAllVoiceAndAi()
            _statusSubtitle.value = "Live voice ended"
            return
        }
        voiceEngine.stopSpeaking()
        _voiceMode.value = VoiceMode.REALTIME_LIVE
        startSpeechCapture(continuous = true)
    }

    private fun startSpeechCapture(continuous: Boolean) {
        _avatarState.value = AvatarState.LISTENING
        _partialTranscript.value = ""
        _statusSubtitle.value = if (continuous) "Live listening..." else "Listening..."

        voiceEngine.startListening(
            languageCode = settings.value.languageCode,
            onPartialResult = { partial -> _partialTranscript.value = partial },
            onFinalResult = { finalText ->
                _partialTranscript.value = finalText
                if (!continuous) {
                    _voiceMode.value = VoiceMode.NONE
                }
                submitPrompt(finalText, speakReply = true)
            },
            onRmsLevel = { lvl -> _audioLevel.value = lvl },
            onError = { msg ->
                _audioLevel.value = 0f
                if (continuous && _voiceMode.value == VoiceMode.REALTIME_LIVE) {
                    // Brief pause then auto-resume live listening if user didn't cancel
                    _statusSubtitle.value = msg
                    viewModelScope.launch {
                        delay(900)
                        if (_voiceMode.value == VoiceMode.REALTIME_LIVE && _avatarState.value != AvatarState.SPEAKING && _avatarState.value != AvatarState.THINKING) {
                            startSpeechCapture(continuous = true)
                        }
                    }
                } else {
                    _voiceMode.value = VoiceMode.NONE
                    _avatarState.value = AvatarState.IDLE
                    _statusSubtitle.value = msg
                }
            }
        )
    }

    private fun speakAssistantText(text: String, overrideSpeed: Float? = null) {
        val s = settings.value
        val speed = (overrideSpeed ?: s.voiceSpeed.toFloat()).coerceIn(0.6f, 2.0f)
        val defaultVoice = voices.value.firstOrNull { it.defaultVoice || it.id == s.defaultVoiceProfileId }
        val engineMode = TtsEngineMode.fromRaw(s.ttsEngine)

        viewModelScope.launch {
            voiceEngine.speakText(
                text = text,
                speed = speed,
                languageCode = s.languageCode,
                ttsEngineMode = engineMode,
                fishVoiceId = defaultVoice?.fishVoiceId,
                onSpeakingStarted = { engineLabel ->
                    _avatarState.value = AvatarState.SPEAKING
                    _statusSubtitle.value = "Speaking • $engineLabel"
                },
                onSpeakingFinished = {
                    val shouldResume = _voiceMode.value == VoiceMode.REALTIME_LIVE && s.autoListenAfterSpeech
                    if (shouldResume) {
                        startSpeechCapture(continuous = true)
                    } else {
                        _avatarState.value = AvatarState.IDLE
                        _statusSubtitle.value = "Ready • ${_activeBrainLabel.value}"
                    }
                },
                onError = { err ->
                    emitErrorToast(err)
                }
            )
        }
    }

    fun stopAllVoiceAndAi() {
        activeAiJob?.cancel()
        activeAiJob = null
        voiceEngine.stopListening()
        voiceEngine.stopSpeaking()
        _voiceMode.value = VoiceMode.NONE
        _avatarState.value = AvatarState.IDLE
        _audioLevel.value = 0f
        _streamingReply.value = ""
        _statusSubtitle.value = "Stopped"
    }

    // --- Device Control Confirm / Cancel ---
    fun confirmPendingDeviceAction() {
        val action = _pendingDeviceAction.value ?: return
        _pendingDeviceAction.value = null
        action.execute()
            .onSuccess { msg ->
                _bannerMessage.value = msg
                _statusSubtitle.value = msg
                _avatarState.value = AvatarState.IDLE
            }
            .onFailure { err ->
                emitErrorToast(err.localizedMessage ?: "Action failed.")
                _statusSubtitle.value = "Action unavailable"
                _avatarState.value = AvatarState.ERROR
            }
    }

    fun dismissPendingDeviceAction() {
        _pendingDeviceAction.value = null
        _statusSubtitle.value = "Action cancelled"
    }

    fun requestDeviceAction(action: PendingDeviceAction) {
        _pendingDeviceAction.value = action
    }

    // --- Settings & API Keys ---
    fun updateSettings(updates: Map<String, Any>) {
        viewModelScope.launch {
            repository.updateSettings(updates)
                .onFailure { emitErrorToast(it.localizedMessage ?: "Failed to save settings.") }
        }
    }

    fun saveApiKey(provider: ApiKeyProvider, rawKey: String) {
        val ok = keyStore.saveKey(provider, rawKey)
        _bannerMessage.value = if (ok) "${provider.label} API key encrypted and saved locally." else "Failed to encrypt API key."
    }

    fun deleteApiKey(provider: ApiKeyProvider) {
        keyStore.deleteKey(provider)
        _bannerMessage.value = "${provider.label} API key deleted."
        when (provider) {
            ApiKeyProvider.GROK -> _grokHealth.value = ProviderHealth()
            ApiKeyProvider.FISH_AUDIO -> _fishHealth.value = ProviderHealth()
            else -> Unit
        }
    }

    fun testGrokConnection() {
        _grokHealth.value = ProviderHealth(status = "Testing...", checking = true)
        viewModelScope.launch {
            _grokHealth.value = aiBrain.testGrokConnection(settings.value.grokModel)
        }
    }

    fun testGeminiConnection() {
        _geminiHealth.value = ProviderHealth(status = "Testing...", checking = true)
        viewModelScope.launch {
            _geminiHealth.value = aiBrain.testGeminiConnection()
        }
    }

    fun testFishConnection() {
        _fishHealth.value = ProviderHealth(status = "Testing...", checking = true)
        viewModelScope.launch {
            _fishHealth.value = voiceEngine.testFishConnection()
        }
    }

    // --- Memories ---
    fun addMemory(title: String, content: String, category: MemoryCategory) {
        viewModelScope.launch {
            repository.addMemory(title, content, category)
                .onSuccess { _bannerMessage.value = "Memory saved." }
                .onFailure { emitErrorToast(it.localizedMessage ?: "Failed to save memory.") }
        }
    }

    fun updateMemory(id: String, title: String, content: String, category: MemoryCategory, enabled: Boolean) {
        viewModelScope.launch {
            repository.updateMemory(id, title, content, category, enabled)
                .onFailure { emitErrorToast(it.localizedMessage ?: "Failed to update memory.") }
        }
    }

    fun deleteMemory(id: String) {
        viewModelScope.launch {
            repository.deleteMemory(id)
                .onFailure { emitErrorToast(it.localizedMessage ?: "Failed to delete memory.") }
        }
    }

    // --- Fish Audio Voices ---
    fun addVoiceProfile(name: String, fishVoiceId: String, notes: String, makeDefault: Boolean) {
        viewModelScope.launch {
            repository.addVoiceProfile(name, fishVoiceId, notes, makeDefault)
                .onSuccess { _bannerMessage.value = "Voice profile saved." }
                .onFailure { emitErrorToast(it.localizedMessage ?: "Failed to save voice profile.") }
        }
    }

    fun updateVoiceProfile(id: String, name: String, fishVoiceId: String, notes: String) {
        viewModelScope.launch {
            repository.updateVoiceProfile(id, name, fishVoiceId, notes)
                .onFailure { emitErrorToast(it.localizedMessage ?: "Failed to update voice.") }
        }
    }

    fun setDefaultVoice(id: String) {
        viewModelScope.launch {
            repository.setDefaultVoice(id)
                .onSuccess { _bannerMessage.value = "Default voice updated." }
        }
    }

    fun deleteVoiceProfile(id: String) {
        viewModelScope.launch {
            repository.deleteVoiceProfile(id)
        }
    }

    fun testVoiceProfile(profile: VoiceProfile) {
        viewModelScope.launch {
            val sample = if (settings.value.languageCode == "hi") {
                "नमस्ते, मैं फ्राइडे हूँ। आपकी चुनी हुई आवाज़ तैयार है।"
            } else {
                "Hello, I am Friday. Your custom voice profile is active and sounding clear."
            }
            val speed = settings.value.voiceSpeed.toFloat().coerceIn(0.6f, 2.0f)
            voiceEngine.testFishVoice(profile.fishVoiceId, speed, sample)
                .onSuccess { _bannerMessage.value = it }
                .onFailure { emitErrorToast("Voice test failed: ${it.localizedMessage}") }
        }
    }

    // --- Skills ---
    fun toggleSkill(skillId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleSkill(skillId, enabled)
        }
    }

    fun addCustomSkill(name: String, description: String, permissionNote: String) {
        viewModelScope.launch {
            repository.addCustomSkill(name, description, permissionNote)
                .onSuccess { _bannerMessage.value = "Custom skill added." }
                .onFailure { emitErrorToast(it.localizedMessage ?: "Failed to add skill.") }
        }
    }

    fun deleteSkill(skillId: String) {
        viewModelScope.launch {
            repository.deleteSkill(skillId)
        }
    }

    // --- Autonomous Coding Agent Workspace ---
    fun selectProject(projectId: String) {
        _activeProjectId.value = projectId
        projectFilesJob?.cancel()
        projectFilesJob = viewModelScope.launch {
            repository.observeProjectFiles(projectId)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    emitErrorToast(fe?.localizedMessage ?: "Failed to load project files.")
                }
                .collect { files ->
                    _projectFiles.value = files
                    _analysisReport.value = if (files.isEmpty()) null else aiBrain.analyzeProjectFiles(files.map { it.path to it.content })
                }
        }
    }

    fun generateCodingProject(prompt: String, language: ProjectLanguage) {
        if (prompt.isBlank()) return
        _codingBusy.value = true
        viewModelScope.launch {
            val res = aiBrain.generateProjectBundle(
                requestPrompt = prompt,
                targetLanguage = language,
                highThinking = settings.value.highThinkingEnabled
            )
            res.onSuccess { bundle ->
                val report = aiBrain.analyzeProjectFiles(bundle.files)
                val projRes = repository.createProject(
                    name = bundle.projectName,
                    language = bundle.language,
                    description = prompt,
                    plan = bundle.plan,
                    status = if (report.passed) ProjectStatus.GENERATED else ProjectStatus.NEEDS_FIX,
                    buildLog = report.log
                )
                projRes.onSuccess { pid ->
                    bundle.files.forEach { (path, content) ->
                        repository.saveProjectFile(
                            projectId = pid,
                            fileId = null,
                            path = path,
                            content = content,
                            language = bundle.language.name
                        )
                    }
                    selectProject(pid)
                    _analysisReport.value = report
                    _bannerMessage.value = "Generated ${bundle.files.size} files for ${bundle.projectName}."
                }.onFailure { emitErrorToast(it.localizedMessage ?: "Failed to save project.") }
            }.onFailure {
                emitErrorToast(it.localizedMessage ?: "Coding agent generation failed.")
            }
            _codingBusy.value = false
        }
    }

    fun saveProjectFileEdit(projectId: String, file: ProjectFile, newContent: String) {
        viewModelScope.launch {
            repository.saveProjectFile(projectId, file.id, file.path, newContent, file.language)
                .onSuccess { _bannerMessage.value = "Saved ${file.path}" }
                .onFailure { emitErrorToast(it.localizedMessage ?: "Save failed.") }
        }
    }

    fun runStaticAnalysis() {
        val files = _projectFiles.value
        val report = aiBrain.analyzeProjectFiles(files.map { it.path to it.content })
        _analysisReport.value = report
        val pid = _activeProjectId.value
        val project = projects.value.firstOrNull { it.id == pid }
        if (pid != null && project != null) {
            viewModelScope.launch {
                repository.updateProject(
                    projectId = pid,
                    status = if (report.passed) ProjectStatus.REVIEWED else ProjectStatus.NEEDS_FIX,
                    plan = project.plan,
                    buildLog = report.log
                )
            }
        }
        _bannerMessage.value = if (report.passed) "Static check passed (${files.size} files)." else "${report.errors.size} issue(s) found."
    }

    fun fixFileWithAi(projectId: String, file: ProjectFile, issueText: String) {
        _codingBusy.value = true
        viewModelScope.launch {
            aiBrain.fixCodeFile(file.path, file.content, issueText)
                .onSuccess { fixedCode ->
                    repository.saveProjectFile(projectId, file.id, file.path, fixedCode, file.language)
                    _bannerMessage.value = "Updated ${file.path} with AI fix."
                }
                .onFailure { emitErrorToast(it.localizedMessage ?: "AI fix failed.") }
            _codingBusy.value = false
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
            if (_activeProjectId.value == projectId) {
                _activeProjectId.value = null
                _projectFiles.value = emptyList()
                _analysisReport.value = null
            }
        }
    }

    fun exportProjectZip(uri: Uri) {
        val files = _projectFiles.value.map { it.path to it.content }
        if (files.isEmpty()) {
            emitErrorToast("No files to export.")
            return
        }
        viewModelScope.launch {
            webAndFiles.writeZipToUri(uri, files)
                .onSuccess { _bannerMessage.value = "Exported ${files.size} file(s) as ZIP archive." }
                .onFailure { emitErrorToast(it.localizedMessage ?: "ZIP export failed.") }
        }
    }

    // --- Web Research & File Assistant ---
    fun researchUrl(url: String) {
        if (url.isBlank()) return
        _researchBusy.value = true
        _webSummary.value = ""
        viewModelScope.launch {
            webAndFiles.fetchWebPage(url)
                .onSuccess { page ->
                    _lastWebPage.value = page
                    aiBrain.summarizeText(page.title, page.excerpt, settings.value.languageCode)
                        .onSuccess { _webSummary.value = it }
                        .onFailure { _webSummary.value = "Fetched page successfully, but summary failed: ${it.localizedMessage}" }
                }
                .onFailure { err ->
                    _lastWebPage.value = null
                    emitErrorToast("Web fetch failed: ${err.localizedMessage}")
                }
            _researchBusy.value = false
        }
    }

    fun openDocumentUri(uri: Uri) {
        viewModelScope.launch {
            webAndFiles.readDocumentFromUri(uri)
                .onSuccess { info ->
                    _pickedFile.value = info
                    _fileSummary.value = ""
                    _bannerMessage.value = "Loaded ${info.name}"
                }
                .onFailure { emitErrorToast(it.localizedMessage ?: "Could not read document.") }
        }
    }

    fun summarizePickedFile() {
        val file = _pickedFile.value ?: return
        _researchBusy.value = true
        viewModelScope.launch {
            aiBrain.summarizeText(file.name, file.textContent, settings.value.languageCode)
                .onSuccess { _fileSummary.value = it }
                .onFailure { emitErrorToast(it.localizedMessage ?: "Summarization failed.") }
            _researchBusy.value = false
        }
    }

    fun exportTextFile(uri: Uri, content: String) {
        viewModelScope.launch {
            webAndFiles.writeTextToUri(uri, content)
                .onSuccess { _bannerMessage.value = "File exported successfully." }
                .onFailure { emitErrorToast(it.localizedMessage ?: "Export failed.") }
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceEngine.release()
    }
}
