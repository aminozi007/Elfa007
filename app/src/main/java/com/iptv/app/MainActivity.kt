package com.iptv.app

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.LruCache
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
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
import java.text.SimpleDateFormat
import java.util.Date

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

// ---------- Langues (le français est la langue source) ----------
val LocalLang = compositionLocalOf { "fr" }
private val TRL = listOf(
    Triple("Accueil", "Home", "الرئيسية"), Triple("Live", "Live", "مباشر"), Triple("Films", "Movies", "أفلام"), Triple("Séries", "Series", "مسلسلات"),
    Triple("Ma liste", "My list", "قائمتي"), Triple("Profil", "Profile", "الملف الشخصي"), Triple("Paramètres", "Settings", "الإعدادات"),
    Triple("Rechercher", "Search", "بحث"), Triple("Carrousels", "Carousels", "شرائح"), Triple("Titres seuls", "Titles only", "العناوين فقط"),
    Triple("Date d’ajout  ↓", "Date added  ↓", "تاريخ الإضافة  ↓"), Triple("Meilleures notes", "Top rated", "الأعلى تقييمًا"),
    Triple("Récemment regardés", "Recently watched", "شوهد مؤخرًا"), Triple("Derniers ajouts", "Latest additions", "آخر الإضافات"), Triple("Arabe", "Arabic", "عربي"),
    Triple("Tout voir  ›", "See all  ›", "عرض الكل  ›"), Triple("‹ Retour", "‹ Back", "‹ رجوع"), Triple("Aucun résultat", "No results", "لا توجد نتائج"),
    Triple("Aucun contenu", "No content", "لا يوجد محتوى"), Triple("Live maintenant", "Live now", "مباشر الآن"), Triple("EN DIRECT", "LIVE", "مباشر"),
    Triple("▶  Regarder", "▶  Watch", "▶  مشاهدة"), Triple("En direct", "Live", "مباشر"), Triple("Récemment regardé · Live", "Recently watched · Live", "شوهد مؤخرًا · مباشر"),
    Triple("Derniers ajouts · Films", "Latest additions · Movies", "آخر الإضافات · أفلام"), Triple("Films récemment regardés", "Recently watched movies", "أفلام شوهدت مؤخرًا"),
    Triple("Explorer par genre", "Browse by genre", "تصفح حسب النوع"), Triple("Derniers ajouts · Séries", "Latest additions · Series", "آخر الإضافات · مسلسلات"),
    Triple("Séries récemment regardées", "Recently watched series", "مسلسلات شوهدت مؤخرًا"), Triple("▶ Reprendre", "▶ Resume", "▶ متابعة"),
    Triple("▶ Revoir", "▶ Replay", "▶ إعادة"), Triple("Fiche du film", "Movie details", "تفاصيل الفيلم"), Triple("Fiche de la série", "Series details", "تفاصيل المسلسل"),
    Triple("Fiche de la chaîne", "Channel details", "تفاصيل القناة"), Triple("Favoris", "Favorites", "المفضلة"), Triple("▶   Regarder maintenant", "▶   Watch now", "▶   شاهد الآن"),
    Triple("Date de sortie", "Release date", "تاريخ الصدور"), Triple("Réalisateur", "Director", "المخرج"), Triple("Avec", "Cast", "بطولة"),
    Triple("Synopsis", "Synopsis", "القصة"), Triple("Programmes", "Programs", "البرامج"), Triple("Au casting", "Starring", "طاقم التمثيل"), Triple("Épisodes", "Episodes", "الحلقات"),
    Triple("Infos indisponibles", "Info unavailable", "المعلومات غير متوفرة"), Triple("Serveur", "Server", "الخادم"), Triple("Utilisateur", "User", "المستخدم"),
    Triple("Statut", "Status", "الحالة"), Triple("Expire le", "Expires on", "ينتهي في"), Triple("Illimitée", "Unlimited", "غير محدودة"), Triple("Connexions", "Connections", "الاتصالات"),
    Triple("Se déconnecter", "Log out", "تسجيل الخروج"), Triple("Nom d'utilisateur", "Username", "اسم المستخدم"), Triple("Mot de passe", "Password", "كلمة المرور"),
    Triple("Se connecter", "Sign in", "تسجيل الدخول"), Triple("Connexion…", "Connecting…", "جارٍ الاتصال…"),
    Triple("Connexion impossible : vérifie l'URL et les identifiants", "Connection failed: check the URL and credentials", "تعذر الاتصال: تحقق من الرابط والبيانات"),
    Triple("Impossible de charger le catalogue", "Unable to load the catalog", "تعذر تحميل الكتالوج"), Triple("Réessayer", "Retry", "إعادة المحاولة"),
    Triple("Modifier le serveur", "Edit server", "تعديل الخادم"), Triple("Serveur IPTV", "IPTV server", "خادم IPTV"), Triple("URL du serveur", "Server URL", "رابط الخادم"),
    Triple("Enregistrer et tester", "Save and test", "حفظ واختبار"), Triple("Connexion réussie", "Connected successfully", "تم الاتصال بنجاح"),
    Triple("Langue", "Language", "اللغة"), Triple("Affichage", "Display", "العرض"), Triple("Mode d’affichage par défaut", "Default display mode", "وضع العرض الافتراضي"),
    Triple("Tri par défaut", "Default sorting", "الترتيب الافتراضي"), Triple("Taille des vignettes", "Thumbnail size", "حجم الصور"),
    Triple("Petite", "Small", "صغير"), Triple("Normale", "Normal", "عادي"), Triple("Grande", "Large", "كبير"), Triple("Date d’ajout", "Date added", "تاريخ الإضافة"),
    Triple("Notes", "Rating", "التقييم"), Triple("Lecteur", "Player", "المشغل"), Triple("Identité du lecteur (User-Agent)", "Player identity (User-Agent)", "هوية المشغل (User-Agent)"),
    Triple("Format du direct", "Live format", "صيغة البث المباشر"), Triple("Reprendre automatiquement la lecture", "Resume playback automatically", "استئناف التشغيل تلقائيًا"),
    Triple("Plein écran en paysage", "Landscape fullscreen", "ملء الشاشة بالعرض"), Triple("Lecteur externe (VLC, MX Player…)", "External player (VLC, MX Player…)", "مشغل خارجي (VLC، MX Player…)"),
    Triple("Contenu", "Content", "المحتوى"), Triple("Masquer les catégories adultes", "Hide adult categories", "إخفاء فئات البالغين"), Triple("Données", "Data", "البيانات"),
    Triple("Actualiser le catalogue", "Refresh catalog", "تحديث الكتالوج"), Triple("Effacer l’historique", "Clear history", "مسح السجل"),
    Triple("Vider les favoris", "Clear favorites", "مسح المفضلة"), Triple("Vider le cache des images", "Clear image cache", "مسح ذاكرة الصور"),
    Triple("Fait", "Done", "تم"), Triple("Confirmer ?", "Confirm?", "تأكيد؟"), Triple("Oui", "Yes", "نعم"), Triple("Non", "No", "لا"),
    Triple("À propos", "About", "حول"), Triple("Version", "Version", "الإصدار"), Triple("Ouvrir dans un autre lecteur", "Open in another player", "فتح في مشغل آخر"),
    Triple("Lecture impossible", "Playback failed", "تعذر التشغيل"), Triple("Retour", "Back", "رجوع"), Triple("min restantes", "min left", "دقيقة متبقية"),
    Triple("À reprendre", "To resume", "للمتابعة"), Triple("Compte", "Account", "الحساب")
)
private val EN = TRL.associate { it.first to it.second }
private val AR = TRL.associate { it.first to it.third }

@Composable fun tr(s: String): String {
    val l = LocalLang.current
    return (if (l == "en") EN[s] else if (l == "ar") AR[s] else null) ?: s
}

// ---------- Stockage ----------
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
    fun creds(): Triple<String, String, String>? {
        val url = sp.getString("url", "") ?: ""; val u = sp.getString("u", "") ?: ""; val p = sp.getString("p", "") ?: ""
        return if (url.isNotBlank() && u.isNotBlank() && p.isNotBlank()) Triple(url, u, p) else null
    }
    fun saveCreds(url: String, u: String, p: String) = sp.edit().putString("url", url).putString("u", u).putString("p", p).apply()
    fun savedApi(): Api? = creds()?.let { Api(it.first, it.second, it.third) }
    fun forget() = sp.edit().remove("url").remove("u").remove("p").apply()
    fun clearHistory() {
        val e = sp.edit()
        sp.all.keys.filter { it == "rec" || it.startsWith("pos_") || it.startsWith("dur_") }.forEach { e.remove(it) }
        e.apply()
    }
    fun clearFavs() = sp.edit().remove("fav").apply()
}

class Prefs(private val sp: SharedPreferences) {
    private val m = mutableStateMapOf<String, String>().also { mm -> sp.all.forEach { (k, v) -> if (k.startsWith("s_")) mm[k] = v.toString() } }
    fun get(k: String, d: String): String = m["s_$k"] ?: d
    fun bool(k: String, d: Boolean): Boolean = get(k, d.toString()) == "true"
    fun set(k: String, v: String) { m["s_$k"] = v; sp.edit().putString("s_$k", v).apply() }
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

tailrec fun Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun openExternal(ctx: Context, url: String) {
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(url), "video/*").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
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
    val ctx = LocalContext.current
    val store = remember { Store(sp) }
    val prefs = remember { Prefs(sp) }
    var api by remember { mutableStateOf(store.savedApi()) }
    var playing by remember { mutableStateOf<Play?>(null) }
    var splash by remember { mutableStateOf(true) }
    var hist by remember { mutableIntStateOf(0) }
    val recent = remember(playing, hist) { store.recent() }
    val lang = prefs.get("lang", "fr")
    val launch: (Play) -> Unit = { p ->
        if (prefs.bool("external", false)) { store.addRecent(Recent(p.item, p.urls[0], p.ep)); openExternal(ctx, p.urls[0]) } else playing = p
    }
    CompositionLocalProvider(LocalLang provides lang, LocalLayoutDirection provides (if (lang == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr)) {
        Box(Modifier.fillMaxSize()) {
            val a = api
            if (a == null) Login(store) { api = it }
            else key(a.base, a.u, a.p) { Shell(a, store, prefs, recent, launch, { api = it }, { hist++ }) { store.forget(); api = null } }
            val pl = playing
            if (pl != null) PlayerScreen(pl, store, prefs) { playing = null }
            if (splash) Splash { splash = false }
        }
    }
}

// ---------- Écran de lancement animé ----------
@Composable fun Splash(done: () -> Unit) {
    val letters = "NOVA+"
    val pop = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }
    val tag = remember { Animatable(0f) }
    val prog = remember { letters.map { Animatable(0f) } }
    val inf = rememberInfiniteTransition(label = "rings")
    val t by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(2000, easing = LinearEasing)), label = "t")
    LaunchedEffect(Unit) {
        launch { pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 180f)) }
        prog.forEachIndexed { i, a -> launch { delay(450L + i * 110L); a.animateTo(1f, tween(500, easing = FastOutSlowInEasing)) } }
        launch { delay(1300); tag.animateTo(1f, tween(600)) }
        delay(2800)
        fade.animateTo(0f, tween(350))
        done()
    }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }.background(BG), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            for (k in 0..2) {
                val ph = (t + k / 3f) % 1f
                drawCircle(TEAL.copy(alpha = (1f - ph) * 0.30f), radius = (24f + ph * 150f).dp.toPx(), center = center, style = Stroke(width = 2.dp.toPx()))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(16.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }.clip(CircleShape).background(TEAL))
                Spacer(Modifier.width(12.dp))
                letters.forEachIndexed { i, ch ->
                    Text(ch.toString(), color = if (ch == '+') TEAL else TXT, fontSize = 44.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.graphicsLayer { alpha = prog[i].value; translationY = (1f - prog[i].value) * 36f })
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("STREAMING IPTV", color = MUT, fontSize = 11.sp, letterSpacing = 4.sp, modifier = Modifier.graphicsLayer { alpha = tag.value })
        }
    }
}

// ---------- Première connexion ----------
@Composable fun Login(store: Store, onOk: (Api) -> Unit) {
    var url by remember { mutableStateOf("") }
    var u by remember { mutableStateOf("") }
    var p by remember { mutableStateOf("") }
    var err by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun go() {
        busy = true; err = false
        scope.launch {
            val a = Api(url.trim().trimEnd('/'), u.trim(), p.trim())
            val ok = withContext(Dispatchers.IO) { runCatching { a.login() }.getOrDefault(false) }
            busy = false
            if (ok) { store.saveCreds(a.base, a.u, a.p); onOk(a) } else err = true
        }
    }
    Column(Modifier.fillMaxSize().background(BG).padding(32.dp), Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(TEAL))
            Spacer(Modifier.width(9.dp))
            Text("NOVA+", fontSize = 34.sp, color = TXT, fontWeight = FontWeight.Bold)
        }
        OutlinedTextField(url, { url = it }, Modifier.fillMaxWidth(), label = { Text("URL (http://serveur:port)") }, singleLine = true)
        OutlinedTextField(u, { u = it }, Modifier.fillMaxWidth(), label = { Text(tr("Nom d'utilisateur")) }, singleLine = true)
        OutlinedTextField(p, { p = it }, Modifier.fillMaxWidth(), label = { Text(tr("Mot de passe")) }, singleLine = true, visualTransformation = PasswordVisualTransformation())
        if (err) Text(tr("Connexion impossible : vérifie l'URL et les identifiants"), color = RED)
        Button({ go() }, Modifier.fillMaxWidth().height(46.dp), enabled = !busy && url.isNotBlank() && u.isNotBlank() && p.isNotBlank(), shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = TEAL, contentColor = ONTEAL)) {
            Text(if (busy) tr("Connexion…") else tr("Se connecter"), fontWeight = FontWeight.SemiBold)
        }
    }
}

// ---------- Composants ----------
@Composable fun Loader() = Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = TEAL) }

@Composable fun Pill(text: String, on: Boolean, click: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(18.dp)).background(if (on) SEL else SURF).clickable(onClick = click).padding(9.dp)) {
        Text(tr(text), color = if (on) TEAL else MUT, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable fun ActionBtn(label: String, bg: Color, fg: Color, click: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(12.dp)).background(bg).clickable(onClick = click), Alignment.Center) {
        Text(label, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable fun Poster(i: Item, click: () -> Unit) {
    Column(Modifier.width(120.dp).padding(4.dp).clickable(onClick = click)) {
        Box {
            AsyncImage(i.img, i.name, Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(8.dp)).background(SURF), contentScale = ContentScale.Crop)
            if (i.rating > 0) Text("★ ${i.stars()}", Modifier.align(Alignment.TopEnd).background(Color(0xCC000000)).padding(horizontal = 4.dp), fontSize = 11.sp, color = GOLD)
        }
        Text(i.name, color = TXT, maxLines = 2, fontSize = 12.sp)
    }
}

@Composable fun Thumb(i: Item, w: Int, h: Int, r: Int, df: Int, click: () -> Unit) {
    Column(Modifier.width(w.dp).clickable(onClick = click), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AsyncImage(i.img, i.name, Modifier.fillMaxWidth().height(h.dp).clip(RoundedCornerShape(r.dp)).background(SURF), contentScale = ContentScale.Crop)
        Text(i.name, color = TXT, fontSize = 10.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val m = i.meta()
        Text(if (m == "En direct") tr(m) else m, color = MUT, fontSize = df.sp, maxLines = 1)
    }
}

@Composable fun Grid(list: List<Item>, pick: (Item) -> Unit) {
    if (list.isEmpty()) Box(Modifier.fillMaxSize(), Alignment.Center) { Text(tr("Aucun résultat"), color = MUT) }
    else LazyVerticalGrid(GridCells.Adaptive(120.dp), contentPadding = PaddingValues(8.dp)) { items(list) { Poster(it) { pick(it) } } }
}

@Composable fun SectionTitle(title: String, size: Int, link: String, open: () -> Unit) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(tr(title), color = TXT, fontSize = size.sp, fontWeight = FontWeight.SemiBold)
        Text(tr(link), color = TEAL, fontSize = if (size > 14) 11.sp else 10.sp, fontWeight = FontWeight.Medium, modifier = Modifier.clickable(onClick = open))
    }
}

@Composable fun progressText(store: Store, r: Recent): String {
    val sub = when {
        r.item.type == "live" -> tr("En direct")
        store.dur(r.url) > 0 -> "${((store.dur(r.url) - store.pos(r.url)) / 60000).coerceAtLeast(1)} ${tr("min restantes")}"
        else -> tr("À reprendre")
    }
    return listOf(r.ep, sub).filter { it.isNotBlank() }.joinToString(" · ")
}

@Composable fun RecentCard(title: String, r: Recent?, store: Store, play: (Recent) -> Unit) {
    if (r == null) return
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(tr(title), color = TXT, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(CARD).clickable { play(r) }.padding(start = 7.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(r.item.img, r.item.name, Modifier.width(56.dp).height(46.dp).clip(RoundedCornerShape(7.dp)).background(SURF), contentScale = ContentScale.Crop)
            Column(Modifier.weight(1f).padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(r.item.name, color = TXT, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(progressText(store, r), color = MUT, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(tr(if (r.item.type == "live") "▶ Revoir" else "▶ Reprendre"), color = TEAL, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable fun InfoCard(rows: List<Pair<String, String>>) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CARD).padding(13.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        rows.forEach { (k, v) ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(k, color = MUT, fontSize = 10.sp, modifier = Modifier.width(92.dp))
                Text(v, color = TXT, fontSize = 10.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            }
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
            } else Text(tr(listOf("", "Live", "Films", "Séries")[screen]), color = TXT, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            if (home) Box(Modifier.size(38.dp).clip(CircleShape).background(SURF).clickable(onClick = onSearch), Alignment.Center) { Text("⌕", color = TXT, fontSize = 24.sp) }
            else Text("⌕", color = TXT, fontSize = 22.sp, modifier = Modifier.clickable(onClick = onSearch))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Accueil", "Live", "Films", "Séries").forEachIndexed { i, n ->
                val label = tr(n)
                Pill(if (home) label.uppercase() else label, screen == i) { onTab(i) }
            }
        }
    }
}

@Composable fun BottomNav(active: Int, go: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().height(70.dp).background(NAV).padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        listOf(Triple("⌂", "Accueil", 0), Triple("▣", "Live", 1), Triple("◷", "Ma liste", 4), Triple("◉", "Profil", 5)).forEach { (ic, n, id) ->
            val c = if (id == active) TEAL else MUT
            Column(Modifier.clickable { go(id) }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(ic, color = c, fontSize = 18.sp)
                Text(tr(n), color = c, fontSize = 9.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

// ---------- Structure principale ----------
@Composable fun Shell(a: Api, store: Store, prefs: Prefs, recent: List<Recent>, play: (Play) -> Unit, onApi: (Api) -> Unit, onHistoryCleared: () -> Unit, logout: () -> Unit) {
    var screen by remember { mutableIntStateOf(0) }
    var reload by remember { mutableIntStateOf(0) }
    var movies by remember { mutableStateOf<Map<String, List<Item>>?>(null) }
    var series by remember { mutableStateOf<Map<String, List<Item>>?>(null) }
    var live by remember { mutableStateOf<Map<String, List<Item>>?>(null) }
    var sel by remember { mutableStateOf<Item?>(null) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var favs by remember { mutableStateOf(store.favs()) }
    var pendingCat by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(a, reload) { movies = null; movies = withContext(Dispatchers.IO) { runCatching { a.load("movie") }.getOrDefault(emptyMap()) } }
    LaunchedEffect(a, reload) { series = null; series = withContext(Dispatchers.IO) { runCatching { a.load("series") }.getOrDefault(emptyMap()) } }
    LaunchedEffect(a, reload) { live = null; live = withContext(Dispatchers.IO) { runCatching { a.load("live") }.getOrDefault(emptyMap()) } }
    fun goTo(s: Int, c: String?) { pendingCat = c; screen = s; sel = null; searching = false; query = "" }
    BackHandler(enabled = sel != null || searching || screen != 0) {
        when { sel != null -> sel = null; searching -> { searching = false; query = "" }; screen == 6 -> screen = 5; else -> screen = 0 }
    }
    val hide = prefs.bool("hideAdult", false)
    val fm = remember(movies, hide) { if (hide) movies?.filterKeys { !isAdult(it) } else movies }
    val fs = remember(series, hide) { if (hide) series?.filterKeys { !isAdult(it) } else series }
    val fl = remember(live, hide) { if (hide) live?.filterKeys { !isAdult(it) } else live }
    val m0 = movies; val s0b = series; val l0 = live
    val failed = m0 != null && s0b != null && l0 != null && m0.isEmpty() && s0b.isEmpty() && l0.isEmpty()
    val ts = prefs.get("livefmt", "m3u8") == "ts"
    val q = query.trim()
    val results: List<Item>? = if (searching && q.isNotEmpty() && screen < 4) {
        val src: List<Item> = when (screen) {
            1 -> fl?.values?.flatten() ?: emptyList()
            2 -> fm?.values?.flatten() ?: emptyList()
            3 -> fs?.values?.flatten() ?: emptyList()
            else -> (fm?.values?.flatten() ?: emptyList()) + (fs?.values?.flatten() ?: emptyList())
        }
        src.filter { it.name.contains(q, true) }.take(300)
    } else null
    val s0 = sel
    Column(Modifier.fillMaxSize().background(BG)) {
        Box(Modifier.weight(1f)) {
            if (s0 != null) Detail(a, s0, favs.any { it.id == s0.id && it.type == s0.type }, ts, { store.toggle(s0); favs = store.favs() }, play) { sel = null }
            else if (screen < 4) Column(Modifier.fillMaxSize()) {
                PageHeader(screen, { goTo(it, null) }) { searching = !searching; if (!searching) query = "" }
                if (searching) OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                    placeholder = { Text(tr("Rechercher")) }, singleLine = true)
                Box(Modifier.weight(1f)) {
                    if (results != null) Grid(results) { sel = it }
                    else if (failed && screen == 0) Column(Modifier.fillMaxSize().padding(24.dp), Arrangement.spacedBy(12.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                        Text(tr("Impossible de charger le catalogue"), color = TXT, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Pill("Réessayer", true) { reload++ }
                            Pill("Modifier le serveur", false) { goTo(6, null) }
                        }
                    }
                    else when (screen) {
                        0 -> HomeContent(a, store, fm, fs, fl, recent, ts, { sel = it }, play, { s, c -> goTo(s, c) })
                        1 -> key(1) { Catalog("live", fl, recent, pendingCat, prefs) { sel = it } }
                        2 -> key(2) { Catalog("movie", fm, recent, pendingCat, prefs) { sel = it } }
                        else -> key(3) { Catalog("series", fs, recent, pendingCat, prefs) { sel = it } }
                    }
                }
            }
            else if (screen == 4) Column(Modifier.fillMaxSize()) {
                Text(tr("Ma liste"), color = TXT, fontSize = 25.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 12.dp))
                Grid(favs) { sel = it }
            }
            else if (screen == 5) ProfilePage(a, { goTo(it, null) }, logout)
            else SettingsPage(a, store, prefs, onApi, { reload++ }, { favs = store.favs(); onHistoryCleared() }) { screen = 5 }
        }
        BottomNav(when (screen) { 1 -> 1; 4 -> 4; 5, 6 -> 5; else -> 0 }) { goTo(it, null) }
    }
}

@Composable fun HomeContent(a: Api, store: Store, movies: Map<String, List<Item>>?, series: Map<String, List<Item>>?, live: Map<String, List<Item>>?,
                            recent: List<Recent>, ts: Boolean, pick: (Item) -> Unit, play: (Play) -> Unit, goTo: (Int, String?) -> Unit) {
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
                    Text(tr("Live maintenant"), color = TXT, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Box(Modifier.clip(RoundedCornerShape(18.dp)).background(RED).padding(9.dp)) { Text(tr("EN DIRECT"), color = MUT, fontSize = 11.sp, fontWeight = FontWeight.Medium) }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    itemsIndexed(lcats) { i, n ->
                        Box(Modifier.clip(RoundedCornerShape(14.dp)).background(if (i == lsel) Color(0xFF173B3B) else Color(0xFF121C26)).clickable { lsel = i }.padding(horizontal = 8.dp, vertical = 5.dp)) {
                            Text(n, color = if (i == lsel) Color(0xFF33D6C2) else Color(0xFFBDC9D4), fontSize = 10.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                        }
                    }
                }
                Text(epg.lines().firstOrNull { it.isNotBlank() } ?: tr("En direct"), color = MUT, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Text(ch.name, color = GOLD, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Pill("▶  Regarder", true) { play(Play(ch, a.playUrls(ch, ts))) }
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

@Composable fun Section(title: String, list: List<Item>, mode: Int, scale: Float, open: () -> Unit, pick: (Item) -> Unit) {
    if (mode == 1) Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp).clip(RoundedCornerShape(10.dp)).background(CARD).clickable(onClick = open)
        .padding(start = 14.dp, end = 13.dp, top = 13.dp, bottom = 13.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(tr(title), color = TXT, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text("›", color = TEAL, fontSize = 18.sp)
    } else Column(Modifier.padding(vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.padding(horizontal = 20.dp)) { SectionTitle(title, 14, "Tout voir  ›", open) }
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(list) { Thumb(it, (112 * scale).toInt(), (76 * scale).toInt(), 8, 8) { pick(it) } }
        }
    }
}

@Composable fun Catalog(kind: String, data: Map<String, List<Item>>?, recent: List<Recent>, initialCat: String?, prefs: Prefs, pick: (Item) -> Unit) {
    val vod = kind != "live"
    var mode by remember { mutableIntStateOf(prefs.get("mode", "0").toIntOrNull() ?: 0) }
    var sort by remember { mutableIntStateOf(prefs.get("sort", "0").toIntOrNull() ?: 0) }
    var cat by remember { mutableStateOf(initialCat) }
    var group by remember { mutableStateOf(false) }
    BackHandler(enabled = cat != null || group) { if (cat != null) cat = null else group = false }
    val scale = when (prefs.get("thumb", "1")) { "0" -> 0.88f; "2" -> 1.15f; else -> 1f }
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
            TextButton({ if (cat != null) cat = null else group = false }) { Text(tr("‹ Retour"), color = TEAL) }
            Text(tr(c ?: "Arabe"), color = TXT, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        when {
            d == null -> Loader()
            c != null -> {
                val base = itemsOf(c)
                Grid(if (vod && c != "Derniers ajouts" && c != "Récemment regardés") base.arranged(ord) else base) { pick(it) }
            }
            group -> LazyColumn { arabMap.forEach { (k, l) -> item { Section(k, l.arranged(ord).take(60), mode, scale, { cat = k }, pick) } } }
            d.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) { Text(tr("Aucun contenu"), color = MUT) }
            else -> LazyColumn {
                if (rec.isNotEmpty()) item { Section("Récemment regardés", rec.take(30), mode, scale, { cat = "Récemment regardés" }, pick) }
                if (latest.isNotEmpty()) item { Section("Derniers ajouts", latest.take(30), mode, scale, { cat = "Derniers ajouts" }, pick) }
                if (arabAll.isNotEmpty()) item { Section("Arabe", arabAll.arranged(ord).take(30), mode, scale, { group = true }, pick) }
                normal.forEach { (k, l) -> item { Section(k, if (vod) l.arranged(ord).take(60) else l.take(60), mode, scale, { cat = k }, pick) } }
            }
        }
    }
}

@Composable fun Detail(a: Api, s: Item, fav: Boolean, ts: Boolean, toggleFav: () -> Unit, play: (Play) -> Unit, back: () -> Unit) {
    var info by remember(s) { mutableStateOf<Info?>(null) }
    LaunchedEffect(s) { info = withContext(Dispatchers.IO) { runCatching { a.info(s) }.getOrDefault(Info(tr0("Infos indisponibles"))) } }
    val inf = info
    Column(Modifier.fillMaxSize().background(BG)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).clip(CircleShape).background(SURF).clickable(onClick = back), Alignment.Center) { Text("‹", color = TXT, fontSize = 26.sp) }
            Text(tr(when (s.type) { "series" -> "Fiche de la série"; "live" -> "Fiche de la chaîne"; else -> "Fiche du film" }), color = TXT, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Row(Modifier.clip(RoundedCornerShape(19.dp)).background(SURF).clickable(onClick = toggleFav).padding(start = 9.dp, end = 10.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (fav) "♥" else "♡", color = HEART, fontSize = 22.sp)
                Spacer(Modifier.width(5.dp))
                Text(tr("Favoris"), color = TXT, fontSize = 10.sp, fontWeight = FontWeight.Medium)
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
            if (s.type != "series") ActionBtn(tr("▶   Regarder maintenant"), TEAL, ONTEAL) { play(Play(s, a.playUrls(s, ts))) }
            if (inf == null) CircularProgressIndicator(color = TEAL) else {
                val rows = listOf(tr("Date de sortie") to inf.release, tr("Réalisateur") to inf.director, tr("Avec") to inf.cast.split(",").joinToString(", ") { it.trim() })
                    .filter { it.second.isNotBlank() }
                if (rows.isNotEmpty()) InfoCard(rows)
                if (inf.plot.isNotBlank()) Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(tr(if (s.type == "live") "Programmes" else "Synopsis"), color = TXT, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(inf.plot, color = SYN, fontSize = 11.sp)
                }
                if (inf.cast.isNotBlank()) Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(tr("Au casting"), color = TXT, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(inf.cast.split(",").joinToString("  ·  ") { it.trim() }, color = MUT, fontSize = 10.sp)
                }
                if (inf.episodes.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr("Épisodes"), color = TXT, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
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

fun tr0(s: String) = s

// ---------- Profil et paramètres ----------
@Composable fun ProfilePage(a: Api, go: (Int) -> Unit, logout: () -> Unit) {
    var acc by remember(a) { mutableStateOf<Account?>(null) }
    LaunchedEffect(a) { acc = withContext(Dispatchers.IO) { runCatching { a.account() }.getOrNull() } }
    val ac = acc
    val rows = listOf(tr("Serveur") to a.base, tr("Utilisateur") to a.u) + (if (ac != null) listOf(
        tr("Statut") to ac.status,
        tr("Expire le") to (if (ac.exp > 0) SimpleDateFormat("dd/MM/yyyy").format(Date(ac.exp * 1000)) else tr("Illimitée")),
        tr("Connexions") to "${ac.active}/${ac.maxCon}") else emptyList())
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(tr("Profil"), color = TXT, fontSize = 25.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp, bottom = 4.dp))
        InfoCard(rows)
        ActionBtn(tr("Paramètres") + "  ›", SURF, TXT) { go(6) }
        ActionBtn(tr("Se déconnecter"), SURF, TXT, logout)
    }
}

@Composable fun SCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CARD).padding(13.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(tr(title), color = TXT, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable fun SLabel(s: String) = Text(tr(s), color = MUT, fontSize = 10.sp)

@Composable fun Choice(opts: List<Pair<String, String>>, cur: String, pick: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(7.dp)) { opts.forEach { (k, l) -> Pill(l, k == cur) { pick(k) } } }
}

@Composable fun Toggle(label: String, on: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(tr(label), color = TXT, fontSize = 12.sp, modifier = Modifier.weight(1f).padding(end = 10.dp))
        Switch(on, change, colors = SwitchDefaults.colors(checkedTrackColor = TEAL, checkedThumbColor = ONTEAL))
    }
}

@Composable fun ActionRow(label: String, danger: Boolean = false, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(SURF).clickable(onClick = click).padding(13.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(tr(label), color = if (danger) RED else TXT, fontSize = 12.sp)
        Text("›", color = MUT, fontSize = 16.sp)
    }
}

@Composable fun SettingsPage(a: Api, store: Store, prefs: Prefs, onApi: (Api) -> Unit, refresh: () -> Unit, onCleared: () -> Unit, back: () -> Unit) {
    val saved = store.creds()
    var url by remember { mutableStateOf(saved?.first ?: a.base) }
    var user by remember { mutableStateOf(saved?.second ?: a.u) }
    var pass by remember { mutableStateOf(saved?.third ?: a.p) }
    var msg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<String?>(null) }
    var done by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).clip(CircleShape).background(SURF).clickable(onClick = back), Alignment.Center) { Text("‹", color = TXT, fontSize = 26.sp) }
            Spacer(Modifier.width(12.dp))
            Text(tr("Paramètres"), color = TXT, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        }
        SCard("Serveur IPTV") {
            OutlinedTextField(url, { url = it }, Modifier.fillMaxWidth(), label = { Text(tr("URL du serveur")) }, singleLine = true)
            OutlinedTextField(user, { user = it }, Modifier.fillMaxWidth(), label = { Text(tr("Nom d'utilisateur")) }, singleLine = true)
            OutlinedTextField(pass, { pass = it }, Modifier.fillMaxWidth(), label = { Text(tr("Mot de passe")) }, singleLine = true, visualTransformation = PasswordVisualTransformation())
            if (msg.isNotEmpty()) Text(tr(if (msg == "ok") "Connexion réussie" else "Connexion impossible : vérifie l'URL et les identifiants"), color = if (msg == "ok") TEAL else RED, fontSize = 11.sp)
            ActionBtn(tr(if (busy) "Connexion…" else "Enregistrer et tester"), TEAL, ONTEAL) {
                if (!busy) {
                    busy = true; msg = ""
                    scope.launch {
                        val na = Api(url.trim().trimEnd('/'), user.trim(), pass.trim())
                        val ok = withContext(Dispatchers.IO) { runCatching { na.login() }.getOrDefault(false) }
                        busy = false
                        if (ok) { store.saveCreds(na.base, na.u, na.p); msg = "ok"; onApi(na) } else msg = "err"
                    }
                }
            }
        }
        SCard("Langue") { Choice(listOf("fr" to "Français", "en" to "English", "ar" to "العربية"), prefs.get("lang", "fr")) { prefs.set("lang", it) } }
        SCard("Affichage") {
            SLabel("Mode d’affichage par défaut")
            Choice(listOf("0" to "Carrousels", "1" to "Titres seuls"), prefs.get("mode", "0")) { prefs.set("mode", it) }
            SLabel("Tri par défaut")
            Choice(listOf("0" to "Date d’ajout", "1" to "Notes"), prefs.get("sort", "0")) { prefs.set("sort", it) }
            SLabel("Taille des vignettes")
            Choice(listOf("0" to "Petite", "1" to "Normale", "2" to "Grande"), prefs.get("thumb", "1")) { prefs.set("thumb", it) }
        }
        SCard("Lecteur") {
            SLabel("Identité du lecteur (User-Agent)")
            Choice(listOf("vlc" to "VLC", "chrome" to "Chrome", "exo" to "ExoPlayer"), prefs.get("ua", "vlc")) { prefs.set("ua", it) }
            SLabel("Format du direct")
            Choice(listOf("m3u8" to "HLS (m3u8)", "ts" to "MPEG-TS"), prefs.get("livefmt", "m3u8")) { prefs.set("livefmt", it) }
            Toggle("Reprendre automatiquement la lecture", prefs.bool("autoresume", true)) { prefs.set("autoresume", it.toString()) }
            Toggle("Plein écran en paysage", prefs.bool("landscape", true)) { prefs.set("landscape", it.toString()) }
            Toggle("Lecteur externe (VLC, MX Player…)", prefs.bool("external", false)) { prefs.set("external", it.toString()) }
        }
        SCard("Contenu") { Toggle("Masquer les catégories adultes", prefs.bool("hideAdult", false)) { prefs.set("hideAdult", it.toString()) } }
        SCard("Données") {
            ActionRow("Actualiser le catalogue") { refresh(); done = true }
            ActionRow("Effacer l’historique", true) { confirm = "hist" }
            ActionRow("Vider les favoris", true) { confirm = "fav" }
            ActionRow("Vider le cache des images") { imgCache.evictAll(); done = true }
            if (done) Text(tr("Fait"), color = TEAL, fontSize = 11.sp)
        }
        SCard("À propos") { Text("NOVA+  ·  ${tr("Version")} 1.0", color = MUT, fontSize = 11.sp) }
    }
    confirm?.let { k ->
        AlertDialog(onDismissRequest = { confirm = null }, title = { Text(tr("Confirmer ?")) },
            confirmButton = { TextButton({ if (k == "hist") store.clearHistory() else store.clearFavs(); confirm = null; done = true; onCleared() }) { Text(tr("Oui")) } },
            dismissButton = { TextButton({ confirm = null }) { Text(tr("Non")) } })
    }
}

// ---------- Lecteur ----------
@Composable fun PlayerScreen(p: Play, store: Store, prefs: Prefs, close: () -> Unit) {
    val ctx = LocalContext.current
    val urls = p.urls
    val url = urls[0]
    val live = url.contains("/live/")
    var err by remember { mutableStateOf("") }
    var idx by remember { mutableIntStateOf(0) }
    var buffering by remember { mutableStateOf(true) }
    val ua = when (prefs.get("ua", "vlc")) {
        "chrome" -> "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        "exo" -> "ExoPlayerLib/1.3.1"
        else -> "VLC/3.0.20 LibVLC/3.0.20"
    }
    val resume = prefs.bool("autoresume", true)
    val land = prefs.bool("landscape", true)
    val ex = remember {
        val http = DefaultHttpDataSource.Factory().setUserAgent(ua).setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(15000).setReadTimeoutMs(30000)
        ExoPlayer.Builder(ctx).setMediaSourceFactory(DefaultMediaSourceFactory(http)).build().apply {
            setMediaItem(MediaItem.fromUri(url)); prepare()
            if (!live && resume) seekTo(store.pos(url))
            playWhenReady = true
            addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) { buffering = state == Player.STATE_BUFFERING }
                override fun onPlayerError(e: PlaybackException) {
                    if (idx + 1 < urls.size) { idx++; setMediaItem(MediaItem.fromUri(urls[idx])); prepare(); playWhenReady = true }
                    else err = "${e.errorCodeName} ${e.cause?.message ?: ""}"
                }
            })
        }
    }
    fun retry() { err = ""; idx = 0; ex.setMediaItem(MediaItem.fromUri(urls[0])); ex.prepare(); ex.playWhenReady = true }
    fun save() {
        if (live) return
        val d = ex.duration
        if (d > 0) store.setDur(url, d)
        store.setPos(url, if (d > 0 && ex.currentPosition > d - 30000) 0L else ex.currentPosition)
    }
    val act = ctx.findActivity()
    DisposableEffect(Unit) {
        val prev = act?.requestedOrientation
        if (land && act != null) act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val c = act?.let { WindowInsetsControllerCompat(it.window, it.window.decorView) }
        c?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            act?.requestedOrientation = prev ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            c?.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    LaunchedEffect(Unit) { store.addRecent(Recent(p.item, url, p.ep)) }
    LaunchedEffect(Unit) { while (true) { delay(5000); save() } }
    DisposableEffect(Unit) { onDispose { save(); ex.release() } }
    BackHandler(onBack = close)
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView({ PlayerView(it).apply { player = ex } }, Modifier.fillMaxSize())
        if (buffering && err.isEmpty()) CircularProgressIndicator(Modifier.align(Alignment.Center), color = TEAL)
        if (err.isNotEmpty()) Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(tr("Lecture impossible"), color = RED, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(err, color = MUT, fontSize = 11.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Réessayer", true) { retry() }
                Pill("Ouvrir dans un autre lecteur", false) { openExternal(ctx, url) }
            }
            Pill("Retour", false, close)
        }
    }
}
