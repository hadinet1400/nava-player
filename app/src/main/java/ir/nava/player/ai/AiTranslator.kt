package ir.nava.player.ai

import android.content.Context
import ir.nava.player.data.LibraryStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Thin client for the AI service the user connects in settings.
 *
 * Nava ships without any key of its own: the user pastes their Gemini key
 * (or an OpenAI-compatible endpoint) and only that key is used, from the
 * phone, for the two jobs the player needs: translating subtitles and
 * translating lyrics before dubbing them. Nothing is sent anywhere else.
 */
object AiTranslator {

    class AiException(message: String) : Exception(message)

    /** True when a key is configured, so the UI can enable its buttons. */
    fun isConfigured(context: Context): Boolean =
        LibraryStore(context).aiApiKey.isNotBlank()

    /**
     * Translates subtitle text into [target] while keeping the SRT timing
     * lines untouched, so the result is still a valid subtitle file.
     */
    suspend fun translateSrt(context: Context, srt: String, target: String): String {
        val prompt = """
            You translate subtitles. Translate every subtitle line into $target.
            Keep the numbering and the "00:00:00,000 --> 00:00:00,000" timing lines
            exactly as they are. Translate only the text lines. Keep line breaks,
            do not merge or split cues, do not add notes or explanations.
            Reply with the subtitle file only.
        """.trimIndent()
        return ask(context, prompt, srt)
    }

    /** Translates plain text (lyrics) and returns only the translation. */
    suspend fun translateText(context: Context, text: String, target: String): String {
        val prompt = """
            Translate the following lyrics into $target. Keep the original line
            breaks so the result still lines up with the song. Reply with the
            translation only, without notes.
        """.trimIndent()
        return ask(context, prompt, text)
    }

    /* ---------------- transport ---------------- */

    private suspend fun ask(context: Context, system: String, user: String): String =
        withContext(Dispatchers.IO) {
            val store = LibraryStore(context)
            val key = store.aiApiKey.trim()
            if (key.isBlank()) throw AiException("کلید هوش مصنوعی تنظیم نشده است.")

            when (store.aiProvider) {
                LibraryStore.AI_OPENAI -> askOpenAi(store, key, system, user)
                else -> askGemini(store, key, system, user)
            }
        }

    private fun askGemini(
        store: LibraryStore,
        key: String,
        system: String,
        user: String
    ): String {
        val model = store.aiModel
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
        val body = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", system))
                )
            )
            put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", user))
                    )
                )
            )
            put(
                "generationConfig",
                JSONObject().put("temperature", 0.2).put("maxOutputTokens", 8192)
            )
        }

        val response = post(
            url = url,
            key = key,
            keyHeader = "x-goog-api-key",
            body = body
        )
        val candidates = response.optJSONArray("candidates")
            ?: throw AiException("پاسخ هوش مصنوعی خالی بود.")
        val parts = candidates.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?: throw AiException("پاسخ هوش مصنوعی خوانده نشد.")
        val text = buildString {
            for (i in 0 until parts.length()) {
                append(parts.optJSONObject(i)?.optString("text").orEmpty())
            }
        }
        return text.trim().ifBlank { throw AiException("هوش مصنوعی متنی برنگرداند.") }
    }

    private fun askOpenAi(
        store: LibraryStore,
        key: String,
        system: String,
        user: String
    ): String {
        val base = store.aiBaseUrl.ifBlank { "https://api.openai.com/v1" }.trimEnd('/')
        val body = JSONObject().apply {
            put("model", store.aiModel)
            put("temperature", 0.2)
            put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", system))
                    .put(JSONObject().put("role", "user").put("content", user))
            )
        }
        val response = post(
            url = "$base/chat/completions",
            key = key,
            keyHeader = "Authorization",
            bearer = true,
            body = body
        )
        val choices = response.optJSONArray("choices")
            ?: throw AiException("پاسخ سرویس هوش مصنوعی خوانده نشد.")
        return choices.optJSONObject(0)
            ?.optJSONObject("message")
            ?.optString("content")
            .orEmpty()
            .trim()
            .ifBlank { throw AiException("هوش مصنوعی متنی برنگرداند.") }
    }

    private fun post(
        url: String,
        key: String,
        keyHeader: String,
        body: JSONObject,
        bearer: Boolean = false
    ): JSONObject {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 90_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            if (bearer) {
                setRequestProperty(keyHeader, "Bearer $key")
            } else {
                setRequestProperty(keyHeader, key)
            }
        }
        try {
            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use {
                it.write(body.toString())
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use(BufferedReader::readText).orEmpty()
            if (code !in 200..299) {
                val message = runCatching {
                    JSONObject(text).optJSONObject("error")?.optString("message")
                }.getOrNull().orEmpty()
                throw AiException(
                    when {
                        code == 401 || code == 403 -> "کلید هوش مصنوعی پذیرفته نشد."
                        code == 429 -> "سهمیهٔ هوش مصنوعی تمام شده یا خیلی سریع درخواست دادید."
                        message.isNotBlank() -> message
                        else -> "خطای هوش مصنوعی ($code)"
                    }
                )
            }
            return runCatching { JSONObject(text) }
                .getOrElse { throw AiException("پاسخ هوش مصنوعی خوانده نشد.") }
        } catch (e: AiException) {
            throw e
        } catch (e: Exception) {
            throw AiException("اتصال به هوش مصنوعی برقرار نشد.")
        } finally {
            connection.disconnect()
        }
    }
}
