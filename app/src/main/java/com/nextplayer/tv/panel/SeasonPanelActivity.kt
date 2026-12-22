package com.nextplayer.tv.panel

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.nextplayer.tv.data.StaticAddonRegistry
import com.nextplayer.tv.data.TmdbCinemetaPanelRepository
import kotlinx.coroutines.launch

class SeasonPanelActivity : ComponentActivity() {

    private lateinit var request: SeasonPanelRequest
    private lateinit var viewModel: SeasonPanelViewModel

    private lateinit var posterView: ImageView
    private lateinit var titleView: TextView
    private lateinit var seasonButton: Button
    private lateinit var statusView: TextView
    private lateinit var episodesRecycler: RecyclerView
    private lateinit var sourcesContainer: LinearLayout
    private lateinit var sourcesHeading: TextView
    private lateinit var addonsRecycler: RecyclerView
    private lateinit var streamsRecycler: RecyclerView
    private lateinit var loadingView: ProgressBar

    private lateinit var episodeAdapter: EpisodeAdapter
    private lateinit var addonAdapter: AddonPillAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val parsed = SeasonPanelRequest.fromIntent(intent)
        if (parsed == null || parsed.mediaId.isBlank()) {
            finish()
            return
        }
        request = parsed

        // Instancia directa para cerrar panel/ rápido; luego se mueve a DI/fábrica en data/core.
        val repository = TmdbCinemetaPanelRepository(tmdbApiKey = "")
        val addonRegistry = StaticAddonRegistry(
            latinobirdUrl = "",
            addonLatamUrl = "",
            umbraUrl = ""
        )
        viewModel = SeasonPanelViewModel(repository, addonRegistry)

        setContentView(resources.getIdentifier("activity_season_panel", "layout", packageName))
        bindViews()
        setupLists()
        setupBackBehavior()
        observeState()

        viewModel.bind(request)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val parsed = SeasonPanelRequest.fromIntent(intent) ?: return
        if (parsed.mediaId.isBlank()) return
        request = parsed
        titleView.text = request.title
        viewModel.bind(request)
    }

    private fun bindViews() {
        posterView = findViewById(resources.getIdentifier("panelPoster", "id", packageName))
        titleView = findViewById(resources.getIdentifier("panelTitle", "id", packageName))
        seasonButton = findViewById(resources.getIdentifier("seasonSelectorButton", "id", packageName))
        statusView = findViewById(resources.getIdentifier("panelStatusText", "id", packageName))
        episodesRecycler = findViewById(resources.getIdentifier("episodesRecycler", "id", packageName))
        sourcesContainer = findViewById(resources.getIdentifier("sourcesContainer", "id", packageName))
        sourcesHeading = findViewById(resources.getIdentifier("sourcesHeading", "id", packageName))
        addonsRecycler = findViewById(resources.getIdentifier("addonsRecycler", "id", packageName))
        streamsRecycler = findViewById(resources.getIdentifier("streamsRecycler", "id", packageName))
        loadingView = findViewById(resources.getIdentifier("panelLoading", "id", packageName))

        titleView.text = request.title
        seasonButton.setOnClickListener {
            val seasons = viewModel.uiState.value.seasons
            if (seasons.size > 1) {
                val current = viewModel.uiState.value.selectedSeason
                val next = seasons[(seasons.indexOf(current) + 1) % seasons.size]
                viewModel.selectSeason(next)
            }
        }
    }

    private fun setupLists() {
        episodeAdapter = EpisodeAdapter { episode ->
            viewModel.onEpisodeSelected(episode)
        }
        episodesRecycler.layoutManager = LinearLayoutManager(this)
        episodesRecycler.adapter = episodeAdapter

        addonAdapter = AddonPillAdapter { addon ->
            viewModel.onAddonSelected(addon)
        }
        addonsRecycler.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        addonsRecycler.adapter = addonAdapter

        streamsRecycler.layoutManager = LinearLayoutManager(this)
    }

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state ->
                        seasonButton.text = "Temporada ${state.selectedSeason}"
                        episodeAdapter.submitList(state.episodes)
                        loadingView.visibility =
                            if (state.isLoadingSeasons || state.isLoadingStreams) View.VISIBLE else View.GONE

                        if (state.errorMessage != null) {
                            statusView.visibility = View.VISIBLE
                            statusView.text = state.errorMessage
                        } else {
                            statusView.visibility = View.GONE
                        }

                        state.activeEpisode?.let { ep ->
                            sourcesHeading.text = "T.${ep.season} Ep.${ep.episode} · ${ep.title}"
                        }
                    }
                }
                launch {
                    viewModel.addons.collect { addons ->
                        addonAdapter.submitList(addons)
                    }
                }
                launch {
                    viewModel.step.collect { step ->
                        when (step) {
                            PanelStep.EPISODES -> {
                                episodesRecycler.visibility = View.VISIBLE
                                sourcesContainer.visibility = View.GONE
                                episodesRecycler.requestFocus()
                            }
                            PanelStep.ADDONS, PanelStep.STREAMS -> {
                                episodesRecycler.visibility = View.GONE
                                sourcesContainer.visibility = View.VISIBLE
                                addonsRecycler.requestFocus()
                            }
                        }
                    }
                }
            }
        }
    }

    private fun setupBackBehavior() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (viewModel.handleBack()) return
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
            putExtra(
                "com.streamnext.tv.player.EXTRA_STREAM_TITLE",
                "${request.title} S${episode.season}E${episode.episode}"
            )
            source.subtitleUrl?.let {
                putExtra("com.streamnext.tv.player.EXTRA_SUBTITLE_URL", it)
            }
        }
        runCatching { startActivity(playerIntent) }
            .onFailure {
                Toast.makeText(this, "No se pudo abrir PlayerActivity", Toast.LENGTH_SHORT).show()
            }
    }
}
