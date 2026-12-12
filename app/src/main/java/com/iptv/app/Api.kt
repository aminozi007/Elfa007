package com.iptv.app

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date

data class Item(val id: String, val name: String, val img: String, val cat: String, val ext: String, val type: String, val rating: Double = 0.0, val added: Long = 0) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name).put("img", img).put("cat", cat).put("ext", ext).put("type", type).put("rating", rating).put("added", added)
    companion object {
        fun from(o: JSONObject) = Item(o.optString("id"), o.optString("name"), o.optString("img"), o.optString("cat"), o.optString("ext", "mp4"), o.optString("type"), o.optDouble("rating", 0.0), o.optLong("added", 0))
    }
}

data class Info(val plot: String = "", val year: String = "", val genre: String = "", val episodes: List<Pair<String, String>> = emptyList())

class Api(val base: String, val u: String, val p: String) {
    private fun http(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 60000
        c.setRequestProperty("User-Agent", "Mozilla/5.0")
        return c.inputStream.bufferedReader().readText()
    }
    private fun api(action: String, extra: String = "") = "$base/player_api.php?username=$u&password=$p&action=$action$extra"

    fun login(): Boolean = JSONObject(http("$base/player_api.php?username=$u&password=$p")).optJSONObject("user_info")?.optInt("auth") == 1

    fun load(type: String): Map<String, List<Item>> {
        val s = when (type) { "movie" -> "vod"; "series" -> "series"; else -> "live" }
        val ca = JSONArray(http(api("get_${s}_categories")))
        val cats = (0 until ca.length()).associate { ca.getJSONObject(it).let { o -> o.optString("category_id") to o.optString("category_name") } }
        val ser = type == "series"
        val a = JSONArray(http(api(if (ser) "get_series" else "get_${s}_streams")))
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Item(o.optString(if (ser) "series_id" else "stream_id"), o.optString("name"), o.optString(if (ser) "cover" else "stream_icon"),
                cats[o.optString("category_id")] ?: "Autres", o.optString("container_extension", "mp4"), type,
                o.optString("rating").toDoubleOrNull() ?: 0.0,
                o.optString("added").toLongOrNull() ?: o.optString("last_modified").toLongOrNull() ?: 0L)
        }.groupBy { it.cat }
    }

    fun url(i: Item) = if (i.type == "live") "$base/live/$u/$p/${i.id}.m3u8" else "$base/movie/$u/$p/${i.id}.${i.ext}"

    fun info(i: Item): Info = when (i.type) {
        "movie" -> JSONObject(http(api("get_vod_info", "&vod_id=${i.id}"))).optJSONObject("info").let {
            Info(it?.optString("plot") ?: "", (it?.optString("releasedate") ?: "").take(4), it?.optString("genre") ?: "")
        }
        "series" -> JSONObject(http(api("get_series_info", "&series_id=${i.id}"))).let { j ->
            val n = j.optJSONObject("info")
            Info(n?.optString("plot") ?: "", (n?.optString("releaseDate") ?: "").take(4), n?.optString("genre") ?: "", eps(j.optJSONObject("episodes")))
        }
        else -> JSONObject(http(api("get_short_epg", "&stream_id=${i.id}&limit=3"))).optJSONArray("epg_listings").let { a ->
            Info(plot = (0 until (a?.length() ?: 0)).joinToString("\n") { k ->
                val e = a!!.getJSONObject(k)
                "${hm(e.optString("start_timestamp"))}  ${b64(e.optString("title"))}"
            })
        }
    }

    private fun eps(o: JSONObject?): List<Pair<String, String>> {
        if (o == null) return emptyList()
        return o.keys().asSequence().sortedBy { it.toIntOrNull() ?: 0 }.flatMap { k ->
            val a = o.getJSONArray(k)
            (0 until a.length()).map {
                val e = a.getJSONObject(it)
                "S$k · E${e.optString("episode_num")} ${e.optString("title")}" to "$base/series/$u/$p/${e.optString("id")}.${e.optString("container_extension", "mp4")}"
            }
        }.toList()
    }

    private fun hm(ts: String) = runCatching { SimpleDateFormat("HH:mm").format(Date(ts.toLong() * 1000)) }.getOrDefault("")
    private fun b64(s: String) = runCatching { String(Base64.getDecoder().decode(s)) }.getOrDefault(s)
}

fun List<Item>.arranged(mode: Int): List<Item> = when (mode) {
    1 -> sortedByDescending { it.added }
    2 -> sortedByDescending { it.rating }
    else -> this
}

fun Item.addedStr(): String = if (added > 0) SimpleDateFormat("dd/MM/yyyy").format(Date(added * 1000)) else ""
