package com.nextplayer.tv.panel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nextplayer.tv.core.AddonEndpoint
import com.nextplayer.tv.core.AddonRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PanelStep {
    EPISODES,
    ADDONS,
    STREAMS
}

class SeasonPanelViewModel(
    private val repository: SeasonPanelRepository,
    private val addonRegistry: AddonRegistry
) : ViewModel() {

    private val _uiState = MutableStateFlow(SeasonPanelUiState())
    val uiState: StateFlow<SeasonPanelUiState> = _uiState.asStateFlow()

    private val _step = MutableStateFlow(PanelStep.EPISODES)
    val step: StateFlow<PanelStep> = _step.asStateFlow()

    private val _addons = MutableStateFlow<List<AddonEndpoint>>(emptyList())
    val addons: StateFlow<List<AddonEndpoint>> = _addons.asStateFlow()

    private var currentRequest: SeasonPanelRequest? = null
    private val streamCache = mutableMapOf<String, List<StreamSource>>()

    fun bind(request: SeasonPanelRequest) {
        val isSameMedia = currentRequest?.mediaId == request.mediaId
        currentRequest = request
        _addons.value = addonRegistry.getAllAddons()
        _step.value = PanelStep.EPISODES

        if (isSameMedia && _uiState.value.seasons.isNotEmpty()) {
            selectSeason(request.seasonNumber)
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingSeasons = true,
                    selectedSeason = request.seasonNumber,
                    errorMessage = null
                )
            }
            runCatching { repository.loadSeasons(request) }
                .onSuccess { seasons ->
                    val normalized = seasons.ifEmpty { listOf(1) }
                    val targetSeason = if (request.seasonNumber in normalized) {
                        request.seasonNumber
                    } else {
                        normalized.first()
                    }
                    _uiState.update {
                        it.copy(
                            isLoadingSeasons = false,
                            seasons = normalized,
                            selectedSeason = targetSeason
                        )
                    }
                    loadEpisodesInternal(request, targetSeason)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingSeasons = false,
                            errorMessage = err.message ?: "No se pudieron cargar las temporadas"
                        )
                    }
                }
        }
    }

    fun selectSeason(season: Int) {
        val req = currentRequest ?: return
        _step.value = PanelStep.EPISODES
        _uiState.update {
            it.copy(
                selectedSeason = season,
                activeEpisode = null,
                streams = emptyList(),
                errorMessage = null
            )
        }
        viewModelScope.launch {
            loadEpisodesInternal(req, season)
        }
    }

    fun onEpisodeSelected(episode: EpisodeItem) {
        _uiState.update {
            it.copy(
                activeEpisode = episode,
                streams = emptyList(),
                errorMessage = null
            )
        }
        _step.value = PanelStep.ADDONS
    }

    fun onAddonSelected(addon: AddonEndpoint) {
        val req = currentRequest ?: return
        val episode = _uiState.value.activeEpisode ?: return
        val cacheKey = "${addon.id}:${req.mediaId}:S${episode.season}E${episode.episode}"

        _step.value = PanelStep.STREAMS
        streamCache[cacheKey]?.let { cached ->
            _uiState.update { it.copy(isLoadingStreams = false, streams = cached, errorMessage = null) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingStreams = true, streams = emptyList(), errorMessage = null) }
            val addonRequest = req.copy(
                mediaId = "${req.mediaId}|addon=${addon.id}|url=${addon.baseUrl}",
                seasonNumber = episode.season,
                episodeNumber = episode.episode
            )
            runCatching { repository.loadStreams(addonRequest, episode) }
                .onSuccess { sources ->
                    streamCache[cacheKey] = sources
                    _uiState.update {
                        it.copy(
                            isLoadingStreams = false,
                            streams = sources,
                            errorMessage = if (sources.isEmpty()) "Sin fuentes en ${addon.name}" else null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingStreams = false,
                            streams = emptyList(),
                            errorMessage = err.message ?: "Error al consultar ${addon.name}"
                        )
                    }
                }
        }
    }

    /** Devuelve true si el ViewModel absorbió el Back; false si la Activity debe cerrar según PanelOrigin. */
    fun handleBack(): Boolean {
        return when (_step.value) {
            PanelStep.STREAMS -> {
                _step.value = PanelStep.ADDONS
                true
            }
            PanelStep.ADDONS -> {
                _step.value = PanelStep.EPISODES
                true
            }
            PanelStep.EPISODES -> false
        }
    }

    private suspend fun loadEpisodesInternal(request: SeasonPanelRequest, season: Int) {
        _uiState.update { it.copy(isLoadingSeasons = true, errorMessage = null) }
        runCatching { repository.loadEpisodes(request, season) }
            .onSuccess { episodes ->
                _uiState.update {
                    it.copy(
                        isLoadingSeasons = false,
                        episodes = episodes,
                        errorMessage = null
                    )
                }
            }
            .onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingSeasons = false,
                        episodes = emptyList(),
                        errorMessage = err.message ?: "No se pudieron cargar los episodios"
                    )
                }
            }
    }
}
