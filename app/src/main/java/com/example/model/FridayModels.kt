package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AvatarState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    ERROR
}

enum class VoiceMode {
    NONE,
    NORMAL_MIC,
    REALTIME_LIVE
}

enum class AiProviderMode(val label: String, val shortLabel: String) {
    AUTO("Auto (Grok → Gemini)", "AUTO"),
    GROK("Grok (xAI Primary)", "GROK"),
    GEMINI("Gemini (Firebase AI)", "GEMINI"),
    DUAL("Dual Brain (Compare)", "DUAL");

    companion object {
        fun fromRaw(raw: String?): AiProviderMode =
            entries.firstOrNull { it.name == raw } ?: AUTO
    }
}

enum class TtsEngineMode(val label: String) {
    AUTO("Auto (Fish Audio → Gemini → Device)"),
    FISH_AUDIO("Fish Audio API"),
    ANDROID_TTS("Device Voice (Fast Local)");

    companion object {
        fun fromRaw(raw: String?): TtsEngineMode =
            entries.firstOrNull { it.name == raw } ?: AUTO
    }
}

enum class MemoryCategory(val label: String) {
    PREFERENCE("Preference"),
    INSTRUCTION("Instruction"),
    CONTEXT("Context"),
    VOICE("Voice"),
    AI("AI");

    companion object {
        fun fromRaw(raw: String?): MemoryCategory =
            entries.firstOrNull { it.name == raw } ?: PREFERENCE
    }
}

enum class ProjectLanguage(val ext: String) {
    Kotlin("kt"),
    Java("java"),
    Python("py"),
    JavaScript("js"),
    TypeScript("ts"),
    HTML("html"),
    CSS("css"),
    Multi("txt");

    companion object {
        fun fromRaw(raw: String?): ProjectLanguage =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: Kotlin
    }
}

enum class ProjectStatus {
    PLANNING,
    GENERATED,
    REVIEWED,
    NEEDS_FIX;

    companion object {
        fun fromRaw(raw: String?): ProjectStatus =
            entries.firstOrNull { it.name == raw } ?: PLANNING
    }
}

enum class AppScreen(val title: String) {
    HOME("FRIDAY AI"),
    MEMORY("Memory"),
    SKILLS("Skills"),
    CHARACTER("Character"),
    SETTINGS("Settings"),
    CODING("Coding Agent"),
    TOOLS("Device & Tools")
}

@Keep
@IgnoreExtraProperties
data class UserSettings(
    val userId: String = "",
    val activeProvider: String = AiProviderMode.AUTO.name,
    val dualBrainEnabled: Boolean = false,
    val highThinkingEnabled: Boolean = true,
    val voiceSpeed: Double = 1.0,
    val defaultVoiceProfileId: String = "",
    val ttsEngine: String = TtsEngineMode.AUTO.name,
    val languageCode: String = "en",
    val memoryEnabled: Boolean = true,
    val holographicEffects: Boolean = true,
    val animationsEnabled: Boolean = true,
    val autoListenAfterSpeech: Boolean = true,
    val personalityTraits: List<String> = listOf("Intelligent", "Calm", "Professional", "Helpful"),
    val customInstructions: String = "",
    val grokModel: String = "grok-3-latest",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = MemoryCategory.PREFERENCE.name,
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VoiceProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val fishVoiceId: String = "",
    val notes: String = "",
    val defaultVoice: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SkillConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val slug: String = "",
    val description: String = "",
    val category: String = "Core",
    val permissionNote: String = "None",
    val enabled: Boolean = true,
    val customSkill: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val activeBrain: String = "AUTO",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val providerUsed: String = "",
    val grokReply: String = "",
    val geminiReply: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CodingProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val language: String = ProjectLanguage.Kotlin.name,
    val description: String = "",
    val status: String = ProjectStatus.PLANNING.name,
    val plan: String = "",
    val lastBuildLog: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProjectFile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val path: String = "",
    val content: String = "",
    val language: String = "Kotlin",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ProviderHealth(
    val status: String = "Not tested",
    val available: Boolean = false,
    val checking: Boolean = false,
    val latencyMs: Long = 0L,
    val error: String = ""
)

data class PendingDeviceAction(
    val id: String,
    val title: String,
    val description: String,
    val execute: () -> Result<String>
)
