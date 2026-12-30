package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class FetchedWebPage(
    val url: String,
    val title: String,
    val excerpt: String,
    val statusCode: Int
)

data class PickedFileInfo(
    val name: String,
    val mimeType: String,
    val textContent: String,
    val sizeBytes: Int
)

class WebResearchAndFiles(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun fetchWebPage(rawUrl: String): Result<FetchedWebPage> = withContext(Dispatchers.IO) {
        try {
            val url = rawUrl.trim().let {
                when {
                    it.startsWith("https://") -> it
                    it.startsWith("http://") -> it.replaceFirst("http://", "https://")
                    else -> "https://$it"
                }
            }
            val parsed = Uri.parse(url)
            if (parsed.scheme != "https" || parsed.host.isNullOrBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Please enter a valid HTTPS URL."))
            }
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "FridayAI-Android/3.0")
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("HTTP ${response.code} returned from ${parsed.host}.")
                    )
                }
                val title = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                    .find(body)?.groupValues?.get(1)
                    ?.replace(Regex("\\s+"), " ")
                    ?.trim()
                    .orEmpty()
                    .ifEmpty { parsed.host.orEmpty() }

                val cleaned = body
                    .replace(Regex("<script[^>]*>.*?</script>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
                    .replace(Regex("<style[^>]*>.*?</style>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
                    .replace(Regex("<[^>]+>"), " ")
                    .replace("&nbsp;", " ")
                    .replace("&amp;", "&")
                    .replace("&lt;", "<")
                    .replace("&gt;", ">")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                    .take(12_000)

                Result.success(FetchedWebPage(url = url, title = title, excerpt = cleaned, statusCode = response.code))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun readDocumentFromUri(uri: Uri): Result<PickedFileInfo> = withContext(Dispatchers.IO) {
        try {
            var fileName = "document"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) {
                    fileName = cursor.getString(idx) ?: "document"
                }
            }
            val mimeType = context.contentResolver.getType(uri) ?: "text/plain"
            val builder = StringBuilder()
            var totalBytes = 0
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                    var line = reader.readLine()
                    while (line != null && totalBytes < 120_000) {
                        builder.append(line).append('\n')
                        totalBytes += line.length + 1
                        line = reader.readLine()
                    }
                }
            } ?: return@withContext Result.failure(IllegalStateException("Unable to open selected document."))

            Result.success(
                PickedFileInfo(
                    name = fileName,
                    mimeType = mimeType,
                    textContent = builder.toString(),
                    sizeBytes = totalBytes
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun writeTextToUri(uri: Uri, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: return@withContext Result.failure(IllegalStateException("Unable to write to destination."))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun writeZipToUri(uri: Uri, files: List<Pair<String, String>>): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val baos = ByteArrayOutputStream()
            ZipOutputStream(baos).use { zos ->
                files.forEach { (path, content) ->
                    val safePath = path.trimStart('/').ifEmpty { "file.txt" }
                    zos.putNextEntry(ZipEntry(safePath))
                    zos.write(content.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            }
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(baos.toByteArray())
                out.flush()
            } ?: return@withContext Result.failure(IllegalStateException("Unable to write ZIP archive."))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
