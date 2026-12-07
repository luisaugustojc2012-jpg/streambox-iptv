package com.streambox.app.data

import android.content.Context
import java.io.File

enum class Section(val label: String) {
    HOME("Início"),
    MOVIES("Filmes"),
    SERIES("Séries"),
    DOCS("Documentários"),
    LIVE("Canais Abertos")
}

data class Item(
    val id: String,
    val title: String,
    val section: Section,
    val category: String,
    val poster: String? = null,
    val backdrop: String? = null,
    val plot: String? = null,
    val year: String? = null,
    val rating: String? = null,
    val streamUrl: String? = null,
    val seriesId: String? = null,
    /** Momento (em segundos) em que o título entrou no catálogo; 0 = desconhecido. */
    val addedAt: Long = 0L
) {
    val isSeries: Boolean get() = seriesId != null
}

data class Episode(
    val id: String,
    val title: String,
    val season: Int,
    val number: Int,
    val url: String,
    val image: String?,
    val plot: String?
)

data class Config(
    val xtreamHost: String = "",
    val xtreamUser: String = "",
    val xtreamPass: String = "",
    val m3uUrl: String = "",
    val freeChannels: Boolean = true
) {
    val hasXtream: Boolean get() = xtreamHost.isNotBlank() && xtreamUser.isNotBlank() && xtreamPass.isNotBlank()
    val hasM3u: Boolean get() = m3uUrl.isNotBlank()
}

class ConfigStore(context: Context) {
    private val sp = context.getSharedPreferences("streambox", Context.MODE_PRIVATE)

    fun isConfigured(): Boolean = sp.getBoolean("configured", false)

    fun load(): Config = Config(
        xtreamHost = sp.getString("xHost", "") ?: "",
        xtreamUser = sp.getString("xUser", "") ?: "",
        xtreamPass = sp.getString("xPass", "") ?: "",
        m3uUrl = sp.getString("m3u", "") ?: "",
        freeChannels = sp.getBoolean("free", true)
    )

    fun save(c: Config) {
        sp.edit()
            .putString("xHost", c.xtreamHost)
            .putString("xUser", c.xtreamUser)
            .putString("xPass", c.xtreamPass)
            .putString("m3u", c.m3uUrl)
            .putBoolean("free", c.freeChannels)
            .putBoolean("configured", true)
            .apply()
    }
}

/**
 * Guarda quando cada título apareceu pela primeira vez no app.
 * Na primeira carga tudo vira "linha de base" (não é novidade); a partir daí,
 * qualquer título que não estava na lista recebe a data de hoje e entra em "Lançamentos e novidades".
 */
class SeenStore(context: Context) {
    private val file = File(context.filesDir, "seen.tsv")
    private val known = HashMap<String, Long>()

    init {
        try {
            if (file.exists()) {
                file.forEachLine { line ->
                    val i = line.indexOf('\t')
                    if (i > 0) known[line.substring(0, i)] = line.substring(i + 1).toLongOrNull() ?: 0L
                }
            }
        } catch (_: Exception) {
        }
    }

    @Synchronized
    fun stamp(items: List<Item>): List<Item> {
        val firstRun = known.isEmpty()
        val now = System.currentTimeMillis() / 1000
        var changed = false
        val out = items.map { item ->
            if (item.section == Section.LIVE) {
                item
            } else {
                if (!known.containsKey(item.id)) {
                    known[item.id] = if (firstRun) 0L else now
                    changed = true
                }
                val firstSeen = known[item.id] ?: 0L
                if (firstSeen > item.addedAt) item.copy(addedAt = firstSeen) else item
            }
        }
        if (changed) {
            try {
                file.bufferedWriter().use { w ->
                    known.forEach { (k, v) ->
                        w.write(k)
                        w.write("\t")
                        w.write(v.toString())
                        w.newLine()
                    }
                }
            } catch (_: Exception) {
            }
        }
        return out
    }
}
