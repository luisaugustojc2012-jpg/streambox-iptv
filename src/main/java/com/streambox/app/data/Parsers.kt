package com.streambox.app.data

object Classifier {
    fun sectionFor(group: String, url: String): Section {
        val g = group.lowercase()
        val u = url.lowercase()
        return when {
            g.contains("docum") -> Section.DOCS
            u.contains("/series/") || g.contains("serie") || g.contains("série") ||
                g.contains("novela") || g.contains("anime") -> Section.SERIES
            u.contains("/movie/") || g.contains("filme") || g.contains("movie") ||
                g.contains("cine") || g.contains("vod") || g.contains("lançamento") ||
                g.contains("lancamento") -> Section.MOVIES
            u.endsWith(".mp4") || u.endsWith(".mkv") || u.endsWith(".avi") -> Section.MOVIES
            else -> Section.LIVE
        }
    }
}

object M3uParser {
    private val attr = Regex("([\\w-]+)=\"([^\"]*)\"")

    fun parse(text: String, forceSection: Section?, idPrefix: String): List<Item> {
        val out = ArrayList<Item>()
        var title: String? = null
        var logo: String? = null
        var group = ""
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.startsWith("#EXTINF")) {
                val attrs = HashMap<String, String>()
                attr.findAll(line).forEach { attrs[it.groupValues[1].lowercase()] = it.groupValues[2] }
                logo = attrs["tvg-logo"]?.takeIf { it.isNotBlank() }
                group = attrs["group-title"]?.trim().orEmpty()
                title = line.substringAfterLast(',').trim()
                    .ifBlank { attrs["tvg-name"] ?: "Sem nome" }
            } else if (line.isEmpty() || line.startsWith("#")) {
                continue
            } else {
                val t = title
                if (t != null) {
                    val section = forceSection ?: Classifier.sectionFor(group, line)
                    out += Item(
                        id = "$idPrefix-${line.hashCode()}",
                        title = t,
                        section = section,
                        category = group.ifBlank { section.label },
                        poster = logo,
                        streamUrl = line
                    )
                }
                title = null
                logo = null
                group = ""
            }
        }
        return out
    }
}
