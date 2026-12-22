package com.nextplayer.tv.panel

interface SeasonPanelRepository {
    suspend fun loadSeasons(request: SeasonPanelRequest): List<Int>
    suspend fun loadEpisodes(request: SeasonPanelRequest, season: Int): List<EpisodeItem>
    suspend fun loadStreams(request: SeasonPanelRequest, episode: EpisodeItem): List<StreamSource>
}
