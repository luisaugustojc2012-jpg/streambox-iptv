package com.streambox.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.streambox.app.data.Config
import com.streambox.app.data.ConfigStore
import com.streambox.app.data.Episode
import com.streambox.app.data.Item
import com.streambox.app.data.M3uParser
import com.streambox.app.data.SeenStore
import com.streambox.app.data.Section
import com.streambox.app.data.XtreamClient
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

enum class Screen { Setup, Home, Detail, Player }

data class PlayRequest(val url: String, val title: String)

/** Lista pública e legal de canais abertos do Brasil (projeto iptv-org). */
private const val FREE_CHANNELS_URL = "https://iptv-org.github.io/iptv/countries/br.m3u"

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val store = ConfigStore(app)
    private val seen = SeenStore(app)
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build()

    var config by mutableStateOf(store.load())
        private set
    var items by mutableStateOf<List<Item>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var screen by mutableStateOf(if (store.isConfigured()) Screen.Home else Screen.Setup)
        private set
    var tab by mutableStateOf(Section.HOME)
    var query by mutableStateOf("")
    var searchOpen by mutableStateOf(false)
    var selected by mutableStateOf<Item?>(null)
        private set
    var episodes by mutableStateOf<List<Episode>>(emptyList())
        private set
    var episodesLoading by mutableStateOf(false)
        private set
    var play by mutableStateOf<PlayRequest?>(null)
        private set

    private var returnTo = Screen.Home

    val isConfigured: Boolean get() = store.isConfigured()

    init {
        if (store.isConfigured()) reload()
    }

    fun reload() {
        viewModelScope.launch {
            loading = true
            error = null
            val c = config
            val (list, errs) = withContext(Dispatchers.IO) { fetch(c) }
            items = list
            error = if (list.isEmpty()) {
                errs.firstOrNull() ?: "Nenhum conteúdo encontrado. Confira as configurações."
            } else null
            loading = false
        }
    }

    private suspend fun fetch(c: Config): Pair<List<Item>, List<String>> = coroutineScope {
        val errs = java.util.Collections.synchronizedList(mutableListOf<String>())
        val jobs = mutableListOf<Deferred<List<Item>>>()
        if (c.hasXtream) jobs += async {
            try {
                XtreamClient(http, c.xtreamHost, c.xtreamUser, c.xtreamPass).loadAll()
            } catch (e: Exception) {
                errs.add("Provedor: ${e.message}")
                emptyList<Item>()
            }
        }
        if (c.hasM3u) jobs += async {
            try {
                M3uParser.parse(download(c.m3uUrl), null, "m3u")
            } catch (e: Exception) {
                errs.add("Lista M3U: ${e.message}")
                emptyList<Item>()
            }
        }
        if (c.freeChannels) jobs += async {
            try {
                M3uParser.parse(download(FREE_CHANNELS_URL), Section.LIVE, "free")
            } catch (e: Exception) {
                errs.add("Canais abertos: ${e.message}")
                emptyList<Item>()
            }
        }
        val all = jobs.awaitAll().flatten()
        Pair(seen.stamp(all), errs.toList())
    }

    private fun download(url: String): String {
        val req = Request.Builder().url(url.trim()).header("User-Agent", "VLC/3.0.18 LibVLC/3.0.18").build()
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw RuntimeException("HTTP ${r.code}")
            return r.body?.string() ?: throw RuntimeException("Resposta vazia")
        }
    }

    fun saveConfig(c: Config) {
        store.save(c)
        config = c
        screen = Screen.Home
        reload()
    }

    fun openSettings() {
        screen = Screen.Setup
    }

    fun open(item: Item) {
        selected = item
        episodes = emptyList()
        screen = Screen.Detail
        if (item.isSeries) loadEpisodes(item)
    }

    private fun loadEpisodes(item: Item) {
        val sid = item.seriesId ?: return
        val c = config
        viewModelScope.launch {
            episodesLoading = true
            episodes = withContext(Dispatchers.IO) {
                try {
                    XtreamClient(http, c.xtreamHost, c.xtreamUser, c.xtreamPass).seriesEpisodes(sid)
                } catch (_: Exception) {
                    emptyList()
                }
            }
            episodesLoading = false
        }
    }

    fun playItem(item: Item) {
        val url = item.streamUrl ?: return
        startPlayback(PlayRequest(url, item.title))
    }

    fun playEpisode(ep: Episode) {
        val name = selected?.title?.let { "$it - " } ?: ""
        startPlayback(PlayRequest(ep.url, "${name}T${ep.season}:E${ep.number} ${ep.title}"))
    }

    private fun startPlayback(req: PlayRequest) {
        returnTo = if (screen == Screen.Detail) Screen.Detail else Screen.Home
        play = req
        screen = Screen.Player
    }

    fun back() {
        when (screen) {
            Screen.Player -> {
                play = null
                screen = returnTo
            }
            Screen.Detail -> {
                selected = null
                screen = Screen.Home
            }
            Screen.Setup -> if (store.isConfigured()) screen = Screen.Home
            Screen.Home -> {
                if (searchOpen) {
                    searchOpen = false
                    query = ""
                }
            }
        }
    }
}
