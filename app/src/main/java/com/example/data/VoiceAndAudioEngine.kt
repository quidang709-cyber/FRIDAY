package com.example.data

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.core.ApiKeyProvider
import com.example.core.SecureKeyStore
import com.example.model.ProviderHealth
import com.example.model.TtsEngineMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val VOICE_TAG = "VoiceAndAudioEngine"
private const val FISH_TTS_URL = "https://api.fish.audio/v1/tts"

class VoiceAndAudioEngine(
    private val context: Context,
    private val keyStore: SecureKeyStore
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var mediaPlayer: MediaPlayer? = null

    init {
        initLocalTts()
    }

    private fun initLocalTts() {
        try {
            textToSpeech = TextToSpeech(context.applicationContext) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                if (!ttsReady) {
                    Log.w(VOICE_TAG, "Android TextToSpeech initialization failed with status=$status")
                }
            }
        } catch (e: Exception) {
            Log.e(VOICE_TAG, "Failed to initialize Android TTS", e)
        }
    }

    fun isSpeechRecognitionAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(
        languageCode: String,
        onPartialResult: (String) -> Unit,
        onFinalResult: (String) -> Unit,
        onRmsLevel: (Float) -> Unit,
        onError: (String) -> Unit
    ) {
        mainHandler.post {
            stopSpeaking()
            destroyRecognizer()

            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                onError("Speech recognition service is unavailable on this device.")
                return@post
            }

            try {
                val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
                speechRecognizer = recognizer
                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                        onRmsLevel(normalized)
                    }
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() { onRmsLevel(0f) }
                    override fun onError(error: Int) {
                        onRmsLevel(0f)
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                            SpeechRecognizer.ERROR_CLIENT -> "Speech client cancelled."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network error during speech recognition."
                            SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap mic to try again."
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer busy. Please wait."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                            else -> "Speech error ($error)."
                        }
                        onError(msg)
                    }
                    override fun onResults(results: Bundle?) {
                        onRmsLevel(0f)
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull().orEmpty().trim()
                        if (text.isNotEmpty()) {
                            onFinalResult(text)
                        } else {
                            onError("No speech recognized.")
                        }
                    }
                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val partial = matches?.firstOrNull().orEmpty()
                        if (partial.isNotBlank()) onPartialResult(partial)
                    }
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })

                val localeTag = if (languageCode == "hi") "hi-IN" else "en-US"
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }
                recognizer.startListening(intent)
            } catch (e: Exception) {
                Log.e(VOICE_TAG, "Failed to start listening", e)
                onError(e.localizedMessage ?: "Failed to start microphone.")
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            try {
                speechRecognizer?.stopListening()
            } catch (_: Exception) {}
        }
    }

    private fun destroyRecognizer() {
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {}
        speechRecognizer = null
    }

    suspend fun speakText(
        text: String,
        speed: Float,
        languageCode: String,
        ttsEngineMode: TtsEngineMode,
        fishVoiceId: String?,
        onSpeakingStarted: (String) -> Unit,
        onSpeakingFinished: () -> Unit,
        onError: (String) -> Unit
    ) {
        val cleanText = text
            .replace(Regex("[*_`#]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(3500)
        if (cleanText.isBlank()) {
            onSpeakingFinished()
            return
        }

        val clampedSpeed = speed.coerceIn(0.6f, 2.0f)
        val hasFishKey = keyStore.hasKey(ApiKeyProvider.FISH_AUDIO)
        val shouldTryFish = hasFishKey &&
            !fishVoiceId.isNullOrBlank() &&
            (ttsEngineMode == TtsEngineMode.FISH_AUDIO || ttsEngineMode == TtsEngineMode.AUTO)

        if (shouldTryFish) {
            val fishRes = synthesizeAndPlayFishAudio(
                text = cleanText,
                voiceId = fishVoiceId!!,
                speed = clampedSpeed,
                onStarted = { onSpeakingStarted("Fish Audio") },
                onFinished = onSpeakingFinished
            )
            if (fishRes.isSuccess) return

            val fishErr = fishRes.exceptionOrNull()?.localizedMessage ?: "Fish Audio failed."
            Log.w(VOICE_TAG, "Fish Audio playback failed: $fishErr")
            if (ttsEngineMode == TtsEngineMode.FISH_AUDIO) {
                onError("Fish Audio error: $fishErr")
                onSpeakingFinished()
                return
            }
        }

        speakWithAndroidTts(
            text = cleanText,
            speed = clampedSpeed,
            languageCode = languageCode,
            onStarted = { onSpeakingStarted("Device Voice (${"%.1f".format(clampedSpeed)}x)") },
            onFinished = onSpeakingFinished,
            onError = onError
        )
    }

    suspend fun testFishVoice(voiceId: String, speed: Float, sampleText: String): Result<String> {
        return synthesizeAndPlayFishAudio(
            text = sampleText,
            voiceId = voiceId,
            speed = speed.coerceIn(0.6f, 2.0f),
            onStarted = {},
            onFinished = {}
        ).map { "Fish Audio voice played successfully." }
    }

    suspend fun testFishConnection(): ProviderHealth = withContext(Dispatchers.IO) {
        val apiKey = keyStore.getKey(ApiKeyProvider.FISH_AUDIO)
            ?: return@withContext ProviderHealth(status = "No key saved", available = false, error = "Enter your Fish Audio API key first.")
        val start = System.currentTimeMillis()
        try {
            val body = JSONObject()
                .put("text", "OK")
                .put("format", "mp3")
            val request = Request.Builder()
                .url(FISH_TTS_URL)
                .header("Authorization", "Bearer $apiKey")
                .header("Content-Type", "application/json")
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()
            httpClient.newCall(request).execute().use { res ->
                val latency = System.currentTimeMillis() - start
                if (res.isSuccessful) {
                    ProviderHealth(status = "Connected", available = true, latencyMs = latency)
                } else {
                    ProviderHealth(
                        status = "HTTP ${res.code}",
                        available = false,
                        latencyMs = latency,
                        error = res.body?.string().orEmpty().take(160)
                    )
                }
            }
        } catch (e: Exception) {
            ProviderHealth(status = "Error", available = false, error = e.localizedMessage ?: "Fish Audio unreachable")
        }
    }

    private suspend fun synthesizeAndPlayFishAudio(
        text: String,
        voiceId: String,
        speed: Float,
        onStarted: () -> Unit,
        onFinished: () -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val apiKey = keyStore.getKey(ApiKeyProvider.FISH_AUDIO)
                ?: return@withContext Result.failure(IllegalStateException("Fish Audio API key missing."))
            val json = JSONObject()
                .put("text", text)
                .put("reference_id", voiceId.trim())
                .put("format", "mp3")
                .put("mp3_bitrate", 128)
            val req = Request.Builder()
                .url(FISH_TTS_URL)
                .header("Authorization", "Bearer $apiKey")
                .header("Content-Type", "application/json")
                .post(json.toString().toRequestBody("application/json".toMediaType()))
                .build()

            httpClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    val err = res.body?.string().orEmpty().take(180)
                    return@withContext Result.failure(IllegalStateException("HTTP ${res.code}: $err"))
                }
                val audioBytes = res.body?.bytes()
                    ?: return@withContext Result.failure(IllegalStateException("Empty audio response."))
                val tempFile = File(context.cacheDir, "friday_tts_${UUID.randomUUID()}.mp3")
                FileOutputStream(tempFile).use { it.write(audioBytes) }

                withContext(Dispatchers.Main) {
                    stopSpeaking()
                    val mp = MediaPlayer().apply {
                        setAudioAttributes(
                            AudioAttributes.Builder()
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .setUsage(
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                        AudioAttributes.USAGE_ASSISTANT
                                    } else {
                                        AudioAttributes.USAGE_MEDIA
                                    }
                                )
                                .build()
                        )
                        setDataSource(tempFile.absolutePath)
                        setOnPreparedListener { player ->
                            try {
                                player.playbackParams = PlaybackParams().setSpeed(speed)
                            } catch (e: Exception) {
                                Log.w(VOICE_TAG, "Playback speed param failed", e)
                            }
                            onStarted()
                            player.start()
                        }
                        setOnCompletionListener {
                            tempFile.delete()
                            releasePlayer()
                            onFinished()
                        }
                        setOnErrorListener { _, _, _ ->
                            tempFile.delete()
                            releasePlayer()
                            onFinished()
                            true
                        }
                        prepareAsync()
                    }
                    mediaPlayer = mp
                }
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun speakWithAndroidTts(
        text: String,
        speed: Float,
        languageCode: String,
        onStarted: () -> Unit,
        onFinished: () -> Unit,
        onError: (String) -> Unit
    ) {
        mainHandler.post {
            val tts = textToSpeech
            if (tts == null || !ttsReady) {
                onError("Device text-to-speech engine is not ready yet.")
                onFinished()
                return@post
            }
            try {
                val targetLocale = if (languageCode == "hi") Locale("hi", "IN") else Locale.US
                val result = tts.setLanguage(targetLocale)
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts.language = Locale.US
                }
                tts.setSpeechRate(speed)
                val utteranceId = UUID.randomUUID().toString()
                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) { mainHandler.post { onStarted() } }
                    override fun onDone(id: String?) { mainHandler.post { onFinished() } }
                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) { mainHandler.post { onFinished() } }
                })
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            } catch (e: Exception) {
                Log.e(VOICE_TAG, "Android TTS error", e)
                onError(e.localizedMessage ?: "TTS playback failed.")
                onFinished()
            }
        }
    }

    fun stopSpeaking() {
        mainHandler.post {
            try {
                textToSpeech?.stop()
            } catch (_: Exception) {}
            releasePlayer()
        }
    }

    private fun releasePlayer() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {}
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {}
        mediaPlayer = null
    }

    fun release() {
        stopSpeaking()
        destroyRecognizer()
        try {
            textToSpeech?.shutdown()
        } catch (_: Exception) {}
        textToSpeech = null
    }
}
