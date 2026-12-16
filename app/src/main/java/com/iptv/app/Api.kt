package com.iptv.app

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale

data class Item(val id: String, val name: String, val img: String, val cat: String, val ext: String, val type: String, val rating: Double = 0.0, val added: Long = 0, val year: Int = 0) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name).put("img", img).put("cat", cat).put("ext", ext).put("type", type).put("rating", rating).put("added", added).put("year", year)
    companion object {
        fun from(o: JSONObject) = Item(o.optString("id"), o.optString("name"), o.optString("img"), o.optString("cat"), o.optString("ext", "mp4"), o.optString("type"), o.optDouble("rating", 0.0), o.optLong("added", 0), o.optInt("year", 0))
    }
}

data class Info(val plot: String = "", val year: String = "", val genre: String = "", val episodes: List<Pair<String, String>> = emptyList(),
                val release: String = "", val director: String = "", val cast: String = "", val duration: String = "")

data class Account(val status: String, val exp: Long, val maxCon: String, val active: String)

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
                o.optString("added").toLongOrNull() ?: o.optString("last_modified").toLongOrNull() ?: 0L,
                guessYear(o.optString("name"), o.optString("releaseDate").ifBlank { o.optString("release_date") }.ifBlank { o.optString("releasedate") }.ifBlank { o.optString("year") }))
        }.groupBy { it.cat }
    }

    fun candidates(url: String): List<String> {
        val out = mutableListOf(url)
        if (url.endsWith(".m3u8")) out.add(url.removeSuffix(".m3u8") + ".ts")
        if (url.endsWith(".ts") && url.contains("/live/")) out.add(url.removeSuffix(".ts") + ".m3u8")
        for (k in listOf("/live/", "/movie/", "/series/")) if (url.startsWith(base + k)) {
            val rest = url.removePrefix(base + k)
            out.add("$base/$rest")
            if (k == "/live/") out.add("$base/${rest.substringBeforeLast('.')}")
        }
        return out
    }

    fun playUrls(i: Item, preferTs: Boolean = false): List<String> =
        candidates(if (i.type == "live" && preferTs) "$base/live/$u/$p/${i.id}.ts" else url(i))

    fun account(): Account {
        val ui = JSONObject(http("$base/player_api.php?username=$u&password=$p")).optJSONObject("user_info")
        return Account(ui?.optString("status") ?: "", ui?.optString("exp_date")?.toLongOrNull() ?: 0L,
            ui?.optString("max_connections") ?: "", ui?.optString("active_cons") ?: "")
    }

    fun url(i: Item) = if (i.type == "live") "$base/live/$u/$p/${i.id}.m3u8" else "$base/movie/$u/$p/${i.id}.${i.ext}"

    fun info(i: Item): Info = when (i.type) {
        "movie" -> JSONObject(http(api("get_vod_info", "&vod_id=${i.id}"))).optJSONObject("info").let {
            val rel = it?.optString("releasedate") ?: ""
            Info(it?.optString("plot") ?: "", rel.take(4), it?.optString("genre") ?: "", emptyList(), rel, it?.optString("director") ?: "",
                (it?.optString("cast") ?: "").ifBlank { it?.optString("actors") ?: "" }, dur(it?.optString("duration") ?: ""))
        }
        "series" -> JSONObject(http(api("get_series_info", "&series_id=${i.id}"))).let { j ->
            val n = j.optJSONObject("info")
            val rel = n?.optString("releaseDate") ?: ""
            Info(n?.optString("plot") ?: "", rel.take(4), n?.optString("genre") ?: "", eps(j.optJSONObject("episodes")), rel, n?.optString("director") ?: "",
                n?.optString("cast") ?: "", n?.optString("episode_run_time")?.takeIf { it.isNotBlank() }?.let { "$it min" } ?: "")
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

    private fun dur(s: String): String = Regex("(\\d+):(\\d+):\\d+").matchEntire(s.trim())?.destructured?.let { (h, m) ->
        if (h.toInt() > 0) "${h.toInt()} h ${m.padStart(2, '0')}" else "${m.toInt()} min"
    } ?: s

    private fun hm(ts: String) = runCatching { SimpleDateFormat("HH:mm").format(Date(ts.toLong() * 1000)) }.getOrDefault("")
    private fun b64(s: String) = runCatching { String(Base64.getDecoder().decode(s)) }.getOrDefault(s)
}

fun List<Item>.arranged(mode: Int): List<Item> = when (mode) {
    1 -> sortedByDescending { it.added }
    2 -> sortedByDescending { it.rating }
    else -> this
}

fun Item.addedStr(): String = if (added > 0) SimpleDateFormat("dd/MM/yyyy").format(Date(added * 1000)) else ""

private val ARAB = Regex("[\\u0600-\\u06FF]|(?i)(^|[^a-z])(ar|arab\\w*|maghreb|algeri\\w*|alg[ée]rie|maroc\\w*|morocc\\w*|tunis\\w*|[ée]?gypt\\w*|saudi\\w*|khalij\\w*|gulf|liban\\w*|lebanon|syri\\w*|iraq\\w*|emirat\\w*|qatar|kuwait|libya\\w*|yemen)([^a-z]|$)")
fun isArab(cat: String): Boolean = ARAB.containsMatchIn(cat)

fun Item.stars(): String = if (rating > 0) "%.1f".format(Locale.FRANCE, rating) else ""

fun Item.meta(): String = if (type == "live") "En direct" else listOfNotNull(
    if (year > 0) year.toString() else if (added > 0) SimpleDateFormat("dd/MM/yy").format(Date(added * 1000)) else null,
    stars().ifBlank { null }?.let { "$it ★" }).joinToString(" · ")

private val ADULT = Regex("(?i)(xxx|adult|porn|18\\s*\\+|\\+\\s*18|erotic|[ée]rotique|nsfw|\\bsex(e|y)?\\b)|للكبار")
fun isAdult(cat: String): Boolean = ADULT.containsMatchIn(cat)

private val YEAR_ANY = Regex("((?:19|20)\\d{2})")
private val YEAR_PAREN = Regex("[(\\[]((?:19|20)\\d{2})[)\\]]")
private val YEAR_END = Regex("[\\s\\-]((?:19|20)\\d{2})\\s*$")

fun guessYear(name: String, rel: String = ""): Int {
    YEAR_ANY.find(rel)?.value?.toIntOrNull()?.takeIf { it in 1900..2030 }?.let { return it }
    return (YEAR_PAREN.find(name) ?: YEAR_END.find(name))?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 1900..2030 } ?: 0
}

fun List<Item>.byYear(): Map<String, List<Item>> {
    val g = groupBy { it.year }
    val m = linkedMapOf<String, List<Item>>()
    g.keys.filter { it > 0 }.sortedDescending().forEach { y -> m[y.toString()] = g[y]!!.sortedByDescending { it.added } }
    g[0]?.let { m["Année inconnue"] = it }
    return m
}
