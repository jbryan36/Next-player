package com.nextplayer.tv.data

import com.nextplayer.tv.core.AddonEndpoint
import com.nextplayer.tv.panel.StreamSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class AddonStreamClient(
    private val connectTimeoutMs: Int = 4_000,
    private val readTimeoutMs: Int = 7_000
) {

    suspend fun fetchStreams(
        addon: AddonEndpoint,
        mediaId: String,
        imdbId: String?,
        isSeries: Boolean,
        season: Int?,
        episode: Int?
    ): List<StreamSource> = withContext(Dispatchers.IO) {
        val base = addon.baseUrl.trimEnd('/')
        if (base.isBlank()) return@withContext emptyList()

        val canonicalId = imdbId?.takeIf { it.startsWith("tt") } ?: mediaId
        val streamId = if (isSeries && season != null && episode != null) {
            "$canonicalId:$season:$episode"
        } else {
            canonicalId
        }
        val type = if (isSeries) "series" else "movie"
        val url = "$base/stream/$type/$streamId.json"

        val root = fetchJsonOrNull(url) ?: return@withContext emptyList()
        val streams = root.optJSONArray("streams") ?: return@withContext emptyList()

        buildList {
            for (i in 0 until streams.length()) {
                val obj = streams.optJSONObject(i) ?: continue
                val streamUrl = obj.optString("url").takeIf { it.isNotBlank() && it != "null" }
                    ?: continue
                val title = obj.optString("title").takeIf { it.isNotBlank() && it != "null" }
                val name = obj.optString("name").takeIf { it.isNotBlank() && it != "null" }
                val label = when {
                    name != null && title != null -> "${addon.name} · $name"
                    name != null -> "${addon.name} · $name"
                    title != null -> "${addon.name} · ${title.lineSequence().first()}"
                    else -> addon.name
                }
                val subtitles = parseSubtitleUrl(obj)
                add(
                    StreamSource(
                        label = label,
                        url = streamUrl,
                        actionLabel = "Reproducir",
                        sizeLabel = extractSizeHint(title),
                        audioLabel = extractAudioHint(title),
                        subtitleUrl = subtitles
                    )
                )
            }
        }
    }

    private fun parseSubtitleUrl(obj: JSONObject): String? {
        val subs = obj.optJSONArray("subtitles") ?: return null
        for (i in 0 until subs.length()) {
            val sub = subs.optJSONObject(i) ?: continue
            val url = sub.optString("url")
            if (url.isNotBlank() && url != "null") return url
        }
        return null
    }

    private fun extractSizeHint(title: String?): String? {
        if (title.isNullOrBlank()) return null
        val match = Regex("""\b\d+(\.\d+)?\s?(GB|MB)\b""", RegexOption.IGNORE_CASE).find(title)
        return match?.value
    }

    private fun extractAudioHint(title: String?): String? {
        if (title.isNullOrBlank()) return null
        val match = Regex("""\b(LAT|LATINO|CAST|DUAL|SUB|MULTI|VOSE)\b""", RegexOption.IGNORE_CASE)
            .find(title)
        return match?.value?.uppercase()
    }

    private fun fetchJsonOrNull(url: String): JSONObject? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            JSONObject(body)
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
