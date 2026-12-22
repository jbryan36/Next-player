package com.nextplayer.tv.panel

import android.content.Intent
import android.os.Parcelable
import kotlinx.parcelize.Parcelize

enum class PanelOrigin {
    HOME,
    EXTERNAL_HOME
}

@Parcelize
data class SeasonPanelRequest(
    val mediaId: String,
    val title: String,
    val seasonNumber: Int = 1,
    val episodeNumber: Int = 1,
    val origin: PanelOrigin = PanelOrigin.HOME,
    val imdbId: String? = null,
    val posterUrl: String? = null
) : Parcelable {

    fun toIntent(activityClass: Class<*>): Intent = Intent().apply {
        setClassName("com.nextplayer.tv", activityClass.name)
        putExtra(EXTRA_REQUEST, this@SeasonPanelRequest)
    }

    companion object {
        const val EXTRA_REQUEST = "com.nextplayer.tv.panel.EXTRA_REQUEST"
        const val ACTION_OPEN_SEASON_PANEL = "com.nextplayer.tv.panel.ACTION_OPEN_SEASON_PANEL"

        fun fromIntent(intent: Intent?): SeasonPanelRequest? {
            if (intent == null) return null
            return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(EXTRA_REQUEST, SeasonPanelRequest::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(EXTRA_REQUEST)
            }
        }
    }
}

data class EpisodeItem(
    val season: Int,
    val episode: Int,
    val title: String,
    val overview: String = "",
    val durationMinutes: Int? = null,
    val progressRatio: Float = 0f,
    val stillUrl: String? = null
)

data class StreamSource(
    val label: String,
    val url: String,
    val sizeLabel: String? = null,
    val audioLabel: String? = null,
    val subtitleUrl: String? = null
)

data class SeasonPanelUiState(
    val isLoadingSeasons: Boolean = false,
    val isLoadingStreams: Boolean = false,
    val seasons: List<Int> = listOf(1),
    val selectedSeason: Int = 1,
    val episodes: List<EpisodeItem> = emptyList(),
    val activeEpisode: EpisodeItem? = null,
    val streams: List<StreamSource> = emptyList(),
    val errorMessage: String? = null
)
