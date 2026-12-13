/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.lyrics

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.convx.music.constants.AiProviderKey
import com.convx.music.constants.OpenRouterApiKey
import com.convx.music.constants.OpenRouterBaseUrlKey
import com.convx.music.ai.AiDefaults
import com.convx.music.utils.dataStore
import com.convx.music.utils.get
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
            val model = if (url.contains("groq")) "whisper-large-v3-turbo" else "whisper-1"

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
        for (i in 0 until segs.length()) {
            val s = segs.getJSONObject(i)
            val text = s.optString("text").trim()
            if (text.isEmpty() || s.optDouble("no_speech_prob", 0.0) > 0.6) continue
            val start = s.optDouble("start", 0.0)
            val end = s.optDouble("end", start)
            val inLine = ArrayList<W>()
            while (wi < words.size && words[wi].start < end - 0.001) {
                if (words[wi].start >= start - 0.05) inLine += words[wi]
                wi++
            }
            out.append('[').append(stamp(start)).append(']')
            if (inLine.isNotEmpty()) {
                inLine.forEachIndexed { k, w ->
                    if (k > 0) out.append(' ')
                    out.append('<').append(stamp(w.start)).append('>').append(w.text)
                }
            } else out.append(text)
            out.append('\n')
        }
        return out.toString().trim().ifEmpty { null }
    }
}
