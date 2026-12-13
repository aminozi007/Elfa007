package com.iptv.app

import android.content.SharedPreferences
import android.graphics.BitmapFactory
import android.util.LruCache
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.*
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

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

class Store(private val sp: SharedPreferences) {
    fun favs(): List<Item> = JSONArray(sp.getString("fav", "[]")).let { a -> (0 until a.length()).map { Item.from(a.getJSONObject(it)) } }
    fun toggle(i: Item) {
        val l = favs().toMutableList()
        if (!l.removeAll { it.id == i.id && it.type == i.type }) l.add(i)
        sp.edit().putString("fav", JSONArray(l.map { it.toJson() }).toString()).apply()
    }
    fun pos(u: String) = sp.getLong("pos_$u", 0L)
    fun setPos(u: String, v: Long) = sp.edit().putLong("pos_$u", v).apply()
    fun forget() = sp.edit().remove("p").apply()
}

class MainActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val sp = getSharedPreferences("c", 0)
        setContent { MaterialTheme(darkColorScheme()) { Surface(Modifier.fillMaxSize()) { App(sp) } } }
    }
}

@Composable fun App(sp: SharedPreferences) {
    val store = remember { Store(sp) }
    var api by remember { mutableStateOf<Api?>(null) }
    var playing by remember { mutableStateOf<String?>(null) }
    val a = api
    val pl = playing
    when {
        pl != null -> PlayerScreen(pl, store) { playing = null }
        a == null -> Login(sp) { api = it }
        else -> Home(a, store, { playing = it }) { store.forget(); api = null }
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
    Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
        Text("IPTV", fontSize = 44.sp, color = Color.Red, fontWeight = FontWeight.Bold)
        OutlinedTextField(url, { url = it }, Modifier.fillMaxWidth(), label = { Text("URL (http://serveur:port)") }, singleLine = true)
        OutlinedTextField(u, { u = it }, Modifier.fillMaxWidth(), label = { Text("Nom d'utilisateur") }, singleLine = true)
        OutlinedTextField(p, { p = it }, Modifier.fillMaxWidth(), label = { Text("Mot de passe") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation())
        if (err.isNotEmpty()) Text(err, color = Color.Red)
        Button({ go() }, Modifier.fillMaxWidth(), enabled = !busy) { Text(if (busy) "Connexion…" else "Se connecter") }
    }
}

@Composable fun Poster(i: Item, click: () -> Unit) {
    Column(Modifier.width(120.dp).padding(4.dp).clickable(onClick = click)) {
        Box {
            AsyncImage(i.img, i.name, Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(6.dp)).background(Color.DarkGray), contentScale = ContentScale.Crop)
            if (i.rating > 0) Text("★ %.1f".format(i.rating), Modifier.align(Alignment.TopEnd).background(Color(0xCC000000)).padding(horizontal = 4.dp),
                fontSize = 11.sp, color = Color(0xFFFFC107))
        }
        Text(i.name, maxLines = 2, fontSize = 12.sp)
    }
}

@Composable fun Loader() = Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }

@Composable fun Home(a: Api, store: Store, play: (String) -> Unit, logout: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    val types = listOf("movie", "series", "live")
    val names = listOf("Films", "Séries", "TV", "♥")
    var data by remember { mutableStateOf<Map<String, List<Item>>?>(null) }
    var query by remember { mutableStateOf("") }
    var sel by remember { mutableStateOf<Item?>(null) }
    var info by remember { mutableStateOf<Info?>(null) }
    var favs by remember { mutableStateOf(store.favs()) }
    var sort by remember { mutableIntStateOf(0) }
    LaunchedEffect(tab) {
        if (tab < 3) { data = null; data = withContext(Dispatchers.IO) { runCatching { a.load(types[tab]) }.getOrDefault(emptyMap()) } }
    }
    LaunchedEffect(sel) {
        info = null
        sel?.let { s -> info = withContext(Dispatchers.IO) { runCatching { a.info(s) }.getOrDefault(Info("Infos indisponibles")) } }
    }
    val q = query.trim()
    val d = data
    val mode = if (tab < 2) sort else 0
    val flat: List<Item>? = when {
        tab == 3 -> favs.filter { it.name.contains(q, true) }
        q.isNotEmpty() || mode > 0 -> d?.values?.flatten()?.filter { it.name.contains(q, true) }?.arranged(mode)?.take(300)
        else -> null
    }
    val latest = remember(d, tab) {
        if (tab < 2) (d?.values?.flatten() ?: emptyList()).filter { it.added > 0 }.arranged(1).take(30) else emptyList()
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("IPTV", color = Color.Red, fontWeight = FontWeight.Bold, fontSize = 24.sp, modifier = Modifier.padding(end = 12.dp))
            names.forEachIndexed { i, n -> TextButton({ tab = i }) { Text(n, color = if (i == tab) Color.White else Color.Gray) } }
            Spacer(Modifier.weight(1f))
            TextButton(logout) { Text("Quitter") }
        }
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 8.dp), placeholder = { Text("Rechercher") }, singleLine = true)
        if (tab < 2) Row(Modifier.padding(horizontal = 8.dp)) {
            listOf("Catégories", "Récents", "Mieux notés").forEachIndexed { i, n ->
                TextButton({ sort = i }) {
                    Text(n, color = if (i == sort) Color.White else Color.Gray, fontWeight = if (i == sort) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
        when {
            flat != null -> if (flat.isEmpty()) Box(Modifier.fillMaxSize(), Alignment.Center) { Text("Aucun résultat") }
            else LazyVerticalGrid(GridCells.Adaptive(120.dp), contentPadding = PaddingValues(8.dp)) { items(flat) { Poster(it) { sel = it } } }
            d == null -> Loader()
            d.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) { Text("Aucun contenu") }
            else -> LazyColumn {
                if (latest.isNotEmpty()) item {
                    Text("Derniers ajouts", Modifier.padding(start = 12.dp, top = 12.dp, bottom = 4.dp), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    LazyRow(contentPadding = PaddingValues(horizontal = 8.dp)) { items(latest) { Poster(it) { sel = it } } }
                }
                d.forEach { (cat, list) ->
                    item {
                        Text(cat, Modifier.padding(start = 12.dp, top = 12.dp, bottom = 4.dp), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        LazyRow(contentPadding = PaddingValues(horizontal = 8.dp)) { items(list.take(60)) { Poster(it) { sel = it } } }
                    }
                }
            }
        }
    }
    sel?.let { s ->
        AlertDialog(onDismissRequest = { sel = null },
            confirmButton = { if (s.type != "series") TextButton({ sel = null; play(a.url(s)) }) { Text("▶ Lecture") } },
            dismissButton = { TextButton({ sel = null }) { Text("Fermer") } },
            title = { Text(s.name) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    val inf = info
                    Text(listOfNotNull(if (s.rating > 0) "★ %.1f".format(s.rating) else null, s.addedStr().ifBlank { null }?.let { "ajouté le $it" }, inf?.year?.ifBlank { null }, inf?.genre?.ifBlank { null }).joinToString(" · "), color = Color.Gray)
                    TextButton({ store.toggle(s); favs = store.favs() }) {
                        Text(if (favs.any { it.id == s.id && it.type == s.type }) "♥ Retirer des favoris" else "♡ Ajouter aux favoris")
                    }
                    if (inf == null) CircularProgressIndicator() else {
                        if (inf.plot.isNotBlank()) Text(inf.plot, fontSize = 13.sp)
                        inf.episodes.forEach { (t, u) -> TextButton({ sel = null; play(u) }) { Text(t) } }
                    }
                }
            })
    }
}

@Composable fun PlayerScreen(url: String, store: Store, close: () -> Unit) {
    val ctx = LocalContext.current
    val live = url.endsWith(".m3u8")
    var err by remember { mutableStateOf("") }
    val ex = remember {
        ExoPlayer.Builder(ctx).build().apply {
            setMediaItem(MediaItem.fromUri(url)); prepare()
            if (!live) seekTo(store.pos(url))
            playWhenReady = true
            addListener(object : Player.Listener {
                override fun onPlayerError(e: PlaybackException) { err = "Erreur de lecture : ${e.errorCodeName}" }
            })
        }
    }
    fun save() {
        if (live) return
        val d = ex.duration
        store.setPos(url, if (d > 0 && ex.currentPosition > d - 30000) 0L else ex.currentPosition)
    }
    LaunchedEffect(Unit) { while (true) { delay(5000); save() } }
    DisposableEffect(Unit) { onDispose { save(); ex.release() } }
    BackHandler(onBack = close)
    Box(Modifier.fillMaxSize()) {
        AndroidView({ PlayerView(it).apply { player = ex } }, Modifier.fillMaxSize())
        if (err.isNotEmpty()) Text(err, Modifier.align(Alignment.Center), color = Color.Red)
    }
}
