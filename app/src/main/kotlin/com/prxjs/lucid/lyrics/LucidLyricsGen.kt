/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.prxjs.lucid.lyrics

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.prxjs.lucid.constants.AiProviderKey
import com.prxjs.lucid.constants.OpenRouterApiKey
import com.prxjs.lucid.constants.OpenRouterBaseUrlKey
import com.prxjs.lucid.ai.AiDefaults
import com.prxjs.lucid.utils.dataStore
import com.prxjs.lucid.utils.get
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import okio.source
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Makes timed lyrics for a song that has none, by sending the song's audio to a Whisper speech-to-text
 * endpoint (Groq's free one by default) with the key already saved under Settings > AI.
 *
 * The result is word-timed lyrics in the same "[mm:ss.xx]<mm:ss.xx>word" form the Kinetic, Cascade and
 * Apple Music styles already read. Speech recognition on sung audio is imperfect, so the text should be
 * checked and can be corrected with the lyrics Edit option.
 */
/** Language hint for generated lyrics: "auto", an ISO code such as "hi", or a code plus "-latin" for Roman letters. */
val GenLangKey = stringPreferencesKey("lucidGenLang")

/** "best" uses whisper-large-v3, "fast" the quicker turbo model. */
val GenModelKey = stringPreferencesKey("lucidGenModel")

val GenLangChoices = listOf(
    "auto", "en", "hi", "hi-latin", "pa", "pa-latin", "ur", "ur-latin", "bn", "ta", "te", "mr", "gu",
    "es", "pt", "fr", "de", "it", "ko", "ja", "zh", "ar", "ru", "tr", "id",
)

fun genLangLabel(code: String): String = when (code) {
    "auto" -> "Auto-detect"
    "en" -> "English"
    "hi" -> "Hindi (Devanagari)"
    "hi-latin" -> "Hindi (Latin letters)"
    "pa" -> "Punjabi (Gurmukhi)"
    "pa-latin" -> "Punjabi (Latin letters)"
    "ur" -> "Urdu (Arabic script)"
    "ur-latin" -> "Urdu (Latin letters)"
    "bn" -> "Bengali"
    "ta" -> "Tamil"
    "te" -> "Telugu"
    "mr" -> "Marathi"
    "gu" -> "Gujarati"
    "es" -> "Spanish"
    "pt" -> "Portuguese"
    "fr" -> "French"
    "de" -> "German"
    "it" -> "Italian"
    "ko" -> "Korean"
    "ja" -> "Japanese"
    "zh" -> "Chinese"
    "ar" -> "Arabic"
    "ru" -> "Russian"
    "tr" -> "Turkish"
    "id" -> "Indonesian"
    else -> code
}

val GenModelChoices = listOf("best", "fast")
fun genModelLabel(code: String) = if (code == "fast") "Fast (turbo)" else "Best accuracy (large-v3)"

/** Whisper has no setting for the writing system, so a short sample in Roman letters nudges it to use them. */
private fun latinPrompt(code: String): String? = when (code) {
    "hi" -> "Yeh ek gaana hai. Hum Roman Hindi mein likhte hain, jaise: tum mere paas ho, dil se dil tak."
    "pa" -> "Eh ik Punjabi gaana hai. Asi Roman Punjabi vich likhde haan, jivein: tu mere kol hai, dil naal dil."
    "ur" -> "Yeh ek gaana hai. Hum Roman Urdu mein likhte hain, jaise: tum mere paas ho, dil se dil tak."
    else -> null
}

object LucidLyricsGen {
    /** Groq's file limit on the free tier. */
    private const val MAX_BYTES = 24L * 1024 * 1024

    private val client = OkHttpClient.Builder()
        .callTimeout(5, TimeUnit.MINUTES)
        .readTimeout(5, TimeUnit.MINUTES)
        .writeTimeout(5, TimeUnit.MINUTES)
        .build()

    /** Returns timed lyrics text, or null after calling [onLog] with the reason. */
    suspend fun generate(context: Context, songId: String, onLog: (String) -> Unit): String? =
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            val provider = app.dataStore.get(AiProviderKey, AiDefaults.PROVIDER)
            val key = app.dataStore.get(OpenRouterApiKey, "")
            val base = app.dataStore.get(OpenRouterBaseUrlKey, AiDefaults.BASE_URL)
            if (key.isBlank()) {
                onLog("Paste a free Groq API key in Settings > AI first.")
                return@withContext null
            }
            if (!base.contains("/chat/completions")) {
                onLog("$provider can't transcribe audio. Pick Groq in Settings > AI.")
                return@withContext null
            }
            val url = base.replace("/chat/completions", "/audio/transcriptions")
            val quality = app.dataStore.get(GenModelKey, "best")
            val langChoice = app.dataStore.get(GenLangKey, "auto")
            val model = when {
                !url.contains("groq") -> "whisper-1"
                quality == "fast" -> "whisper-large-v3-turbo"
                else -> "whisper-large-v3"
            }
            val langCode = langChoice.substringBefore("-latin")
            val prompt = if (langChoice.endsWith("-latin")) latinPrompt(langCode) else null

            val uri = try { Uri.parse(songId) } catch (e: Exception) { null }
            if (uri == null || uri.scheme != "content") {
                onLog("Only songs from this device can be transcribed.")
                return@withContext null
            }
            val resolver = app.contentResolver
            var name = "song"
            var size = -1L
            try {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        name = c.getString(0) ?: name
                        size = if (c.isNull(1)) -1L else c.getLong(1)
                    }
                }
            } catch (_: Exception) {
            }
            if (size > MAX_BYTES) {
                onLog("This file is ${size / 1_048_576} MB and the limit is 24 MB. Try a smaller copy of the song.")
                return@withContext null
            }
            val mime = (resolver.getType(uri) ?: "audio/mpeg").toMediaTypeOrNull()
            val fileBody = object : RequestBody() {
                override fun contentType() = mime
                override fun contentLength() = size
                override fun writeTo(sink: BufferedSink) {
                    resolver.openInputStream(uri)?.use { sink.writeAll(it.source()) }
                }
            }
            val body = MultipartBody.Builder().setType(MultipartBody.FORM)
                .addFormDataPart("file", name, fileBody)
                .addFormDataPart("model", model)
                .addFormDataPart("response_format", "verbose_json")
                .addFormDataPart("temperature", "0")
                .apply {
                    if (langChoice != "auto") addFormDataPart("language", langCode)
                    if (prompt != null) addFormDataPart("prompt", prompt)
                }
                .addFormDataPart("timestamp_granularities[]", "word")
                .addFormDataPart("timestamp_granularities[]", "segment")
                .build()
            val request = Request.Builder().url(url).header("Authorization", "Bearer $key").post(body).build()
            try {
                client.newCall(request).execute().use { response ->
                    val text = response.body.string()
                    if (!response.isSuccessful) {
                        val msg = runCatching { JSONObject(text).getJSONObject("error").getString("message") }.getOrNull()
                        onLog("Transcription failed (${response.code}): ${msg ?: response.message}")
                        return@withContext null
                    }
                    val lrc = toTimedLyrics(JSONObject(text))
                    if (lrc == null) onLog("No singing was recognised in this song.")
                    lrc
                }
            } catch (e: Exception) {
                onLog("Network error: ${e.message}")
                null
            }
        }

    private fun stamp(sec: Double): String {
        val cs = (sec * 100).toLong().coerceAtLeast(0)
        return "%02d:%02d.%02d".format(cs / 6000, (cs / 100) % 60, cs % 100)
    }

    /** Whisper's segments become lines and its words the per-word timing inside each line. */
    internal fun toTimedLyrics(json: JSONObject): String? {
        val segs = json.optJSONArray("segments") ?: return null
        val wordsArr = json.optJSONArray("words")
        class W(val text: String, val start: Double)
        val words = ArrayList<W>()
        if (wordsArr != null) for (i in 0 until wordsArr.length()) {
            val o = wordsArr.getJSONObject(i)
            val t = o.optString("word").trim()
            if (t.isNotEmpty()) words += W(t, o.optDouble("start", 0.0))
        }
        val out = StringBuilder()
        var wi = 0
        var lastLineStart = -1.0
        var lastText = ""
        var repeats = 0
        for (i in 0 until segs.length()) {
            val s = segs.getJSONObject(i)
            val text = s.optString("text").trim()
            val start = s.optDouble("start", 0.0)
            val end = s.optDouble("end", start)
            // Consume this segment's words first, so the word cursor stays in step even for dropped lines.
            val inLine = ArrayList<W>()
            while (wi < words.size && words[wi].start < end - 0.001) {
                if (words[wi].start >= start - 0.05) inLine += words[wi]
                wi++
            }
            if (text.isEmpty()) continue
            // Whisper marks lines it is unsure about; lines it loops or invents over music are the usual ones.
            if (s.optDouble("no_speech_prob", 0.0) > 0.6) continue
            if (s.optDouble("compression_ratio", 0.0) > 2.4) continue
            if (s.optDouble("avg_logprob", 0.0) < -1.3) continue
            // A line said again and again in a row is a loop, not a chorus: keep the first two.
            if (text.equals(lastText, ignoreCase = true)) repeats++ else { repeats = 0; lastText = text }
            if (repeats >= 2) continue

            // Times only ever move forward, so the highlighted line can never get stuck or jump back.
            var cursor = maxOf(start, lastLineStart + 0.05)
            val lineStart = if (inLine.isNotEmpty()) maxOf(inLine.first().start, cursor) else cursor
            lastLineStart = lineStart
            out.append('[').append(stamp(lineStart)).append(']')
            if (inLine.isNotEmpty()) {
                cursor = lineStart
                inLine.forEachIndexed { k, w ->
                    cursor = maxOf(cursor, w.start)
                    if (k > 0) out.append(' ')
                    out.append('<').append(stamp(cursor)).append('>').append(w.text)
                }
            } else out.append(text)
            out.append('\n')
        }
        return out.toString().trim().ifEmpty { null }
    }
}
