package com.nextplayer.tv.panel

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback

class SeasonPanelActivity : ComponentActivity() {

    private lateinit var request: SeasonPanelRequest

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val parsed = SeasonPanelRequest.fromIntent(intent)
        if (parsed == null || parsed.mediaId.isBlank()) {
            finish()
            return
        }
        request = parsed

        setupBackBehavior()
        // Aquí conectas tu ViewModel / UI de dos columnas con request.selectedSeason o request.seasonNumber
        Toast.makeText(
            this,
            "Panel ${request.title} · T${request.seasonNumber} (${request.origin})",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun setupBackBehavior() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when (request.origin) {
                    PanelOrigin.HOME -> finish()
                    PanelOrigin.EXTERNAL_HOME -> finishAndRemoveTask()
                }
            }
        })
    }

    fun launchEpisode(episode: EpisodeItem, source: StreamSource) {
        val playerIntent = Intent().apply {
            setClassName("com.nextplayer.tv", "com.nextplayer.tv.player.PlayerActivity")
            putExtra("com.streamnext.tv.player.EXTRA_STREAM_URL", source.url)
            putExtra("com.streamnext.tv.player.EXTRA_STREAM_TITLE", "${request.title} S${episode.season}E${episode.episode}")
            source.subtitleUrl?.let { putExtra("com.streamnext.tv.playef.EXTRA_SUBTITLE_URL", it) }
        }
        startActivity(playerIntent)
    }
}
