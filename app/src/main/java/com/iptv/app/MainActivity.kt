package com.iptv.app

import android.content.SharedPreferences
import android.graphics.BitmapFactory
import android.os.Bundle
import android.util.LruCache
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

// Couleurs du design Figma (NOVA+)
val BG = Color(0xFF090E14)
val SURF = Color(0xFF172532)
val SEL = Color(0xFF173A3B)
val TEAL = Color(0xFF34D6C3)
val TXT = Color(0xFFF4F7FA)
val MUT = Color(0xFF8C9AA7)
val CARD = Color(0xFF111D28)
val NAV = Color(0xFF0D1822)
val RED = Color(0xFFD1303D)
val GOLD = Color(0xFFFFC857)
val SYN = Color(0xFFC0CBD4)
val HEART = Color(0xFFFF6687)
val ONTEAL = Color(0xFF071419)

data class Play(val item: Item, val urls: List<String>, val ep: String = "")
data class Recent(val item: Item, val url: String, val ep: String)

class Store(private val sp: SharedPreferences) {
    fun favs(): List<Item> = JSONArray(sp.getString("fav", "[]")).let { a -> (0 until a.length()).map { Item.from(a.getJSONObject(it)) } }
    fun toggle(i: Item) {
        val l = favs().toMutableList()
        if (!l.removeAll { it.id == i.id && it.type == i.type }) l.add(i)
        sp.edit().putString("fav", JSONArray(l.map { it.toJson() }).toString()).apply()
    }
    fun pos(u: String) = sp.getLong("pos_$u", 0L)
    fun setPos(u: String, v: Long) = sp.edit().putLong("pos_$u", v).apply()
    fun dur(u: String) = sp.getLong("dur_$u", 0L)
    fun setDur(u: String, v: Long) = sp.edit().putLong("dur_$u", v).apply()
    fun recent(): List<Recent> = JSONArray(sp.getString("rec", "[]")).let { a ->
        (0 until a.length()).map { val o = a.getJSONObject(it); Recent(Item.from(o.getJSONObject("item")), o.optString("url"), o.optString("ep")) }
    }
    fun addRecent(r: Recent) {
        val l = recent().filter { it.url != r.url }.toMutableList()
        l.add(0, r)
        sp.edit().putString("rec", JSONArray(l.take(20).map { JSONObject().put("item", it.item.toJson()).put("url", it.url).put("ep", it.ep) }).toString()).apply()
    }
    fun progress(r: Recent): String {
        val sub = when {
            r.item.type == "live" -> "En direct"
            dur(r.url) > 0 -> "${((dur(r.url) - pos(r.url)) / 60000).coerceAtLeast(1)} min restantes"
            else -> "À reprendre"
        }
        return listOf(r.ep, sub).filter { it.isNotBlank() }.joinToString(" · ")
    }
    fun forget() = sp.edit().remove("p").apply()
}

private val imgCache = LruCache<String, android.graphics.Bitmap>(80)

@Composable fun AsyncImage(model: String, contentDescription: String?, modifier: Modifier, contentScale: ContentScale = ContentScale.Fit) {
    var bmp by remember(model) { mutableStateOf(imgCache.get(model)) }
    LaunchedEffect(model) {
        if (bmp == null && model.startsWith("http")) bmp = withContext(Dispatchers.IO) {
            runCatching {
                val c = URL(model).openConnection() as HttpURLConnection
                c.connectTimeout = 10000; c.readTimeout = 15000
                val o = BitmapFactory.Options().apply { inSampleSize = 2 }
                c.inputStream.use { BitmapFactory.decodeStream(it, null, o) }
            }.getOrNull()?.also { imgCache.put(model, it) }
        }
    }
    val b = bmp
    if (b != null) Image(b.asImageBitmap(), contentDescription, modifier, contentScale = contentScale) else Box(modifier)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = 0xFF090E14.toInt()
        window.navigationBarColor = 0xFF0D1822.toInt()
        val sp = getSharedPreferences("c", 0)
        setContent {
            MaterialTheme(darkColorScheme(primary = TEAL, background = BG, surface = BG, onSurface = TXT, onBackground = TXT)) {
                Surface(Modifier.fillMaxSize(), color = BG) { App(sp) }
            }
        }
    }
}

@Composable fun App(sp: SharedPreferences) {
    val store = remember { Store(sp) }
    var api by remember { mutableStateOf<Api?>(null) }
    var playing by remember { mutableStateOf<Play?>(null) }
    val recent = remember(playing) { store.recent() }
    val a = api
    val pl = playing
    Box(Modifier.fillMaxSize()) {
        if (a == null) Login(sp) { api = it } else Shell(a, store, recent, { playing = it }) { store.forget(); api = null }
        if (pl != null) PlayerScreen(pl, store) { playing = null }
    }
}

@Composable fun Login(sp: SharedPreferences, onOk: (Api) -> Unit) {
    var url by remember { mutableStateOf(sp.getString("url", "") ?: "") }
    var u by remember { mutableStateOf(sp.getString("u", "") ?: "") }
    var p by remember { mutableStateOf(sp.getString("p", "") ?: "") }
    var err by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun go() {
        busy = true; err = ""
        scope.launch {
            val a = Api(url.trim().trimEnd('/'), u.trim(), p.trim())
            val ok = withContext(Dispatchers.IO) { runCatching { a.login() }.getOrDefault(false) }
            busy = false
            if (ok) { sp.edit().putString("url", a.base).putString("u", a.u).putString("p", a.p).apply(); onOk(a) }
            else err = "Connexion impossible : vérifie l'URL et les identifiants"
        }
    }
    LaunchedEffect(Unit) { if (url.isNotBlank() && u.isNotBlank() && p.isNotBlank()) go() }
    Column(Modifier.fillMaxSize().background(BG).padding(32.dp), Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(TEAL))
            Spacer(Modifier.width(9.dp))
            Text("NOVA+", fontSize = 34.sp, color = TXT, fontWeight = FontWeight.Bold)
        }
        OutlinedTextField(url, { url = it }, Modifier.fillMaxWidth(), label = { Text("URL (http://serveur:port)") }, singleLine = true)
        OutlinedTextField(u, { u = it }, Modifier.fillMaxWidth(), label = { Text("Nom d'utilisateur") }, singleLine = true)
        OutlinedTextField(p, { p = it }, Modifier.fillMaxWidth(), label = { Text("Mot de passe") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation())
        if (err.isNotEmpty()) Text(err, color = RED)
        Button({ go() }, Modifier.fillMaxWidth().height(46.dp), enabled = !busy, shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = TEAL, contentColor = ONTEAL)) {
            Text(if (busy) "Connexion…" else "Se connecter", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable fun Loader() = Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = TEAL) }

@Composable fun Pill(text: String, on: Boolean, click: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(18.dp)).background(if (on) SEL else SURF).clickable(onClick = click).padding(9.dp)) {
        Text(text, color = if (on) TEAL else MUT, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable fun Poster(i: Item, click: () -> Unit) {
    Column(Modifier.width(120.dp).padding(4.dp).clickable(onClick = click)) {
        Box {
            AsyncImage(i.img, i.name, Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(8.dp)).background(SURF), contentScale = ContentScale.Crop)
            if (i.rating > 0) Text("★ ${i.stars()}", Modifier.align(Alignment.TopEnd).background(Color(0xCC000000)).padding(horizontal = 4.dp),
                fontSize = 11.sp, color = GOLD)
        }
        Text(i.name, color = TXT, maxLines = 2, fontSize = 12.sp)
    }
}

@Composable fun Thumb(i: Item, w: Int, h: Int, r: Int, df: Int, click: () -> Unit) {
    Column(Modifier.width(w.dp).clickable(onClick = click), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AsyncImage(i.img, i.name, Modifier.fillMaxWidth().height(h.dp).clip(RoundedCornerShape(r.dp)).background(SURF), contentScale = ContentScale.Crop)
        Text(i.name, color = TXT, fontSize = 10.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(i.meta(), color = MUT, fontSize = df.sp, maxLines = 1)
    }
}

@Composable fun Grid(list: List<Item>, pick: (Item) -> Unit) {
    if (list.isEmpty()) Box(Modifier.fillMaxSize(), Alignment.Center) { Text("Aucun résultat", color = MUT) }
    else LazyVerticalGrid(GridCells.Adaptive(120.dp), contentPadding = PaddingValues(8.dp)) { items(list) { Poster(it) { pick(it) } } }
}

@Composable fun SectionTitle(title: String, size: Int, link: String, open: () -> Unit) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(title, color = TXT, fontSize = size.sp, fontWeight = FontWeight.SemiBold)
        Text(link, color = TEAL, fontSize = if (size > 14) 11.sp else 10.sp, fontWeight = FontWeight.Medium, modifier = Modifier.clickable(onClick = open))
    }
}

@Composable fun RecentCard(title: String, r: Recent?, store: Store, play: (Recent) -> Unit) {
    if (r == null) return
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(title, color = TXT, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(CARD).clickable { play(r) }.padding(start = 7.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(r.item.img, r.item.name, Modifier.width(56.dp).height(46.dp).clip(RoundedCornerShape(7.dp)).background(SURF), contentScale = ContentScale.Crop)
            Column(Modifier.weight(1f).padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(r.item.name, color = TXT, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(store.progress(r), color = MUT, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(if (r.item.type == "live") "▶ Revoir" else "▶ Reprendre", color = TEAL, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable fun PageHeader(screen: Int, onTab: (Int) -> Unit, onSearch: () -> Unit) {
    val home = screen == 0
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = if (home) 18.dp else 22.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            if (home) Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(TEAL))
                Spacer(Modifier.width(7.dp))
                Text("NOVA+", color = TXT, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            } else Text(listOf("", "Live", "Films", "Séries")[screen], color = TXT, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            if (home) Box(Modifier.size(38.dp).clip(CircleShape).background(SURF).clickable(onClick = onSearch), Alignment.Center) { Text("⌕", color = TXT, fontSize = 24.sp) }
            else Text("⌕", color = TXT, fontSize = 22.sp, modifier = Modifier.clickable(onClick = onSearch))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Accueil", "Live", "Films", "Séries").forEachIndexed { i, n -> Pill(if (home) n.uppercase() else n, screen == i) { onTab(i) } }
        }
    }
}

@Composable fun BottomNav(active: Int, go: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().height(70.dp).background(NAV).padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp),
        Arrangement.SpaceBetween, Alignment.CenterVertically) {
        listOf(Triple("⌂", "Accueil", 0), Triple("▣", "Live", 1), Triple("◷", "Ma liste", 4), Triple("◉", "Profil", 5)).forEach { (ic, n, id) ->
            val c = if (id == active) TEAL else MUT
            Column(Modifier.clickable { go(id) }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(ic, color = c, fontSize = 18.sp)
                Text(n, color = c, fontSize = 9.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable fun Shell(a: Api, store: Store, recent: List<Recent>, play: (Play) -> Unit, logout: () -> Unit) {
    var screen by remember { mutableIntStateOf(0) }
    var movies by remember { mutableStateOf<Map<String, List<Item>>?>(null) }
    var series by remember { mutableStateOf<Map<String, List<Item>>?>(null) }
    var live by remember { mutableStateOf<Map<String, List<Item>>?>(null) }
    var sel by remember { mutableStateOf<Item?>(null) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var favs by remember { mutableStateOf(store.favs()) }
    var pendingCat by remember { mutableStateOf<String?>(null) }
    LaunchedEffect("movie") { movies = withContext(Dispatchers.IO) { runCatching { a.load("movie") }.getOrDefault(emptyMap()) } }
    LaunchedEffect("series") { series = withContext(Dispatchers.IO) { runCatching { a.load("series") }.getOrDefault(emptyMap()) } }
    LaunchedEffect("live") { live = withContext(Dispatchers.IO) { runCatching { a.load("live") }.getOrDefault(emptyMap()) } }
    fun goTo(s: Int, c: String?) { pendingCat = c; screen = s; sel = null; searching = false; query = "" }
    BackHandler(enabled = sel != null || searching || screen != 0) {
        when { sel != null -> sel = null; searching -> { searching = false; query = "" }; else -> screen = 0 }
    }
    val q = query.trim()
    val results: List<Item>? = if (searching && q.isNotEmpty() && screen < 4) {
        val src: List<Item> = when (screen) {
            1 -> live?.values?.flatten() ?: emptyList()
            2 -> movies?.values?.flatten() ?: emptyList()
            3 -> series?.values?.flatten() ?: emptyList()
            else -> (movies?.values?.flatten() ?: emptyList()) + (series?.values?.flatten() ?: emptyList())
        }
        src.filter { it.name.contains(q, true) }.take(300)
    } else null
    val s0 = sel
    Column(Modifier.fillMaxSize().background(BG)) {
        Box(Modifier.weight(1f)) {
            if (s0 != null) Detail(a, store, s0, favs.any { it.id == s0.id && it.type == s0.type }, { store.toggle(s0); favs = store.favs() }, play) { sel = null }
            else if (screen < 4) Column(Modifier.fillMaxSize()) {
                PageHeader(screen, { goTo(it, null) }) { searching = !searching; if (!searching) query = "" }
                if (searching) OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                    placeholder = { Text("Rechercher") }, singleLine = true)
                Box(Modifier.weight(1f)) {
                    if (results != null) Grid(results) { sel = it }
                    else when (screen) {
                        0 -> HomeContent(a, store, movies, series, live, recent, { sel = it }, play, { s, c -> goTo(s, c) })
                        1 -> key(1) { Catalog("live", live, recent, pendingCat) { sel = it } }
                        2 -> key(2) { Catalog("movie", movies, recent, pendingCat) { sel = it } }
                        else -> key(3) { Catalog("series", series, recent, pendingCat) { sel = it } }
                    }
                }
            }
            else if (screen == 4) Column(Modifier.fillMaxSize()) {
                Text("Ma liste", color = TXT, fontSize = 25.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 12.dp))
                Grid(favs) { sel = it }
            }
            else Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Profil", color = TXT, fontSize = 25.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp, bottom = 4.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CARD).padding(13.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row { Text("Serveur", color = MUT, fontSize = 10.sp, modifier = Modifier.width(92.dp)); Text(a.base, color = TXT, fontSize = 10.sp, fontWeight = FontWeight.Medium) }
                    Row { Text("Utilisateur", color = MUT, fontSize = 10.sp, modifier = Modifier.width(92.dp)); Text(a.u, color = TXT, fontSize = 10.sp, fontWeight = FontWeight.Medium) }
                }
                Box(Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(12.dp)).background(SURF).clickable(onClick = logout), Alignment.Center) {
                    Text("Se déconnecter", color = TXT, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        BottomNav(when (screen) { 1 -> 1; 4 -> 4; 5 -> 5; else -> 0 }) { goTo(it, null) }
    }
}

@Composable fun HomeContent(a: Api, store: Store, movies: Map<String, List<Item>>?, series: Map<String, List<Item>>?, live: Map<String, List<Item>>?,
                            recent: List<Recent>, pick: (Item) -> Unit, play: (Play) -> Unit, goTo: (Int, String?) -> Unit) {
    val lcats = remember(live) { live?.keys?.take(3) ?: emptyList() }
    var lsel by remember { mutableIntStateOf(0) }
    val ch: Item? = lcats.getOrNull(lsel)?.let { live?.get(it) }?.firstOrNull()
    var epg by remember(ch) { mutableStateOf("") }
    LaunchedEffect(ch) { epg = ""; if (ch != null) epg = withContext(Dispatchers.IO) { runCatching { a.info(ch).plot }.getOrDefault("") } }
    val mv = remember(movies) { (movies?.values?.flatten() ?: emptyList()).filter { it.added > 0 }.arranged(1).take(12) }
    val sr = remember(series) { (series?.values?.flatten() ?: emptyList()).filter { it.added > 0 }.arranged(1).take(12) }
    val genres = remember(movies) { movies?.keys?.filter { !isArab(it) }?.take(12) ?: emptyList() }
    fun resume(r: Recent) = play(Play(r.item, a.candidates(r.url), r.ep))
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (ch != null) item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth().height(82.dp).clip(RoundedCornerShape(14.dp)).background(SURF), Alignment.Center) {
                    AsyncImage(ch.img, ch.name, Modifier.fillMaxSize().padding(10.dp), contentScale = ContentScale.Fit)
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("Live maintenant", color = TXT, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Box(Modifier.clip(RoundedCornerShape(18.dp)).background(RED).padding(9.dp)) { Text("EN DIRECT", color = MUT, fontSize = 11.sp, fontWeight = FontWeight.Medium) }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    itemsIndexed(lcats) { i, n ->
                        Box(Modifier.clip(RoundedCornerShape(14.dp)).background(if (i == lsel) Color(0xFF173B3B) else Color(0xFF121C26)).clickable { lsel = i }
                            .padding(horizontal = 8.dp, vertical = 5.dp)) {
                            Text(n, color = if (i == lsel) Color(0xFF33D6C2) else Color(0xFFBDC9D4), fontSize = 10.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                        }
                    }
                }
                Text(epg.lines().firstOrNull { it.isNotBlank() } ?: "En direct", color = MUT, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Text(ch.name, color = GOLD, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Pill("▶  Regarder", true) { play(Play(ch, a.candidates(a.url(ch)))) }
                }
                RecentCard("Récemment regardé · Live", recent.firstOrNull { it.item.type == "live" }, store) { resume(it) }
            }
        }
        if (mv.isNotEmpty()) item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionTitle("Derniers ajouts · Films", 16, "Tout voir  ›") { goTo(2, "Derniers ajouts") }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) { items(mv) { Thumb(it, 96, 102, 9, 9) { pick(it) } } }
                RecentCard("Films récemment regardés", recent.firstOrNull { it.item.type == "movie" }, store) { resume(it) }
            }
        }
        if (genres.isNotEmpty()) item {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                SectionTitle("Explorer par genre", 16, "Tout voir  ›") { goTo(2, null) }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) { items(genres) { g -> Pill(g, false) { goTo(2, g) } } }
            }
        }
        if (sr.isNotEmpty()) item {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                SectionTitle("Derniers ajouts · Séries", 16, "Tout voir  ›") { goTo(3, "Derniers ajouts") }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) { items(sr) { Thumb(it, 99, 58, 8, 9) { pick(it) } } }
                RecentCard("Séries récemment regardées", recent.firstOrNull { it.item.type == "series" }, store) { resume(it) }
            }
        }
        if (movies == null && series == null) item { Box(Modifier.fillMaxWidth().height(160.dp), Alignment.Center) { CircularProgressIndicator(color = TEAL) } }
    }
}

@Composable fun Section(title: String, list: List<Item>, mode: Int, open: () -> Unit, pick: (Item) -> Unit) {
    if (mode == 1) Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp).clip(RoundedCornerShape(10.dp)).background(CARD).clickable(onClick = open)
        .padding(start = 14.dp, end = 13.dp, top = 13.dp, bottom = 13.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(title, color = TXT, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text("›", color = TEAL, fontSize = 18.sp)
    } else Column(Modifier.padding(vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.padding(horizontal = 20.dp)) { SectionTitle(title, 14, "Tout voir  ›", open) }
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(list) { Thumb(it, 112, 76, 8, 8) { pick(it) } }
        }
    }
}

@Composable fun Catalog(kind: String, data: Map<String, List<Item>>?, recent: List<Recent>, initialCat: String?, pick: (Item) -> Unit) {
    val vod = kind != "live"
    var mode by remember { mutableIntStateOf(0) }
    var sort by remember { mutableIntStateOf(0) }
    var cat by remember { mutableStateOf(initialCat) }
    var group by remember { mutableStateOf(false) }
    BackHandler(enabled = cat != null || group) { if (cat != null) cat = null else group = false }
    val d = data
    val ord = if (sort == 0) 1 else 2
    val rec: List<Item> = remember(recent, kind) { recent.filter { it.item.type == kind }.map { it.item }.distinctBy { it.id } }
    val arabMap: Map<String, List<Item>> = remember(d) { if (vod) (d?.filterKeys { isArab(it) } ?: emptyMap()) else emptyMap() }
    val normal: Map<String, List<Item>> = remember(d) { d?.filterKeys { !vod || !isArab(it) } ?: emptyMap() }
    val latest: List<Item> = remember(d) { if (vod) (d?.values?.flatten() ?: emptyList()).filter { it.added > 0 }.arranged(1).take(50) else emptyList() }
    val arabAll: List<Item> = remember(arabMap) { arabMap.values.flatten() }
    fun itemsOf(name: String): List<Item> = if (group) (d?.get(name) ?: emptyList()) else when (name) {
        "Récemment regardés" -> rec
        "Derniers ajouts" -> latest
        "Arabe" -> arabAll
        else -> d?.get(name) ?: emptyList()
    }
    val c = cat
    Column(Modifier.fillMaxSize()) {
        if (c == null && !group) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 14.dp), Arrangement.SpaceBetween) {
                Pill("Carrousels", mode == 0) { mode = 0 }
                Pill("Titres seuls", mode == 1) { mode = 1 }
            }
            if (vod) Row(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp), Arrangement.spacedBy(7.dp)) {
                Pill("Date d’ajout  ↓", sort == 0) { sort = 0 }
                Pill("Meilleures notes", sort == 1) { sort = 1 }
            }
        } else Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton({ if (cat != null) cat = null else group = false }) { Text("‹ Retour", color = TEAL) }
            Text(c ?: "Arabe", color = TXT, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        when {
            d == null -> Loader()
            c != null -> {
                val base = itemsOf(c)
                Grid(if (vod && c != "Derniers ajouts" && c != "Récemment regardés") base.arranged(ord) else base) { pick(it) }
            }
            group -> LazyColumn { arabMap.forEach { (k, l) -> item { Section(k, l.arranged(ord).take(60), mode, { cat = k }, pick) } } }
            d.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) { Text("Aucun contenu", color = MUT) }
            else -> LazyColumn {
                if (rec.isNotEmpty()) item { Section("Récemment regardés", rec.take(30), mode, { cat = "Récemment regardés" }, pick) }
                if (latest.isNotEmpty()) item { Section("Derniers ajouts", latest.take(30), mode, { cat = "Derniers ajouts" }, pick) }
                if (arabAll.isNotEmpty()) item { Section("Arabe", arabAll.arranged(ord).take(30), mode, { group = true }, pick) }
                normal.forEach { (k, l) -> item { Section(k, if (vod) l.arranged(ord).take(60) else l.take(60), mode, { cat = k }, pick) } }
            }
        }
    }
}

@Composable fun Detail(a: Api, store: Store, s: Item, fav: Boolean, toggleFav: () -> Unit, play: (Play) -> Unit, back: () -> Unit) {
    var info by remember(s) { mutableStateOf<Info?>(null) }
    LaunchedEffect(s) { info = withContext(Dispatchers.IO) { runCatching { a.info(s) }.getOrDefault(Info("Infos indisponibles")) } }
    val inf = info
    Column(Modifier.fillMaxSize().background(BG)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).clip(CircleShape).background(SURF).clickable(onClick = back), Alignment.Center) { Text("‹", color = TXT, fontSize = 26.sp) }
            Text(when (s.type) { "series" -> "Fiche de la série"; "live" -> "Fiche de la chaîne"; else -> "Fiche du film" }, color = TXT, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Row(Modifier.clip(RoundedCornerShape(19.dp)).background(SURF).clickable(onClick = toggleFav).padding(start = 9.dp, end = 10.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(if (fav) "♥" else "♡", color = HEART, fontSize = 22.sp)
                Spacer(Modifier.width(5.dp))
                Text("Favoris", color = TXT, fontSize = 10.sp, fontWeight = FontWeight.Medium)
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AsyncImage(s.img, s.name, Modifier.fillMaxWidth().height(208.dp).clip(RoundedCornerShape(14.dp)).background(SURF), contentScale = ContentScale.Crop)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(s.name, color = TXT, fontSize = 23.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (s.rating > 0) Text("★ ${s.stars()}", color = GOLD, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            val meta = listOf(inf?.genre, inf?.year, inf?.duration).filter { !it.isNullOrBlank() }.joinToString(" · ")
            if (meta.isNotBlank()) Text(meta, color = MUT, fontSize = 11.sp)
            if (s.type != "series") Box(Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(12.dp)).background(TEAL).clickable { play(Play(s, a.candidates(a.url(s)))) }, Alignment.Center) {
                Text("▶   Regarder maintenant", color = ONTEAL, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            if (inf == null) CircularProgressIndicator(color = TEAL) else {
                val rows = listOf("Date de sortie" to inf.release, "Réalisateur" to inf.director, "Avec" to inf.cast.split(",").joinToString(", ") { it.trim() })
                    .filter { it.second.isNotBlank() }
                if (rows.isNotEmpty()) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CARD).padding(13.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    rows.forEach { (k, v) ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(k, color = MUT, fontSize = 10.sp, modifier = Modifier.width(92.dp))
                            Text(v, color = TXT, fontSize = 10.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        }
                    }
                }
                if (inf.plot.isNotBlank()) Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(if (s.type == "live") "Programmes" else "Synopsis", color = TXT, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(inf.plot, color = SYN, fontSize = 11.sp)
                }
                if (inf.cast.isNotBlank()) Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Au casting", color = TXT, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(inf.cast.split(",").joinToString("  ·  ") { it.trim() }, color = MUT, fontSize = 10.sp)
                }
                if (inf.episodes.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Épisodes", color = TXT, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    inf.episodes.forEach { (t, u) ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(CARD).clickable { play(Play(s, a.candidates(u), t)) }.padding(horizontal = 14.dp, vertical = 12.dp),
                            Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text(t, color = TXT, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text("▶", color = TEAL, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable fun PlayerScreen(p: Play, store: Store, close: () -> Unit) {
    val ctx = LocalContext.current
    val urls = p.urls
    val url = urls[0]
    val live = url.contains("/live/")
    var err by remember { mutableStateOf("") }
    var idx by remember { mutableIntStateOf(0) }
    val ex = remember {
        val http = DefaultHttpDataSource.Factory().setUserAgent("VLC/3.0.20 LibVLC/3.0.20")
            .setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(15000).setReadTimeoutMs(30000)
        ExoPlayer.Builder(ctx).setMediaSourceFactory(DefaultMediaSourceFactory(http)).build().apply {
            setMediaItem(MediaItem.fromUri(url)); prepare()
            if (!live) seekTo(store.pos(url))
            playWhenReady = true
            addListener(object : Player.Listener {
                override fun onPlayerError(e: PlaybackException) {
                    if (idx + 1 < urls.size) { idx++; setMediaItem(MediaItem.fromUri(urls[idx])); prepare(); playWhenReady = true }
                    else err = "Lecture impossible : ${e.errorCodeName} ${e.cause?.message ?: ""}"
                }
            })
        }
    }
    fun save() {
        if (live) return
        val d = ex.duration
        if (d > 0) store.setDur(url, d)
        store.setPos(url, if (d > 0 && ex.currentPosition > d - 30000) 0L else ex.currentPosition)
    }
    LaunchedEffect(Unit) { store.addRecent(Recent(p.item, url, p.ep)) }
    LaunchedEffect(Unit) { while (true) { delay(5000); save() } }
    DisposableEffect(Unit) { onDispose { save(); ex.release() } }
    BackHandler(onBack = close)
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView({ PlayerView(it).apply { player = ex } }, Modifier.fillMaxSize())
        if (err.isNotEmpty()) Text(err, Modifier.align(Alignment.Center).padding(24.dp), color = RED)
    }
}


 
