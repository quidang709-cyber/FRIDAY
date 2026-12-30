package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.AiProviderMode
import com.example.model.ChatMessage
import com.example.model.CodingProject
import com.example.model.Conversation
import com.example.model.MemoryCategory
import com.example.model.MemoryItem
import com.example.model.ProjectFile
import com.example.model.ProjectLanguage
import com.example.model.ProjectStatus
import com.example.model.SkillConfig
import com.example.model.TtsEngineMode
import com.example.model.UserSettings
import com.example.model.VoiceProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FridayRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Please sign in with Google to access FRIDAY AI cloud data.")
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> Flow<T>.guardFirestore(
        uid: String,
        operation: OperationType,
        path: String
    ): Flow<T> = this.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operation, path)
        }
        throw error
    }

    // --- User Settings ---
    fun observeSettings(): Flow<UserSettings?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snap ->
                    snap.toObject(UserSettings::class.java, ServerTimestampBehavior.ESTIMATE)
                }
                .guardFirestore(uid, OperationType.GET, path)
        )
    }

    suspend fun ensureDefaultSettings(): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            docPath = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "activeProvider" to AiProviderMode.AUTO.name,
                    "dualBrainEnabled" to false,
                    "highThinkingEnabled" to true,
                    "voiceSpeed" to 1.0,
                    "defaultVoiceProfileId" to "",
                    "ttsEngine" to TtsEngineMode.AUTO.name,
                    "languageCode" to "en",
                    "memoryEnabled" to true,
                    "holographicEffects" to true,
                    "animationsEnabled" to true,
                    "autoListenAfterSpeech" to true,
                    "personalityTraits" to listOf("Intelligent", "Calm", "Professional", "Helpful"),
                    "customInstructions" to "",
                    "grokModel" to "grok-3-latest",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            seedDefaultSkillsIfEmpty(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSettings(updates: Map<String, Any>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            docPath = ref.path
            if (!ref.get().await().exists()) {
                ensureDefaultSettings()
            }
            val payload = updates.toMutableMap().apply {
                this["updatedAt"] = FieldValue.serverTimestamp()
            }
            ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Memories ---
    fun observeMemories(): Flow<List<MemoryItem>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/memories"
        emitAll(
            userDoc(uid).collection("memories")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(MemoryItem::class.java, ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(uid, OperationType.LIST, path)
        )
    }

    suspend fun addMemory(title: String, content: String, category: MemoryCategory): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(160)
            val cleanContent = content.trim().take(4000)
            require(cleanTitle.isNotEmpty() && cleanContent.isNotEmpty()) { "Title and memory content are required." }
            val ref = userDoc(uid).collection("memories").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "content" to cleanContent,
                    "category" to category.name,
                    "enabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMemory(
        memoryId: String,
        title: String,
        content: String,
        category: MemoryCategory,
        enabled: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories/$memoryId"
        return try {
            val uid = requireUserId()
            require(memoryId.isNotBlank())
            val ref = userDoc(uid).collection("memories").document(memoryId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "title" to title.trim().take(160),
                    "content" to content.trim().take(4000),
                    "category" to category.name,
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories/$memoryId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("memories").document(memoryId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Fish Audio Custom Voice Profiles ---
    fun observeVoices(): Flow<List<VoiceProfile>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/voices"
        emitAll(
            userDoc(uid).collection("voices")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(VoiceProfile::class.java, ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(uid, OperationType.LIST, path)
        )
    }

    suspend fun addVoiceProfile(name: String, fishVoiceId: String, notes: String, makeDefault: Boolean): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/voices"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            val cleanId = fishVoiceId.trim().take(160)
            require(cleanName.isNotEmpty() && cleanId.isNotEmpty()) { "Voice name and Fish Audio Voice ID are required." }
            val col = userDoc(uid).collection("voices")
            if (makeDefault) {
                val existing = col.get().await()
                existing.documents.forEach { doc ->
                    doc.reference.update(
                        mapOf("defaultVoice" to false, "updatedAt" to FieldValue.serverTimestamp())
                    ).await()
                }
            }
            val ref = col.document()
            docPath = ref.path
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "fishVoiceId" to cleanId,
                "notes" to notes.trim().take(500),
                "defaultVoice" to makeDefault,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            if (makeDefault) {
                updateSettings(mapOf("defaultVoiceProfileId" to ref.id))
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateVoiceProfile(
        voiceId: String,
        name: String,
        fishVoiceId: String,
        notes: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/voices/$voiceId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("voices").document(voiceId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "name" to name.trim().take(80),
                    "fishVoiceId" to fishVoiceId.trim().take(160),
                    "notes" to notes.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setDefaultVoice(voiceId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/voices/$voiceId"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("voices")
            val docs = col.get().await().documents
            docs.forEach { doc ->
                doc.reference.update(
                    mapOf(
                        "defaultVoice" to (doc.id == voiceId),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            updateSettings(mapOf("defaultVoiceProfileId" to voiceId))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteVoiceProfile(voiceId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/voices/$voiceId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("voices").document(voiceId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Modular Skills ---
    private suspend fun seedDefaultSkillsIfEmpty(uid: String) {
        val col = userDoc(uid).collection("skills")
        val existing = col.limit(1).get().await()
        if (!existing.isEmpty) return

        val defaults = listOf(
            SkillConfig(name = "Voice Assistant", slug = "voice_assistant", description = "Real-time speech recognition, live conversation loop, and natural voice playback.", category = "Core", permissionNote = "Microphone", enabled = true),
            SkillConfig(name = "AI Chat", slug = "ai_chat", description = "Dual AI Brain reasoning with Grok (xAI) and Google Gemini via Firebase AI Logic.", category = "Core", permissionNote = "Internet", enabled = true),
            SkillConfig(name = "Android Device Control", slug = "device_control", description = "Open apps, system settings, websites, alarms, reminders, and draft messages via Intents.", category = "System", permissionNote = "Alarms / Intent confirmation", enabled = true),
            SkillConfig(name = "Coding Agent", slug = "coding_agent", description = "Autonomous software planner, multi-file code generator, reviewer, and preview workspace.", category = "Development", permissionNote = "None (sandboxed)", enabled = true),
            SkillConfig(name = "Web Research", slug = "web_research", description = "Fetch and summarize user-provided HTTPS web pages with honest citations.", category = "Knowledge", permissionNote = "Internet", enabled = true),
            SkillConfig(name = "File Assistant", slug = "file_assistant", description = "Read, summarize, edit, and export user-selected documents via Android File Picker.", category = "Productivity", permissionNote = "Storage Access Framework", enabled = true),
            SkillConfig(name = "Memory", slug = "memory", description = "User-approved personal context, preferences, and instructions injected into prompts.", category = "Personal", permissionNote = "None", enabled = true)
        )
        defaults.forEach { skill ->
            col.document(skill.slug).set(
                mapOf(
                    "userId" to uid,
                    "name" to skill.name,
                    "slug" to skill.slug,
                    "description" to skill.description,
                    "category" to skill.category,
                    "permissionNote" to skill.permissionNote,
                    "enabled" to skill.enabled,
                    "customSkill" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    fun observeSkills(): Flow<List<SkillConfig>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/skills"
        emitAll(
            userDoc(uid).collection("skills")
                .snapshots()
                .map { snap -> snap.toObjects(SkillConfig::class.java, ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(uid, OperationType.LIST, path)
        )
    }

    suspend fun toggleSkill(skillId: String, enabled: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/skills/$skillId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("skills").document(skillId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addCustomSkill(name: String, description: String, permissionNote: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/skills"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty())
            val slug = cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(48).ifEmpty { "custom_skill" }
            val ref = userDoc(uid).collection("skills").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "slug" to slug,
                    "description" to description.trim().take(600),
                    "category" to "Custom",
                    "permissionNote" to permissionNote.trim().take(300).ifEmpty { "None" },
                    "enabled" to true,
                    "customSkill" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSkill(skillId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/skills/$skillId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("skills").document(skillId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Conversations & Messages ---
    fun observeConversations(): Flow<List<Conversation>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/conversations"
        emitAll(
            userDoc(uid).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(Conversation::class.java, ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(uid, OperationType.LIST, path)
        )
    }

    fun observeMessages(conversationId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/conversations/$conversationId/messages"
        emitAll(
            userDoc(uid).collection("conversations").document(conversationId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(ChatMessage::class.java, ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(uid, OperationType.LIST, path)
        )
    }

    suspend fun createConversation(title: String, activeBrain: String): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("conversations").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().take(160).ifEmpty { "New Conversation" },
                    "activeBrain" to activeBrain.take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun appendMessage(
        conversationId: String,
        role: String,
        text: String,
        providerUsed: String = "",
        grokReply: String = "",
        geminiReply: String = ""
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations/$conversationId/messages"
        return try {
            val uid = requireUserId()
            val convRef = userDoc(uid).collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document()
            docPath = msgRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "role" to role,
                "text" to text.take(32000).ifEmpty { "(empty)" },
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (providerUsed.isNotBlank()) payload["providerUsed"] = providerUsed.take(80)
            if (grokReply.isNotBlank()) payload["grokReply"] = grokReply.take(32000)
            if (geminiReply.isNotBlank()) payload["geminiReply"] = geminiReply.take(32000)
            msgRef.set(payload).await()
            convRef.update(
                mapOf(
                    "activeBrain" to providerUsed.take(40).ifEmpty { "AUTO" },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(conversationId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val convRef = userDoc(uid).collection("conversations").document(conversationId)
            docPath = convRef.path
            val msgs = convRef.collection("messages").get().await()
            msgs.documents.forEach { it.reference.delete().await() }
            convRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Coding Projects & Files ---
    fun observeProjects(): Flow<List<CodingProject>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/projects"
        emitAll(
            userDoc(uid).collection("projects")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(CodingProject::class.java, ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(uid, OperationType.LIST, path)
        )
    }

    fun observeProjectFiles(projectId: String): Flow<List<ProjectFile>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/projects/$projectId/files"
        emitAll(
            userDoc(uid).collection("projects").document(projectId)
                .collection("files")
                .orderBy("path", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(ProjectFile::class.java, ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(uid, OperationType.LIST, path)
        )
    }

    suspend fun createProject(
        name: String,
        language: ProjectLanguage,
        description: String,
        plan: String,
        status: ProjectStatus,
        buildLog: String
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("projects").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "name" to name.trim().take(120).ifEmpty { "Untitled Project" },
                    "language" to language.name,
                    "description" to description.trim().take(2000),
                    "status" to status.name,
                    "plan" to plan.take(16000),
                    "lastBuildLog" to buildLog.take(16000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProject(
        projectId: String,
        status: ProjectStatus,
        plan: String,
        buildLog: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("projects").document(projectId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "status" to status.name,
                    "plan" to plan.take(16000),
                    "lastBuildLog" to buildLog.take(16000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveProjectFile(
        projectId: String,
        fileId: String?,
        path: String,
        content: String,
        language: String
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId/files"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("projects").document(projectId).collection("files")
            val ref = if (fileId.isNullOrBlank()) col.document() else col.document(fileId)
            docPath = ref.path
            if (fileId.isNullOrBlank()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "path" to path.trim().take(240).ifEmpty { "main.txt" },
                        "content" to content.take(200000),
                        "language" to language.take(40).ifEmpty { "Text" },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "path" to path.trim().take(240),
                        "content" to content.take(200000),
                        "language" to language.take(40),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProjectFile(projectId: String, fileId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId/files/$fileId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("projects").document(projectId)
                .collection("files").document(fileId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("projects").document(projectId)
            docPath = ref.path
            val files = ref.collection("files").get().await()
            files.documents.forEach { it.reference.delete().await() }
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
