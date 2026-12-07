package com.streambox.app.data

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

private fun JSONObject.str(key: String): String? {
    if (!has(key) || isNull(key)) return null
    val s = optString(key)
    return if (s.isBlank() || s == "null") null else s
}

class XtreamClient(
    private val http: OkHttpClient,
    host: String,
    private val user: String,
    private val pass: String
) {
    private val base: String = host.trim().trimEnd('/').let {
        if (it.startsWith("http://") || it.startsWith("https://")) it else "http://$it"
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun api(action: String?, extra: String = ""): String =
        "$base/player_api.php?username=${enc(user)}&password=${enc(pass)}" +
            (if (action != null) "&action=$action" else "") + extra

    private fun getJson(url: String): String {
        val req = Request.Builder().url(url).header("User-Agent", "VLC/3.0.18 LibVLC/3.0.18").build()
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw RuntimeException("HTTP ${r.code}")
            return r.body?.string() ?: throw RuntimeException("Resposta vazia")
        }
    }

    private fun categories(action: String): Map<String, String> {
        return try {
            val arr = JSONArray(getJson(api(action)))
            val map = HashMap<String, String>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.str("category_id") ?: continue
                map[id] = o.str("category_name") ?: id
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun isDoc(name: String) = name.lowercase().contains("docum")

    fun loadAll(): List<Item> {
        val auth = JSONObject(getJson(api(null)))
        val info = auth.optJSONObject("user_info")
        if (info == null || info.optString("auth") != "1") {
            throw RuntimeException("Login ou senha inválidos")
        }

        val out = ArrayList<Item>()

        val vodCats = categories("get_vod_categories")
        try {
            val arr = JSONArray(getJson(api("get_vod_streams")))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.str("stream_id") ?: continue
                val cat = o.str("category_id")?.let { vodCats[it] } ?: "Filmes"
                val ext = o.str("container_extension") ?: "mp4"
                out += Item(
                    id = "v-$id",
                    title = o.str("name") ?: "Sem título",
                    section = if (isDoc(cat)) Section.DOCS else Section.MOVIES,
                    category = cat,
                    poster = o.str("stream_icon"),
                    rating = o.str("rating"),
                    streamUrl = "$base/movie/$user/$pass/$id.$ext",
                    addedAt = o.str("added")?.toLongOrNull() ?: 0L
                )
            }
        } catch (_: Exception) {
        }

        val serCats = categories("get_series_categories")
        try {
            val arr = JSONArray(getJson(api("get_series")))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.str("series_id") ?: continue
                val cat = o.str("category_id")?.let { serCats[it] } ?: "Séries"
                val backdrop = o.optJSONArray("backdrop_path")?.let { if (it.length() > 0) it.optString(0) else null }
                out += Item(
                    id = "s-$id",
                    title = o.str("name") ?: "Sem título",
                    section = if (isDoc(cat)) Section.DOCS else Section.SERIES,
                    category = cat,
                    poster = o.str("cover"),
                    backdrop = backdrop?.takeIf { it.isNotBlank() },
                    plot = o.str("plot"),
                    year = (o.str("releaseDate") ?: o.str("release_date"))?.take(4),
                    rating = o.str("rating"),
                    seriesId = id,
                    addedAt = o.str("last_modified")?.toLongOrNull() ?: 0L
                )
            }
        } catch (_: Exception) {
        }

        val liveCats = categories("get_live_categories")
        try {
            val arr = JSONArray(getJson(api("get_live_streams")))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.str("stream_id") ?: continue
                val cat = o.str("category_id")?.let { liveCats[it] } ?: "Canais"
                out += Item(
                    id = "l-$id",
                    title = o.str("name") ?: "Canal",
                    section = Section.LIVE,
                    category = cat,
                    poster = o.str("stream_icon"),
                    streamUrl = "$base/live/$user/$pass/$id.m3u8"
                )
            }
        } catch (_: Exception) {
        }

        return out
    }

    fun seriesEpisodes(seriesId: String): List<Episode> {
        val root = JSONObject(getJson(api("get_series_info", "&series_id=${enc(seriesId)}")))
        val out = ArrayList<Episode>()

        fun readSeason(seasonHint: Int, arr: JSONArray) {
            for (i in 0 until arr.length()) {
                val e = arr.optJSONObject(i) ?: continue
                val id = e.str("id") ?: continue
                val ext = e.str("container_extension") ?: "mp4"
                val info = e.optJSONObject("info")
                val season = e.optInt("season", seasonHint).let { if (it <= 0) seasonHint else it }
                val num = e.optInt("episode_num", i + 1)
                out += Episode(
                    id = id,
                    title = e.str("title") ?: "Episódio $num",
                    season = season,
                    number = num,
                    url = "$base/series/$user/$pass/$id.$ext",
                    image = info?.str("movie_image"),
                    plot = info?.str("plot")
                )
            }
        }

        val obj = root.optJSONObject("episodes")
        if (obj != null) {
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val arr = obj.optJSONArray(k) ?: continue
                readSeason(k.toIntOrNull() ?: 1, arr)
            }
        } else {
            val arr = root.optJSONArray("episodes")
            if (arr != null) {
                for (s in 0 until arr.length()) {
                    val sub = arr.optJSONArray(s) ?: continue
                    readSeason(s + 1, sub)
                }
            }
        }
        return out.sortedWith(compareBy({ it.season }, { it.number }))
    }
}
