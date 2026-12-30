package com.example.data

import android.util.Log
import com.example.core.ApiKeyProvider
import com.example.core.SecureKeyStore
import com.example.model.AiProviderMode
import com.example.model.ChatMessage
import com.example.model.MemoryItem
import com.example.model.ProjectLanguage
import com.example.model.ProviderHealth
import com.example.model.UserSettings
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "AiBrainRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val HIGH_THINKING_TIMEOUT_MS = 90_000L
private const val XAI_CHAT_URL = "https://api.x.ai/v1/chat/completions"

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class BrainReply(
    val text: String,
    val providerUsed: String,
    val grokReply: String = "",
    val geminiReply: String = "",
    val switchedFromGrok: Boolean = false
)

data class GeneratedCodeBundle(
    val projectName: String,
    val language: ProjectLanguage,
    val plan: String,
    val files: List<Pair<String, String>>,
    val summary: String
)

data class StaticAnalysisReport(
    val passed: Boolean,
    val errors: List<String>,
    val warnings: List<String>,
    val log: String
)

class AiBrainRepository(private val keyStore: SecureKeyStore) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    // Lazy Firebase AI Logic models — zero API key needed (App Check attested)
    private fun createGeminiModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String? = null,
        maxTokens: Int? = null,
        jsonSchema: Schema? = null
    ): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                if (maxTokens != null) {
                    maxOutputTokens = maxTokens
                }
                if (jsonSchema != null) {
                    responseMimeType = "application/json"
                    responseSchema = jsonSchema
                }
            },
            systemInstruction = systemInstructionText?.let { text ->
                content { text(text) }
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runGeminiWithFallback(
        systemInstructionText: String?,
        highThinking: Boolean,
        block: suspend (GenerativeModel, String) -> T
    ): T {
        val primaryName = if (highThinking) "gemini-4-carbon" else "gemini-4-hydrogen"
        val primaryLevel = if (highThinking) ThinkingLevel.HIGH else ThinkingLevel.LOW
        val primaryTimeout = if (highThinking) HIGH_THINKING_TIMEOUT_MS else PRIMARY_TIMEOUT_MS
        // Do NOT set maxOutputTokens on gemini-4-carbon ThinkingLevel.HIGH per spec.
        val primary = createGeminiModel(primaryName, primaryLevel, systemInstructionText, maxTokens = null)
        val fallback = createGeminiModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemInstructionText, maxTokens = null)

        try {
            return withTimeout(primaryTimeout) { block(primary, primaryName) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Gemini $primaryName timed out; falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Gemini $primaryName hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, "gemini-3.5-flash-lite") }
    }

    private fun buildSystemPrompt(
        settings: UserSettings,
        memories: List<MemoryItem>
    ): String {
        val langName = if (settings.languageCode == "hi") "Hindi (Devanagari script, natural conversational style)" else "English"
        val traits = settings.personalityTraits.joinToString(", ").ifEmpty { "Intelligent, Calm, Professional, Helpful" }
        val sb = StringBuilder()
        sb.appendLine("You are FRIDAY AI, an advanced personal AI assistant on Android.")
        sb.appendLine("Personality traits: $traits.")
        sb.appendLine("Primary response language: $langName. If the user speaks Hindi or English, respond naturally in their language.")
        sb.appendLine("Keep spoken responses concise, clear, calm, and directly helpful. Never fabricate tool results, URLs, or execution status.")
        if (settings.customInstructions.isNotBlank()) {
            sb.appendLine("User instructions: ${settings.customInstructions.trim()}")
        }
        if (settings.memoryEnabled && memories.any { it.enabled }) {
            sb.appendLine("User-approved memories:")
            memories.filter { it.enabled }.take(20).forEach { mem ->
                sb.appendLine("- ${mem.title}: ${mem.content}")
            }
        }
        return sb.toString()
    }

    private fun buildGeminiHistory(history: List<ChatMessage>): List<Content> {
        val raw = history.takeLast(14).filter { it.role == "user" || it.role == "assistant" }
        val trimmed = raw.dropWhile { it.role != "user" }
        if (trimmed.isEmpty()) return emptyList()
        val alternating = mutableListOf<Pair<String, String>>()
        for (msg in trimmed) {
            val geminiRole = if (msg.role == "user") "user" else "model"
            val text = msg.text.trim()
            if (text.isEmpty()) continue
            if (alternating.isNotEmpty() && alternating.last().first == geminiRole) {
                val prev = alternating.removeAt(alternating.lastIndex)
                alternating.add(prev.first to "${prev.second}\n$text")
            } else {
                alternating.add(geminiRole to text)
            }
        }
        // New prompt is always a user turn, so history must end on a model turn
        if (alternating.isNotEmpty() && alternating.last().first == "user") {
            alternating.removeAt(alternating.lastIndex)
        }
        return alternating.map { (role, text) -> content(role) { text(text) } }
    }

    suspend fun generateReply(
        prompt: String,
        history: List<ChatMessage>,
        settings: UserSettings,
        memories: List<MemoryItem>,
        onStreamingChunk: (String, String) -> Unit
    ): Result<BrainReply> {
        val systemPrompt = buildSystemPrompt(settings, memories)
        val mode = if (settings.dualBrainEnabled) AiProviderMode.DUAL else AiProviderMode.fromRaw(settings.activeProvider)
        val hasGrokKey = keyStore.hasKey(ApiKeyProvider.GROK)

        return try {
            when (mode) {
                AiProviderMode.GEMINI -> {
                    val reply = callGeminiStream(prompt, history, systemPrompt, settings.highThinkingEnabled, onStreamingChunk)
                    Result.success(BrainReply(text = reply.first, providerUsed = reply.second, geminiReply = reply.first))
                }
                AiProviderMode.GROK -> {
                    if (!hasGrokKey) {
                        return Result.failure(
                            IllegalStateException("Grok API key not configured. Add it in Settings → API Keys, or switch to Auto / Gemini mode.")
                        )
                    }
                    val grokText = callGrokChat(prompt, history, systemPrompt, settings.grokModel)
                    onStreamingChunk(grokText, "Grok (${settings.grokModel})")
                    Result.success(BrainReply(text = grokText, providerUsed = "Grok", grokReply = grokText))
                }
                AiProviderMode.DUAL -> coroutineScope {
                    val geminiDeferred = async {
                        runCatching {
                            callGeminiStream(prompt, history, systemPrompt, settings.highThinkingEnabled) { text, label ->
                                onStreamingChunk(text, "DUAL • $label")
                            }
                        }
                    }
                    val grokDeferred = if (hasGrokKey) {
                        async { runCatching { callGrokChat(prompt, history, systemPrompt, settings.grokModel) } }
                    } else null

                    val geminiRes = geminiDeferred.await()
                    val grokRes = grokDeferred?.await()
                    val geminiText = geminiRes.getOrNull()?.first.orEmpty()
                    val grokText = grokRes?.getOrNull().orEmpty()

                    if (geminiText.isBlank() && grokText.isBlank()) {
                        val errMsg = geminiRes.exceptionOrNull()?.localizedMessage
                            ?: grokRes?.exceptionOrNull()?.localizedMessage
                            ?: "Both AI brains failed to respond."
                        return@coroutineScope Result.failure(IllegalStateException(errMsg))
                    }
                    if (grokText.isBlank()) {
                        val note = if (!hasGrokKey) "Grok key not set — showing Gemini response." else "Grok unavailable (${grokRes?.exceptionOrNull()?.localizedMessage ?: "error"}) — showing Gemini response."
                        return@coroutineScope Result.success(
                            BrainReply(
                                text = "$geminiText\n\n_($note)_",
                                providerUsed = "Gemini (Dual fallback)",
                                geminiReply = geminiText,
                                switchedFromGrok = hasGrokKey
                            )
                        )
                    }
                    if (geminiText.isBlank()) {
                        return@coroutineScope Result.success(
                            BrainReply(
                                text = grokText,
                                providerUsed = "Grok (Dual fallback)",
                                grokReply = grokText
                            )
                        )
                    }

                    // Synthesize combined answer using Gemini low-latency model
                    val synthesized = runCatching {
                        val synthPrompt = """
                            Combine the strongest points from these two AI responses to the user's question ("$prompt") into one concise, accurate answer. Do not mention "Response A/B".
                            
                            Grok answer:
                            $grokText
                            
                            Gemini answer:
                            $geminiText
                        """.trimIndent()
                        runGeminiWithFallback(systemPrompt, highThinking = false) { model, _ ->
                            model.generateContent(synthPrompt).text.orEmpty()
                        }
                    }.getOrDefault(geminiText)

                    Result.success(
                        BrainReply(
                            text = synthesized.ifBlank { geminiText },
                            providerUsed = "Dual (Grok + Gemini)",
                            grokReply = grokText,
                            geminiReply = geminiText
                        )
                    )
                }
                AiProviderMode.AUTO -> {
                    if (hasGrokKey) {
                        val grokAttempt = runCatching { callGrokChat(prompt, history, systemPrompt, settings.grokModel) }
                        if (grokAttempt.isSuccess) {
                            val text = grokAttempt.getOrThrow()
                            onStreamingChunk(text, "Grok (${settings.grokModel})")
                            return Result.success(BrainReply(text = text, providerUsed = "Grok", grokReply = text))
                        }
                        Log.w(TAG, "Grok primary failed; auto-switching to Gemini backup", grokAttempt.exceptionOrNull())
                        val geminiFallback = callGeminiStream(prompt, history, systemPrompt, settings.highThinkingEnabled, onStreamingChunk)
                        Result.success(
                            BrainReply(
                                text = geminiFallback.first,
                                providerUsed = "Gemini (Backup)",
                                geminiReply = geminiFallback.first,
                                switchedFromGrok = true
                            )
                        )
                    } else {
                        val reply = callGeminiStream(prompt, history, systemPrompt, settings.highThinkingEnabled, onStreamingChunk)
                        Result.success(BrainReply(text = reply.first, providerUsed = reply.second, geminiReply = reply.first))
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI request timed out", e)
            Result.failure(IllegalStateException("AI request timed out. Please try again."))
        } catch (e: Exception) {
            Log.e(TAG, "AI generation failed", e)
            Result.failure(e)
        }
    }

    private suspend fun callGeminiStream(
        prompt: String,
        history: List<ChatMessage>,
        systemPrompt: String,
        highThinking: Boolean,
        onStreamingChunk: (String, String) -> Unit
    ): Pair<String, String> {
        val geminiHistory = buildGeminiHistory(history)
        return runGeminiWithFallback(systemPrompt, highThinking) { model, modelName ->
            val chat = model.startChat(history = geminiHistory)
            val sb = StringBuilder()
            val label = if (modelName == "gemini-4-carbon") "Gemini 4 Carbon (High Thinking)" else "Gemini ($modelName)"
            chat.sendMessageStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onStreamingChunk(sb.toString(), label)
                }
            }
            val finalText = sb.toString().trim()
            if (finalText.isBlank()) throw IllegalStateException("Gemini returned an empty response.")
            finalText to label
        }
    }

    private suspend fun callGrokChat(
        prompt: String,
        history: List<ChatMessage>,
        systemPrompt: String,
        model: String
    ): String = withContext(Dispatchers.IO) {
        val apiKey = keyStore.getKey(ApiKeyProvider.GROK)
            ?: throw IllegalStateException("Grok API key is missing.")
        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemPrompt))
            history.takeLast(12).forEach { msg ->
                if (msg.role == "user" || msg.role == "assistant") {
                    put(JSONObject().put("role", msg.role).put("content", msg.text))
                }
            }
            put(JSONObject().put("role", "user").put("content", prompt))
        }
        val bodyJson = JSONObject()
            .put("model", model.ifBlank { "grok-3-latest" })
            .put("messages", messages)
            .put("temperature", 0.5)

        val request = Request.Builder()
            .url(XAI_CHAT_URL)
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val errDetail = runCatching {
                    JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty()
                }.getOrDefault("")
                throw IllegalStateException("Grok API HTTP ${response.code}: ${errDetail.ifBlank { raw.take(180) }}")
            }
            val contentText = JSONObject(raw)
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
                .trim()
            if (contentText.isBlank()) throw IllegalStateException("Grok returned an empty message.")
            contentText
        }
    }

    // --- Connection Health Checks (Honest Live Verification) ---
    suspend fun testGrokConnection(model: String = "grok-3-latest"): ProviderHealth = withContext(Dispatchers.IO) {
        val apiKey = keyStore.getKey(ApiKeyProvider.GROK)
            ?: return@withContext ProviderHealth(status = "No key saved", available = false, error = "Enter your xAI Grok API key first.")
        val start = System.currentTimeMillis()
        try {
            val payload = JSONObject()
                .put("model", model.ifBlank { "grok-3-latest" })
                .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", "Reply with OK")))
                .put("max_tokens", 8)
            val req = Request.Builder()
                .url(XAI_CHAT_URL)
                .header("Authorization", "Bearer $apiKey")
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            httpClient.newCall(req).execute().use { res ->
                val latency = System.currentTimeMillis() - start
                if (res.isSuccessful) {
                    ProviderHealth(status = "Connected", available = true, latencyMs = latency)
                } else {
                    val body = res.body?.string().orEmpty().take(180)
                    ProviderHealth(status = "HTTP ${res.code}", available = false, latencyMs = latency, error = body)
                }
            }
        } catch (e: Exception) {
            ProviderHealth(status = "Error", available = false, error = e.localizedMessage ?: "Connection failed")
        }
    }

    suspend fun testGeminiConnection(): ProviderHealth {
        val start = System.currentTimeMillis()
        return try {
            val reply = runGeminiWithFallback(null, highThinking = false) { model, _ ->
                model.generateContent("Reply with OK").text.orEmpty()
            }
            val latency = System.currentTimeMillis() - start
            if (reply.isNotBlank()) {
                ProviderHealth(status = "Connected (Firebase AI Logic)", available = true, latencyMs = latency)
            } else {
                ProviderHealth(status = "Empty reply", available = false, latencyMs = latency)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ProviderHealth(status = "Unavailable", available = false, error = e.localizedMessage ?: "Gemini check failed")
        }
    }

    // --- Autonomous AI Coding Agent (Structured Multi-File Generation) ---
    suspend fun generateProjectBundle(
        requestPrompt: String,
        targetLanguage: ProjectLanguage,
        highThinking: Boolean
    ): Result<GeneratedCodeBundle> {
        val schema = Schema.obj(
            properties = mapOf(
                "projectName" to Schema.string(description = "Short project title"),
                "language" to Schema.enumeration(
                    values = ProjectLanguage.entries.map { it.name },
                    description = "Primary language"
                ),
                "plan" to Schema.string(description = "Step-by-step architecture and development plan"),
                "summary" to Schema.string(description = "Concise overview of generated files and next build steps"),
                "files" to Schema.array(
                    description = "Generated project files",
                    items = Schema.obj(
                        properties = mapOf(
                            "path" to Schema.string(description = "Relative file path e.g. src/main.py or index.html"),
                            "content" to Schema.string(description = "Complete functional source code")
                        )
                    )
                )
            )
        )

        val codingPrompt = """
            You are FRIDAY AI's autonomous software development agent.
            Build a clean, complete, runnable multi-file project for:
            "$requestPrompt"
            Preferred primary language/stack: ${targetLanguage.name}.
            Generate realistic, complete, production-quality code files (2 to 5 files). Do not use placeholder TODO stubs.
            If generating a web project, include a complete self-contained index.html that previews cleanly in a WebView.
        """.trimIndent()

        return try {
            val primary = createGeminiModel(
                modelName = if (highThinking) "gemini-4-carbon" else "gemini-4-hydrogen",
                level = if (highThinking) ThinkingLevel.HIGH else ThinkingLevel.LOW,
                systemInstructionText = "Return valid structured JSON adhering strictly to the schema.",
                maxTokens = if (highThinking) null else 8192,
                jsonSchema = schema
            )
            val fallback = createGeminiModel(
                modelName = "gemini-3.5-flash-lite",
                level = ThinkingLevel.MINIMAL,
                systemInstructionText = "Return valid structured JSON adhering strictly to the schema.",
                maxTokens = 8192,
                jsonSchema = schema
            )

            val jsonText = try {
                withTimeout(if (highThinking) HIGH_THINKING_TIMEOUT_MS else 40_000L) {
                    val buf = StringBuilder()
                    primary.generateContentStream(codingPrompt).collect { chunk ->
                        buf.append(chunk.text.orEmpty())
                    }
                    buf.toString()
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                currentCoroutineContext().ensureActive()
                withTimeout(35_000L) {
                    val buf = StringBuilder()
                    fallback.generateContentStream(codingPrompt).collect { chunk ->
                        buf.append(chunk.text.orEmpty())
                    }
                    buf.toString()
                }
            }

            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("Coding agent returned an empty response."))
            }

            val root = JSONObject(jsonText)
            val filesArr = root.getJSONArray("files")
            val files = (0 until filesArr.length()).map { i ->
                val obj = filesArr.getJSONObject(i)
                obj.getString("path") to obj.getString("content")
            }
            Result.success(
                GeneratedCodeBundle(
                    projectName = root.optString("projectName", "Friday Project"),
                    language = ProjectLanguage.fromRaw(root.optString("language", targetLanguage.name)),
                    plan = root.optString("plan", ""),
                    files = files,
                    summary = root.optString("summary", "Generated ${files.size} source files.")
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Coding agent generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun fixCodeFile(
        filePath: String,
        currentCode: String,
        errorReport: String
    ): Result<String> {
        val prompt = """
            Fix the bugs or improvements requested below for file "$filePath".
            Return ONLY the complete corrected source code with no markdown fences and no explanation preamble.
            
            Error / Request:
            $errorReport
            
            Current Code:
            $currentCode
        """.trimIndent()
        return try {
            val fixed = runGeminiWithFallback(
                systemInstructionText = "You are a senior software engineer. Output only clean raw source code.",
                highThinking = false
            ) { model, _ ->
                model.generateContent(prompt).text.orEmpty()
            }
            val cleaned = fixed.trim()
                .removePrefix("```kotlin").removePrefix("```java").removePrefix("```python")
                .removePrefix("```javascript").removePrefix("```typescript").removePrefix("```html")
                .removePrefix("```css").removePrefix("```")
                .removeSuffix("```")
                .trim()
            if (cleaned.isBlank()) Result.failure(IllegalStateException("Empty code fix returned."))
            else Result.success(cleaned)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun summarizeText(title: String, rawText: String, languageCode: String): Result<String> {
        val lang = if (languageCode == "hi") "Hindi" else "English"
        val prompt = "Summarize the following content from \"$title\" in clear $lang bullet points. Highlight key facts and any uncertainties honestly:\n\n${rawText.take(10_000)}"
        return try {
            val summary = runGeminiWithFallback(null, highThinking = false) { model, _ ->
                model.generateContent(prompt).text.orEmpty()
            }
            if (summary.isBlank()) Result.failure(IllegalStateException("Summary was empty."))
            else Result.success(summary.trim())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Honest on-device static analysis check for Coding Workspace.
     * Clearly discloses that native Gradle/APK compilation requires external build tools.
     */
    fun analyzeProjectFiles(files: List<Pair<String, String>>): StaticAnalysisReport {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        val logLines = mutableListOf<String>()

        logLines.add("== FRIDAY Static Workspace Audit ==")
        logLines.add("Checked ${files.size} file(s).")

        if (files.isEmpty()) {
            errors.add("Project has no source files yet.")
        }

        files.forEach { (path, content) ->
            if (content.isBlank()) {
                errors.add("$path: File is empty.")
                return@forEach
            }
            val lower = path.lowercase()
            if (lower.endsWith(".kt") || lower.endsWith(".java") || lower.endsWith(".js") || lower.endsWith(".ts") || lower.endsWith(".css")) {
                val openBraces = content.count { it == '{' }
                val closeBraces = content.count { it == '}' }
                if (openBraces != closeBraces) {
                    errors.add("$path: Unbalanced braces ({=$openBraces, }=$closeBraces).")
                }
                val openParens = content.count { it == '(' }
                val closeParens = content.count { it == ')' }
                if (openParens != closeParens) {
                    errors.add("$path: Unbalanced parentheses ((=$openParens, )=$closeParens).")
                }
            }
            if (lower.endsWith(".html") && !content.contains("<html", ignoreCase = true)) {
                warnings.add("$path: Missing <html> root tag for standalone preview.")
            }
            if (lower.endsWith(".py") && content.contains("\t") && content.contains("    ")) {
                warnings.add("$path: Mixed tabs and spaces detected.")
            }
            if (content.contains("TODO", ignoreCase = true) || content.contains("FIXME", ignoreCase = true)) {
                warnings.add("$path: Contains unfinished TODO/FIXME marker.")
            }
            logLines.add("• $path (${content.lines().size} lines, ${content.length} chars)")
        }

        logLines.add("")
        logLines.add("NOTE: Static syntax validation ran locally on device.")
        logLines.add("Full compiler/Gradle APK builds require exporting the project to an Android SDK / desktop build environment.")

        return StaticAnalysisReport(
            passed = errors.isEmpty(),
            errors = errors,
            warnings = warnings,
            log = logLines.joinToString("\n")
        )
    }
}
