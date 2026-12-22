package com.nextplayer.tv.data

import com.nextplayer.tv.core.AddonEndpoint
import com.nextplayer.tv.core.AddonRegistry
import com.nextplayer.tv.panel.EpisodeItem
import com.nextplayer.tv.panel.SeasonPanelRepository
import com.nextplayer.tv.panel.SeasonPanelRequest
import com.nextplayer.tv.panel.StreamSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class TmdbCinemetaPanelRepository(
    private val tmdbApiKey: String,
    private val cinemetaBaseUrl: String = "https://v3-cinemeta.strem.io",
    private val tmdbBaseUrl: String = "https://api.themoviedb.org/3",
    private val tmdbImageBaseUrl: String = "https://image.tmdb.org/t/p/w500",
    private val language: String = "es-MX",
    private val addonRegistry: AddonRegistry? = null,
    private val streamClient: AddonStreamClient = AddonStreamClient()
) : SeasonPanelRepository {

    private data class SeriesMeta(
        val tmdbId: Int?,
        val isSeries: Boolean,
        val seasonsFromCinemeta: Map<Int, List<EpisodeItem>>
    )

    private val cache = mutableMapOf<String, SeriesMeta>()

    override suspend fun loadSeasons(request: SeasonPanelRequest): List<Int> =
        withContext(Dispatchers.IO) {
            val meta = resolveSeriesMeta(request)
            if (!meta.isSeries) return@withContext emptyList()
            if (meta.tmdbId != null && tmdbApiKey.isNotBlank()) {
                val tmdbSeasons = fetchTmdbSeasonNumbers(meta.tmdbId)
                if (tmdbSeasons.isNotEmpty()) return@withContext tmdbSeasons
            }
            val cinemetaSeasons = meta.seasonsFromCinemeta.keys
                .filter { it > 0 }
                .sorted()
            if (cinemetaSeasons.isNotEmpty()) cinemetaSeasons else listOf(1)
        }

    override suspend fun loadEpisodes(
        request: SeasonPanelRequest,
        season: Int
    ): List<EpisodeItem> = withContext(Dispatchers.IO) {
        val meta = resolveSeriesMeta(request)
        if (!meta.isSeries) return@withContext emptyList()
        if (meta.tmdbId != null && tmdbApiKey.isNotBlank()) {
            val tmdbEpisodes = fetchTmdbEpisodes(meta.tmdbId, season)
            if (tmdbEpisodes.isNotEmpty()) return@withContext tmdbEpisodes
        }
        meta.seasonsFromCinemeta[season].orEmpty()
            .sortedBy { it.episode }
    }

    override suspend fun loadStreams(
        request: SeasonPanelRequest,
        episode: EpisodeItem
    ): List<StreamSource> = withContext(Dispatchers.IO) {
        val parsed = parseAddonRouting(request.mediaId)
        val addon = parsed.endpoint ?: addonRegistry?.getPrimaryAddon() ?: return@withContext emptyList()
        val cleanMediaId = parsed.cleanMediaId
        val meta = runCatching { resolveSeriesMeta(request.copy(mediaId = cleanMediaId)) }.getOrNull()

        val imdbId = request.imdbId?.takeIf { it.startsWith("tt") }
            ?: cleanMediaId.takeIf { it.startsWith("tt") }
        val isSeries = meta?.isSeries ?: (episode.season > 0)

        streamClient.fetchStreams(
            addon = addon,
            mediaId = cleanMediaId,
            imdbId = imdbId,
            isSeries = isSeries,
            season = if (isSeries) episode.season else null,
            episode = if (isSeries) episode.episode else null
        )
    }

    private data class AddonRouting(
        val cleanMediaId: String,
        val endpoint: AddonEndpoint?
    )

    private fun parseAddonRouting(rawMediaId: String): AddonRouting {
        val parts = rawMediaId.split("|")
        val cleanId = parts.firstOrNull().orEmpty()
        var addonId: String? = null
        var addonUrl: String? = null

        for (part in parts.drop(1)) {
            when {
                part.startsWith("addon=") -> addonId = part.removePrefix("addon=")
                part.startsWith("url=") -> addonUrl = part.removePrefix("url=")
            }
        }

        val fromRegistry = addonId?.let { id ->
            addonRegistry?.getAllAddons()?.firstOrNull { it.id == id }
        }
        val endpoint = when {
            !addonUrl.isNullOrBlank() -> AddonEndpoint(
                id = addonId ?: fromRegistry?.id ?: "custom",
                name = fromRegistry?.name ?: (addonId ?: "Addon"),
                baseUrl = addonUrl
            )
            else -> fromRegistry
        }
        return AddonRouting(cleanMediaId = cleanId, endpoint = endpoint)
    }

    private fun resolveSeriesMeta(request: SeasonPanelRequest): SeriesMeta {
        val cleanId = parseAddonRouting(request.mediaId).cleanMediaId
        val key = request.imdbId?.takeIf { it.isNotBlank() } ?: cleanId
        cache[key]?.let { return it }

        val cinemetaJson = fetchJsonOrNull("$cinemetaBaseUrl/meta/series/$key.json")
        val metaObj = cinemetaJson?.optJSONObject("meta")
        val cinemetaSeasons = parseCinemetaEpisodes(metaObj?.optJSONArray("videos"))
        val isSeries = cinemetaSeasons.isNotEmpty() ||
            metaObj?.optString("type") == "series" ||
            request.seasonNumber > 0

        val tmdbId = when {
            cleanId.startsWith("tmdb:") -> cleanId.removePrefix("tmdb:").toIntOrNull()
            tmdbApiKey.isNotBlank() && key.startsWith("tt") -> findTmdbIdByImdb(key)
            else -> null
        }

        return SeriesMeta(
            tmdbId = tmdbId,
            isSeries = isSeries,
            seasonsFromCinemeta = cinemetaSeasons
        ).also { cache[key] = it }
    }

    private fun findTmdbIdByImdb(imdbId: String): Int? {
        val url = "$tmdbBaseUrl/find/$imdbId?api_key=$tmdbApiKey&external_source=imdb_id"
        val root = fetchJsonOrNull(url) ?: return null
        val tvResults = root.optJSONArray("tv_results") ?: return null
        if (tvResults.length() == 0) return null
        return tvResults.optJSONObject(0)?.optInt("id")?.takeIf { it > 0 }
    }

    private fun fetchTmdbSeasonNumbers(tmdbId: Int): List<Int> {
        val url = "$tmdbBaseUrl/tv/$tmdbId?api_key=$tmdbApiKey&language=$language"
        val root = fetchJsonOrNull(url) ?: return emptyList()
        val seasons = root.optJSONArray("seasons") ?: return emptyList()
        return buildList {
            for (i in 0 until seasons.length()) {
                val obj = seasons.optJSONObject(i) ?: continue
                val num = obj.optInt("season_number", -1)
                val count = obj.optInt("episode_count", 0)
                if (num > 0 && count > 0) add(num)
            }
        }.sorted()
    }

    private fun fetchTmdbEpisodes(tmdbId: Int, season: Int): List<EpisodeItem> {
        val url = "$tmdbBaseUrl/tv/$tmdbId/season/$season?api_key=$tmdbApiKey&language=$language"
        val root = fetchJsonOrNull(url) ?: return emptyList()
        val episodes = root.optJSONArray("episodes") ?: return emptyList()
        return buildList {
            for (i in 0 until episodes.length()) {
                val obj = episodes.optJSONObject(i) ?: continue
                val epNum = obj.optInt("episode_number", -1)
                if (epNum <= 0) continue
                val stillPath = obj.optString("still_path").takeIf { it.isNotBlank() && it != "null" }
                val runtime = obj.optInt("runtime", 0).takeIf { it > 0 }
                add(
                    EpisodeItem(
                        season = season,
                        episode = epNum,
                        title = obj.optString("name").ifBlank { "Episodio $epNum" },
                        overview = obj.optString("overview").takeIf { it != "null" }.orEmpty(),
                        durationMinutes = runtime,
                        stillUrl = stillPath?.let { "$tmdbImageBaseUrl$it" }
                    )
                )
            }
        }.sortedBy { it.episode }
    }

    private fun parseCinemetaEpisodes(videos: JSONArray?): Map<Int, List<EpisodeItem>> {
        if (videos == null) return emptyMap()
        val grouped = mutableMapOf<Int, MutableList<EpisodeItem>>()
        for (i in 0 until videos.length()) {
            val obj = videos.optJSONObject(i) ?: continue
            val season = obj.optInt("season", -1)
            val episode = obj.optInt("episode", -1)
            if (season <= 0 || episode <= 0) continue
            val item = EpisodeItem(
                season = season,
                episode = episode,
                title = obj.optString("title").ifBlank {
                    obj.optString("name").ifBlank { "Episodio $episode" }
                },
                overview = obj.optString("overview").takeIf { it != "null" }.orEmpty(),
                stillUrl = obj.optString("thumbnail").takeIf { it.isNotBlank() && it != "null" }
            )
            grouped.getOrPut(season) { mutableListOf() }.add(item)
        }
        return grouped
    }

    private fun fetchJsonOrNull(url: String): JSONObject? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 4_000
                readTimeout = 6_000
                requestMethod = "GET"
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
