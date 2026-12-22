package com.nextplayer.tv.data

import com.nextplayer.tv.panel.EpisodeItem
import com.nextplayer.tv.panel.SeasonPanelRepository
import com.nextplayer.tv.panel.SeasonPanelRequest
import com.nextplayer.tv.panel.StreamSource

data class CatalogTile(
    val id: String,
    val imdbId: String?,
    val title: String,
    val type: String, // "movie" | "series"
    val posterUrl: String?,
    val backdropUrl: String?,
    val year: Int? = null,
    val progressRatio: Float = 0f
)

data class MediaDetails(
    val id: String,
    val imdbId: String?,
    val title: String,
    val overview: String,
    val backdropUrl: String?,
    val posterUrl: String?,
    val year: Int?,
    val runtimeMinutes: Int?,
    val genres: List<String> = emptyList()
)

interface CatalogRepository {
    suspend fun loadContinueWatching(): List<CatalogTile>
    suspend fun loadCatalogRows(): Map<String, List<CatalogTile>>
    suspend fun loadDetails(tile: CatalogTile): MediaDetails
}

class NextCatalogRepository(
    private val tmdbApiKey: String,
    private val cinemetaBaseUrl: String = "https://v3-cinemeta.strem.io",
    private val tmdbBaseUrl: String = "https://api.themoviedb.org/3"
) : CatalogRepository, SeasonPanelRepository {

    override suspend fun loadContinueWatching(): List<CatalogTile> = emptyList()

    override suspend fun loadCatalogRows(): Map<String, List<CatalogTile>> = emptyMap()

    override suspend fun loadDetails(tile: CatalogTile): MediaDetails =
        MediaDetails(
            id = tile.id,
            imdbId = tile.imdbId,
            title = tile.title,
            overview = "",
            backdropUrl = tile.backdropUrl,
            posterUrl = tile.posterUrl,
            year = tile.year,
            runtimeMinutes = null
        )

    override suspend fun loadSeasons(request: SeasonPanelRequest): List<Int> = listOf(1)

    override suspend fun loadEpisodes(request: SeasonPanelRequest, season: Int): List<EpisodeItem> =
        emptyList()

    override suspend fun loadStreams(
        request: SeasonPanelRequest,
        episode: EpisodeItem
    ): List<StreamSource> = emptyList()
}
