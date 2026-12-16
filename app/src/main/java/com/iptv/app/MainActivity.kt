package com.iptv.app

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.LruCache
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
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

data class Play(val item: Item, val urls: List<String>, val ep: String = "", val list: List<Pair<String, String>> = emptyList())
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
    Triple("À reprendre", "To resume", "للمتابعة"), Triple("Compte", "Account", "الحساب"),
    Triple("Catégories", "Categories", "الفئات"), Triple("Reconnexion…", "Reconnecting…", "جارٍ إعادة الاتصال…"), Triple("Filtre", "Filter", "تصفية"),
    Triple("Filtre par défaut", "Default filter", "التصفية الافتراضية"), Triple("Par année", "By year", "حسب السنة"), Triple("Année inconnue", "Unknown year", "سنة غير معروفة"),
    Triple("Par catégorie", "By category", "حسب الفئة"), Triple("Derniers ajoutés", "Recently added", "المضافة مؤخرًا"), Triple("Ordre A → Z", "A → Z order", "ترتيب أ → ي"),
    Triple("Plus anciens d’abord", "Oldest first", "الأقدم أولاً"), Triple("Vue par défaut", "Default view", "العرض الافتراضي"), Triple("Vue", "View", "العرض"), Triple("Audio", "Audio", "الصوت"), Triple("Sous-titres", "Subtitles", "الترجمة"),
    Triple("Désactivés", "Off", "إيقاف"), Triple("Importer un fichier .srt / .vtt", "Import .srt / .vtt file", "استيراد ملف ترجمة"),
    Triple("Aucune piste disponible", "No track available", "لا يوجد مسار"), Triple("Fermer", "Close", "إغلاق")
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
    fun bumpLive(i: Item) {
        val a = JSONArray(sp.getString("livec", "[]"))
        val out = JSONArray()
        var found = false
        for (k in 0 until a.length()) {
            val o = a.getJSONObject(k)
            if (o.getJSONObject("item").optString("id") == i.id) { o.put("n", o.optInt("n") + 1); found = true }
            out.put(o)
        }
        if (!found) out.put(JSONObject().put("item", i.toJson()).put("n", 1))
        sp.edit().putString("livec", out.toString()).apply()
    }
    fun topLive(n: Int = 12): List<Item> {
        val a = JSONArray(sp.getString("livec", "[]"))
        return (0 until a.length()).map { a.getJSONObject(it) }.sortedByDescending { it.optInt("n") }.take(n).map { Item.from(it.getJSONObject("item")) }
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
        sp.all.keys.filter { it == "rec" || it == "livec" || it.startsWith("pos_") || it.startsWith("dur_") }.forEach { e.remove(it) }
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
    private fun hideBars() {
        val c = WindowInsetsControllerCompat(window, window.decorView)
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c.hide(WindowInsetsCompat.Type.systemBars())
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideBars()
    }
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= 28) window.attributes = window.attributes.also { it.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        window.statusBarColor = 0xFF090E14.toInt()
        window.navigationBarColor = 0xFF090E14.toInt()
        hideBars()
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
    val top = remember(playing, hist) { store.topLive() }
    val lang = prefs.get("lang", "fr")
    val launch: (Play) -> Unit = { p ->
        if (prefs.bool("external", false)) { store.addRecent(Recent(p.item, p.urls[0], p.ep)); openExternal(ctx, p.urls[0]) } else playing = p
    }
    CompositionLocalProvider(LocalLang provides lang, LocalLayoutDirection provides (if (lang == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr)) {
        Box(Modifier.fillMaxSize().imePadding()) {
            val a = api
            if (a == null) Box(Modifier.windowInsetsPadding(WindowInsets.displayCutout)) { Login(store) { api = it } }
            else key(a.base, a.u, a.p) { Shell(a, store, prefs, recent, top, launch, { api = it }, { hist++ }) { store.forget(); api = null } }
            val pl = playing
            if (pl != null) key(pl) { PlayerScreen(pl, store, prefs, { u -> api?.candidates(u) ?: listOf(u) }, { playing = it }) { playing = null } }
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
    Column(Modifier.width(120.dp).padding(6.dp).clickable(onClick = click), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box {
            if (i.type == "live") AsyncImage(i.img, i.name, Modifier.fillMaxWidth().height(80.dp).clip(RoundedCornerShape(10.dp)).background(SURF).padding(10.dp), contentScale = ContentScale.Fit)
            else AsyncImage(i.img, i.name, Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(10.dp)).background(SURF), contentScale = ContentScale.Crop)
            if (i.rating > 0) Text("★ ${i.stars()}", Modifier.align(Alignment.TopEnd).background(Color(0xCC000000)).padding(horizontal = 4.dp), fontSize = 11.sp, color = GOLD)
        }
        Text(i.name, color = TXT, maxLines = 2, fontSize = 12.sp)
    }
}

@Composable fun Thumb(i: Item, w: Int, h: Int, r: Int, df: Int, click: () -> Unit) {
    Column(Modifier.width(w.dp).clickable(onClick = click), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AsyncImage(i.img, i.name, Modifier.fillMaxWidth().height(h.dp).clip(RoundedCornerShape(r.dp)).background(SURF), contentScale = ContentScale.Crop)
        Text(i.name, color = TXT, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

@Composable fun TopBar(title: String, go: (Int) -> Unit, onSearch: () -> Unit, tools: @Composable () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box {
            ToolIcon(Icons.Rounded.Menu, false, "Menu") { menu = true }
            DropdownMenu(menu, { menu = false }) {
                listOf("Profil" to 5, "Paramètres" to 6, "Ma liste" to 4).forEach { (l, id) -> DropdownMenuItem({ Text(tr(l)) }, { menu = false; go(id) }) }
            }
        }
        Text(tr(title), color = TXT, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToolIcon(Icons.Rounded.Search, false, tr("Rechercher"), onSearch)
            tools()
        }
    }
}

@Composable fun BottomNav(active: Int, go: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().height(58.dp).background(NAV), verticalAlignment = Alignment.CenterVertically) {
        listOf(Icons.Rounded.Home to "Accueil", Icons.Rounded.LiveTv to "Live", Icons.Rounded.Movie to "Films", Icons.Rounded.VideoLibrary to "Séries").forEachIndexed { id, (ic, n) ->
            val col = if (id == active) TEAL else MUT
            Column(Modifier.weight(1f).fillMaxHeight().clickable { go(id) }, Arrangement.Center, Alignment.CenterHorizontally) {
                Icon(ic, null, tint = col, modifier = Modifier.size(24.dp))
                Text(tr(n), color = col, fontSize = 11.sp, maxLines = 1)
            }
        }
    }
}

// ---------- Structure principale ----------
@Composable fun Shell(a: Api, store: Store, prefs: Prefs, recent: List<Recent>, top: List<Item>, play: (Play) -> Unit, onApi: (Api) -> Unit, onHistory: () -> Unit, logout: () -> Unit) {
    val ctx = LocalContext.current
    var screen by remember { mutableIntStateOf(0) }
    var reload by remember { mutableIntStateOf(0) }
    var movies by remember { mutableStateOf<Map<String, List<Item>>?>(null) }
    var series by remember { mutableStateOf<Map<String, List<Item>>?>(null) }
    var live by remember { mutableStateOf<Map<String, List<Item>>?>(null) }
    var sel by remember { mutableStateOf<Item?>(null) }
    var liveSel by remember { mutableStateOf<Item?>(null) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var favs by remember { mutableStateOf(store.favs()) }
    var pendingCat by remember { mutableStateOf<String?>(null) }
    var view by remember { mutableIntStateOf(prefs.get("view", "0").toIntOrNull() ?: 0) }
    val filters = remember { mutableStateMapOf<Int, Int>() }
    fun defFilter(sc: Int) = (prefs.get("flt", "0").toIntOrNull() ?: 0).let { if (sc == 1 && it != 4) 0 else it }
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
    val playLive: (Item) -> Unit = { ch ->
        if (prefs.bool("external", false)) {
            val u = a.playUrls(ch, ts)[0]
            store.bumpLive(ch); store.addRecent(Recent(ch, u, "")); openExternal(ctx, u); onHistory()
        } else liveSel = ch
    }
    val pick: (Item) -> Unit = { if (it.type == "live") playLive(it) else sel = it }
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
    val onSearch: () -> Unit = {
        if (screen >= 4 || sel != null) { goTo(0, null); searching = true } else { searching = !searching; if (!searching) query = "" }
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().background(BG).windowInsetsPadding(WindowInsets.displayCutout)) {
            val title = listOf("Accueil", "Live", "Films", "Séries", "Ma liste", "Profil", "Paramètres")[screen]
            TopBar(title, { goTo(it, null) }, onSearch) {
                if (s0 == null && screen in 1..3) Toolbar(view, filters[screen] ?: defFilter(screen), screen != 1, { view = it }, { filters[screen] = it })
            }
            Box(Modifier.weight(1f)) {
                if (s0 != null) Detail(a, s0, favs.any { it.id == s0.id && it.type == s0.type }, ts, { store.toggle(s0); favs = store.favs() }, play) { sel = null }
                else if (screen < 4) Column(Modifier.fillMaxSize()) {
                    if (searching) OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                        placeholder = { Text(tr("Rechercher")) }, singleLine = true)
                    Box(Modifier.weight(1f)) {
                        if (results != null) Grid(results, pick)
                        else if (failed && screen == 0) Column(Modifier.fillMaxSize().padding(24.dp), Arrangement.spacedBy(12.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                            Text(tr("Impossible de charger le catalogue"), color = TXT, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Pill("Réessayer", true) { reload++ }
                                Pill("Modifier le serveur", false) { goTo(6, null) }
                            }
                        }
                        else when (screen) {
                            0 -> HomeContent(a, store, fm, fs, fl, recent, top, ts, pick, play, playLive, { s, c -> goTo(s, c) })
                            1 -> key(1) { Catalog("live", fl, recent, pendingCat, prefs, view, filters[1] ?: defFilter(1), pick) }
                            2 -> key(2) { Catalog("movie", fm, recent, pendingCat, prefs, view, filters[2] ?: defFilter(2), pick) }
                            else -> key(3) { Catalog("series", fs, recent, pendingCat, prefs, view, filters[3] ?: defFilter(3), pick) }
                        }
                    }
                }
                else if (screen == 4) Column(Modifier.fillMaxSize()) {
                    Grid(favs, pick)
                }
                else if (screen == 5) ProfilePage(a, { goTo(it, null) }, logout)
                else SettingsPage(a, store, prefs, onApi, { reload++ }, { favs = store.favs(); onHistory() }) { screen = 5 }
            }
            BottomNav(screen) { goTo(it, null) }
        }
        val ls = liveSel
        if (ls != null) LivePlayer(a, store, prefs, fl ?: emptyMap(), ls, { liveSel = null; onHistory(); goTo(0, null) }) { liveSel = null; onHistory() }
    }
}

@Composable fun LiveTile(ch: Item, click: () -> Unit) {
    Column(Modifier.width(116.dp).clickable(onClick = click), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.fillMaxWidth().height(68.dp).clip(RoundedCornerShape(12.dp)).background(SURF), Alignment.Center) {
            AsyncImage(ch.img, ch.name, Modifier.fillMaxSize().padding(10.dp), contentScale = ContentScale.Fit)
        }
        Text(ch.name, color = TXT, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable fun HomeContent(a: Api, store: Store, movies: Map<String, List<Item>>?, series: Map<String, List<Item>>?, live: Map<String, List<Item>>?,
                            recent: List<Recent>, top: List<Item>, ts: Boolean, pick: (Item) -> Unit, play: (Play) -> Unit, playLive: (Item) -> Unit, goTo: (Int, String?) -> Unit) {
    val liveList = remember(top, live) { if (top.isNotEmpty()) top else (live?.values?.flatten()?.take(10) ?: emptyList()) }
    val mv = remember(movies) { (movies?.values?.flatten() ?: emptyList()).filter { it.added > 0 }.arranged(1).take(12) }
    val sr = remember(series) { (series?.values?.flatten() ?: emptyList()).filter { it.added > 0 }.arranged(1).take(12) }
    val genres = remember(movies) { movies?.keys?.filter { !isArab(it) }?.take(12) ?: emptyList() }
    fun resume(r: Recent) = play(Play(r.item, a.candidates(r.url), r.ep))
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(30.dp)) {
        if (liveList.isNotEmpty()) item {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(tr("Live maintenant"), color = TXT, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Box(Modifier.clip(RoundedCornerShape(18.dp)).background(RED).padding(horizontal = 10.dp, vertical = 6.dp)) { Text(tr("EN DIRECT"), color = TXT, fontSize = 11.sp, fontWeight = FontWeight.Medium) }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) { items(liveList) { ch -> LiveTile(ch) { playLive(ch) } } }
            }
        }
        if (mv.isNotEmpty()) item {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SectionTitle("Derniers ajouts · Films", 18, "Tout voir  ›") { goTo(2, "Derniers ajouts") }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) { items(mv) { Thumb(it, 104, 112, 10, 9) { pick(it) } } }
                RecentCard("Films récemment regardés", recent.firstOrNull { it.item.type == "movie" }, store) { resume(it) }
            }
        }
        if (genres.isNotEmpty()) item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle("Explorer par genre", 18, "Tout voir  ›") { goTo(2, null) }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(genres) { g -> Pill(g, false) { goTo(2, g) } } }
            }
        }
        if (sr.isNotEmpty()) item {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SectionTitle("Derniers ajouts · Séries", 18, "Tout voir  ›") { goTo(3, "Derniers ajouts") }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) { items(sr) { Thumb(it, 120, 70, 10, 9) { pick(it) } } }
                RecentCard("Séries récemment regardées", recent.firstOrNull { it.item.type == "series" }, store) { resume(it) }
            }
        }
        if (movies == null && series == null) item { Box(Modifier.fillMaxWidth().height(160.dp), Alignment.Center) { CircularProgressIndicator(color = TEAL) } }
    }
}

@Composable fun Section(title: String, list: List<Item>, mode: Int, scale: Float, open: (() -> Unit)?, pick: (Item) -> Unit) {
    if (mode == 1) Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp).clip(RoundedCornerShape(10.dp)).background(CARD).clickable { open?.invoke() }
        .padding(start = 16.dp, end = 14.dp, top = 15.dp, bottom = 15.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(tr(title), color = TXT, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Text("›", color = TEAL, fontSize = 20.sp)
    } else Column(Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.padding(horizontal = 20.dp)) { SectionTitle(title, 15, if (open != null) "Tout voir  ›" else "", open ?: {}) }
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(list) { Thumb(it, (120 * scale).toInt(), (80 * scale).toInt(), 10, 9) { pick(it) } }
        }
    }
}

@Composable fun ToolIcon(icon: ImageVector, active: Boolean, desc: String, click: () -> Unit) {
    Box(Modifier.size(38.dp).clip(CircleShape).background(if (active) SEL else SURF).clickable(onClick = click), Alignment.Center) {
        Icon(icon, contentDescription = desc, tint = if (active) TEAL else TXT, modifier = Modifier.size(20.dp))
    }
}

@Composable fun Toolbar(view: Int, filter: Int, vod: Boolean, setView: (Int) -> Unit, setFilter: (Int) -> Unit) {
    var m2 by remember { mutableStateOf(false) }
    val filters = listOf("Par catégorie", "Derniers ajoutés", "Meilleures notes", "Par année", "Ordre A → Z", "Plus anciens d’abord")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ToolIcon(Icons.Rounded.Visibility, view == 1, tr("Vue")) { setView(1 - view) }
        Box {
            ToolIcon(Icons.Rounded.FilterAlt, filter != 0, "Filtre") { m2 = true }
            DropdownMenu(expanded = m2, onDismissRequest = { m2 = false }) {
                filters.forEachIndexed { i, l ->
                    if (vod || i == 0 || i == 4) DropdownMenuItem(text = { Text(tr(l), color = if (i == filter) TEAL else TXT) }, onClick = { setFilter(i); m2 = false })
                }
            }
        }
    }
}

@Composable fun ItemRow(i: Item, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = click).padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        AsyncImage(i.img, i.name, Modifier.size(width = 44.dp, height = 60.dp).clip(RoundedCornerShape(8.dp)).background(SURF), contentScale = if (i.type == "live") ContentScale.Fit else ContentScale.Crop)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(i.name, color = TXT, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val m = i.meta()
            Text(if (m == "En direct") tr(m) else m, color = MUT, fontSize = 11.sp)
        }
    }
}

// Affiche une liste de contenus selon la vue (0 carrousels/grille, 1 titres seuls) et le filtre choisis
@Composable fun ItemsView(items: List<Item>, filter: Int, view: Int, scale: Float, keep: Boolean, pick: (Item) -> Unit) {
    val shown = remember(items, filter, keep) {
        if (keep) items else when (filter) {
            2 -> items.sortedByDescending { it.rating }
            4 -> items.sortedBy { it.name.lowercase() }
            5 -> items.filter { it.year > 0 }.sortedBy { it.year } + items.filter { it.year == 0 }
            else -> items.sortedByDescending { it.added }
        }
    }
    if (filter == 3 && !keep) {
        val g = remember(items) { items.byYear() }
        LazyColumn {
            g.forEach { (y, l) ->
                if (view == 0) item { Section(y, l.take(60), 0, scale, null, pick) }
                else {
                    item { Text(tr(y), color = TEAL, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 4.dp)) }
                    items(l.take(60)) { ItemRow(it) { pick(it) } }
                }
            }
        }
    } else if (shown.isEmpty()) Box(Modifier.fillMaxSize(), Alignment.Center) { Text(tr("Aucun résultat"), color = MUT) }
    else if (view == 1) LazyColumn { items(shown.take(600)) { ItemRow(it) { pick(it) } } }
    else Grid(shown.take(600), pick)
}

@Composable fun Catalog(kind: String, data: Map<String, List<Item>>?, recent: List<Recent>, initialCat: String?, prefs: Prefs, view: Int, filter: Int, pick: (Item) -> Unit) {
    val vod = kind != "live"
    var cat by remember { mutableStateOf(initialCat) }
    var group by remember { mutableStateOf(false) }
    BackHandler(enabled = cat != null || group) { if (cat != null) cat = null else group = false }
    val scale = when (prefs.get("thumb", "1")) { "0" -> 0.88f; "2" -> 1.15f; else -> 1f }
    val d = data
    val rec: List<Item> = remember(recent, kind) { recent.filter { it.item.type == kind }.map { it.item }.distinctBy { it.id } }
    val arabMap: Map<String, List<Item>> = remember(d) { if (vod) (d?.filterKeys { isArab(it) } ?: emptyMap()) else emptyMap() }
    val normal: Map<String, List<Item>> = remember(d) { d?.filterKeys { !vod || !isArab(it) } ?: emptyMap() }
    val latest: List<Item> = remember(d) { if (vod) (d?.values?.flatten() ?: emptyList()).filter { it.added > 0 }.arranged(1).take(50) else emptyList() }
    val arabAll: List<Item> = remember(arabMap) { arabMap.values.flatten() }
    val all: List<Item> = remember(d) { d?.values?.flatten() ?: emptyList() }
    fun itemsOf(name: String): List<Item> = if (group) (d?.get(name) ?: emptyList()) else when (name) {
        "Récemment regardés" -> rec
        "Derniers ajouts" -> latest
        "Arabe" -> arabAll
        else -> d?.get(name) ?: emptyList()
    }
    val c = cat
    Column(Modifier.fillMaxSize()) {
        if (c != null || group) Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton({ if (cat != null) cat = null else group = false }) { Text(tr("‹ Retour"), color = TEAL) }
            Text(tr(c ?: "Arabe"), color = TXT, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        when {
            d == null -> Loader()
            c != null -> ItemsView(itemsOf(c), filter, view, scale, c == "Récemment regardés" && filter <= 1, pick)
            d.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) { Text(tr("Aucun contenu"), color = MUT) }
            group -> if (filter == 0) LazyColumn { arabMap.forEach { (k, l) -> item { Section(k, l.arranged(1).take(60), view, scale, { cat = k }, pick) } } }
                     else ItemsView(arabAll, filter, view, scale, false, pick)
            filter != 0 -> ItemsView(all, filter, view, scale, false, pick)
            else -> LazyColumn {
                if (rec.isNotEmpty()) item { Section("Récemment regardés", rec.take(30), view, scale, { cat = "Récemment regardés" }, pick) }
                if (latest.isNotEmpty()) item { Section("Derniers ajouts", latest.take(30), view, scale, { cat = "Derniers ajouts" }, pick) }
                if (arabAll.isNotEmpty()) item { Section("Arabe", arabAll.arranged(1).take(30), view, scale, { group = true }, pick) }
                normal.forEach { (k, l) -> item { Section(k, if (vod) l.arranged(1).take(60) else l.take(60), view, scale, { cat = k }, pick) } }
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
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(CARD).clickable { play(Play(s, a.candidates(u), t, inf.episodes)) }.padding(horizontal = 14.dp, vertical = 12.dp),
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
            SLabel("Vue par défaut")
            Choice(listOf("0" to "Carrousels", "1" to "Titres seuls"), prefs.get("view", "0")) { prefs.set("view", it) }
            SLabel("Filtre par défaut")
            Choice(listOf("0" to "Par catégorie", "1" to "Derniers ajoutés", "2" to "Meilleures notes", "3" to "Par année", "4" to "Ordre A → Z", "5" to "Plus anciens d’abord"), prefs.get("flt", "0")) { prefs.set("flt", it) }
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
fun userAgent(prefs: Prefs): String = when (prefs.get("ua", "vlc")) {
    "chrome" -> "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
    "exo" -> "ExoPlayerLib/1.3.1"
    else -> "VLC/3.0.20 LibVLC/3.0.20"
}

fun buildPlayer(ctx: Context, ua: String): ExoPlayer {
    val http = DefaultHttpDataSource.Factory().setUserAgent(ua).setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(15000).setReadTimeoutMs(30000)
    val msf = DefaultMediaSourceFactory(DefaultDataSource.Factory(ctx, http)).setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(8))
    return ExoPlayer.Builder(ctx).setMediaSourceFactory(msf).build()
}

@Composable fun PlayerWindow(land: Boolean) {
    val act = LocalContext.current.findActivity()
    DisposableEffect(Unit) {
        val prev = act?.requestedOrientation
        if (land && act != null) act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose { act?.requestedOrientation = prev ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
}

@Composable fun PlayerScreen(p: Play, store: Store, prefs: Prefs, variants: (String) -> List<String>, change: (Play) -> Unit, close: () -> Unit) {
    val ctx = LocalContext.current
    val urls = p.urls
    val url = urls[0]
    val live = url.contains("/live/")
    var err by remember { mutableStateOf("") }
    var idx by remember { mutableIntStateOf(0) }
    var buffering by remember { mutableStateOf(true) }
    val resume = prefs.bool("autoresume", true)
    PlayerWindow(prefs.bool("landscape", true))
    val ex = remember {
        buildPlayer(ctx, userAgent(prefs)).apply {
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
    LaunchedEffect(Unit) { store.addRecent(Recent(p.item, url, p.ep)) }
    LaunchedEffect(Unit) { while (true) { delay(5000); save() } }
    DisposableEffect(Unit) { onDispose { save(); ex.release() } }
    BackHandler(onBack = close)
    var show by remember { mutableStateOf(true) }
    var touch by remember { mutableIntStateOf(0) }
    var resize by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_ZOOM) }
    LaunchedEffect(show, touch) { if (show) { delay(6000); if (ex.isPlaying) show = false } }
    val ep = p.list.indexOfFirst { it.first == p.ep }
    fun jump(k: Int): (() -> Unit)? = p.list.getOrNull(k)?.takeIf { ep >= 0 }?.let { (t, u) -> { change(Play(p.item, variants(u), t, p.list)) } }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView({ PlayerView(it).apply { player = ex; useController = false; keepScreenOn = true } }, Modifier.fillMaxSize()) { it.resizeMode = resize }
        Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { show = !show } })
        if (show && err.isEmpty()) Controls(ex, listOf(p.item.name, p.ep).filter { it.isNotBlank() }.joinToString(" · "), live, jump(ep - 1), jump(ep + 1),
            close, null, null, { resize = nextResize(resize) }, { touch++ }, Modifier.fillMaxSize())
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

@Composable fun ChannelRow(ch: Item, current: Boolean, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (current) SEL else Color.Transparent).clickable(onClick = click).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        AsyncImage(ch.img, ch.name, Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(SURF).padding(4.dp), contentScale = ContentScale.Fit)
        Spacer(Modifier.width(12.dp))
        Text(ch.name, color = if (current) TEAL else TXT, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

// Mode Live : lecture continue, changement de chaîne ou de catégorie sans quitter le direct
@Composable fun LivePlayer(a: Api, store: Store, prefs: Prefs, live: Map<String, List<Item>>, start: Item, home: () -> Unit, close: () -> Unit) {
    var resize by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_ZOOM) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val ts = prefs.get("livefmt", "m3u8") == "ts"
    var cur by remember { mutableStateOf(start) }
    var cat by remember { mutableStateOf(if (live.containsKey(start.cat)) start.cat else (live.keys.firstOrNull() ?: start.cat)) }
    var panel by remember { mutableStateOf(false) }
    var view by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("") }
    var buffering by remember { mutableStateOf(true) }
    var urls by remember { mutableStateOf(a.playUrls(start, ts)) }
    var idx by remember { mutableIntStateOf(0) }
    PlayerWindow(prefs.bool("landscape", true))
    val ex = remember { buildPlayer(ctx, userAgent(prefs)) }
    fun load(i: Int) { idx = i; ex.setMediaItem(MediaItem.fromUri(urls[i])); ex.prepare(); ex.playWhenReady = true }
    fun tune(ch: Item) {
        cur = ch; status = ""; urls = a.playUrls(ch, ts)
        store.bumpLive(ch); store.addRecent(Recent(ch, urls[0], ""))
        load(0)
    }
    DisposableEffect(ex) {
        val l = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) status = ""
                if (state == Player.STATE_ENDED) { status = "Reconnexion…"; scope.launch { delay(1500); load(0) } }
            }
            override fun onPlayerError(e: PlaybackException) {
                if (idx + 1 < urls.size) load(idx + 1)
                else { status = "Reconnexion…"; scope.launch { delay(2500); load(0) } }
            }
        }
        ex.addListener(l)
        onDispose { ex.removeListener(l); ex.release() }
    }
    LaunchedEffect(Unit) { store.bumpLive(start); store.addRecent(Recent(start, urls[0], "")); load(0) }
    BackHandler { if (panel) { if (view == 0) view = 1 else panel = false } else close() }
    fun step(d: Int) {
        val l = live[cur.cat] ?: return
        val k = l.indexOfFirst { it.id == cur.id }
        if (k >= 0) tune(l[(k + d + l.size) % l.size])
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView({ PlayerView(it).apply { player = ex; useController = false; keepScreenOn = true } }, Modifier.fillMaxSize()) { it.resizeMode = resize }
        Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { panel = !panel; view = 0 } })
        if (buffering || status.isNotEmpty()) Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CircularProgressIndicator(color = TEAL)
            if (status.isNotEmpty()) Text(tr(status), color = TXT, fontSize = 12.sp)
        }
        if (panel) Row(Modifier.fillMaxSize()) {
          Column(Modifier.fillMaxHeight().fillMaxWidth(0.4f).background(Color(0xF2090E14)).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Start)).pointerInput(Unit) { detectTapGestures { } }) {
            Row(Modifier.fillMaxWidth().clickable(onClick = home).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Home, null, tint = TEAL)
                Spacer(Modifier.width(10.dp))
                Text(tr("Accueil"), color = TEAL, fontWeight = FontWeight.Bold)
            }
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (view == 0) Text("‹", color = TEAL, fontSize = 30.sp, modifier = Modifier.clickable { view = 1 }.padding(end = 12.dp))
                Text(if (view == 0) cat else tr("Catégories"), color = TXT, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text("✕", color = MUT, fontSize = 18.sp, modifier = Modifier.clickable { panel = false })
            }
            LazyColumn(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (view == 0) items(live[cat] ?: emptyList()) { ch -> ChannelRow(ch, ch.id == cur.id) { tune(ch) } }
                else items(live.keys.toList()) { k ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (k == cat) SEL else Color.Transparent).clickable { cat = k; view = 0 }.padding(14.dp),
                        Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text(k, color = if (k == cat) TEAL else TXT, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text("${live[k]?.size ?: 0}", color = MUT, fontSize = 11.sp)
                    }
                }
            }
        }
          Box(Modifier.weight(1f).fillMaxHeight().pointerInput(Unit) { detectTapGestures { panel = false } }) {
              Controls(ex, cur.name, true, { step(-1) }, { step(1) }, close, home, { view = if (view == 0) 1 else 0 }, { resize = nextResize(resize) }, {}, Modifier.fillMaxSize())
          }
        }
    }
}

fun nextResize(m: Int) = when (m) {
    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    else -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
}

fun clock(ms: Long): String { val t = ms / 1000; return "%d:%02d:%02d".format(t / 3600, t / 60 % 60, t % 60) }

@Composable fun Ctl(ic: ImageVector, desc: String, on: Boolean = true, click: () -> Unit) {
    IconButton(click, enabled = on) { Icon(ic, desc, tint = if (on) TXT else MUT, modifier = Modifier.size(30.dp)) }
}

// Contrôleur commun au direct, aux films et aux séries
@Composable fun Controls(ex: ExoPlayer, title: String, live: Boolean, prev: (() -> Unit)?, next: (() -> Unit)?, back: () -> Unit,
                         home: (() -> Unit)?, list: (() -> Unit)?, aspect: () -> Unit, touched: () -> Unit, modifier: Modifier) {
    var playing by remember { mutableStateOf(ex.playWhenReady) }
    var pos by remember { mutableLongStateOf(ex.currentPosition) }
    var dur by remember { mutableLongStateOf(0L) }
    var drag by remember { mutableStateOf<Float?>(null) }
    var tracks by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(ex) { while (true) { playing = ex.playWhenReady; pos = ex.currentPosition; dur = ex.duration.coerceAtLeast(0L); delay(500) } }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val item = ex.currentMediaItem
        if (uri != null && item != null) {
            val vtt = uri.toString().endsWith(".vtt", true)
            val sub = MediaItem.SubtitleConfiguration.Builder(uri).setMimeType(if (vtt) MimeTypes.TEXT_VTT else MimeTypes.APPLICATION_SUBRIP)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT).setLabel("Fichier importé").build()
            val at = ex.currentPosition
            ex.trackSelectionParameters = ex.trackSelectionParameters.buildUpon().clearOverridesOfType(C.TRACK_TYPE_TEXT).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false).build()
            ex.setMediaItem(item.buildUpon().setSubtitleConfigurations(listOf(sub)).build(), at); ex.prepare()
        }
    }
    Box(modifier.background(Color(0x66000000)).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End)).padding(8.dp)) {
        Row(Modifier.align(Alignment.TopStart).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Ctl(Icons.Rounded.ArrowBack, tr("Retour"), click = back)
            Text(title, color = TXT, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (home != null) Ctl(Icons.Rounded.Home, tr("Accueil"), click = home)
            if (list != null) Ctl(Icons.Rounded.List, tr("Catégories"), click = list)
        }
        Row(Modifier.align(Alignment.Center), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            if (!live || prev != null) Ctl(Icons.Rounded.SkipPrevious, "Précédent", prev != null) { prev?.invoke() }
            if (!live) Ctl(Icons.Rounded.Replay10, "-10 s") { ex.seekTo((ex.currentPosition - 10000).coerceAtLeast(0)); touched() }
            Ctl(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Lecture / pause") {
                if (ex.playWhenReady) ex.pause() else { if (live) ex.seekToDefaultPosition(); ex.play() }
                playing = ex.playWhenReady; touched()
            }
            if (!live) Ctl(Icons.Rounded.Forward10, "+10 s") { ex.seekTo(ex.currentPosition + 10000); touched() }
            if (!live || next != null) Ctl(Icons.Rounded.SkipNext, "Suivant", next != null) { next?.invoke() }
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            if (!live && dur > 0) {
                Slider(drag ?: (pos.toFloat() / dur).coerceIn(0f, 1f), { drag = it; touched() },
                    onValueChangeFinished = { drag?.let { ex.seekTo((it * dur).toLong()) }; drag = null })
                Text("${clock(pos)} / ${clock(dur)}", color = TXT, fontSize = 11.sp)
            }
            Row(Modifier.fillMaxWidth(), Arrangement.End) {
                Ctl(Icons.Rounded.Audiotrack, tr("Audio")) { tracks = C.TRACK_TYPE_AUDIO; touched() }
                Ctl(Icons.Rounded.Subtitles, tr("Sous-titres")) { tracks = C.TRACK_TYPE_TEXT; touched() }
                Ctl(Icons.Rounded.AspectRatio, "Format") { aspect(); touched() }
            }
        }
    }
    tracks?.let { type ->
        val text = type == C.TRACK_TYPE_TEXT
        fun apply(off: Boolean, o: TrackSelectionOverride?) {
            val b = ex.trackSelectionParameters.buildUpon().clearOverridesOfType(type).setTrackTypeDisabled(type, off)
            if (o != null) b.addOverride(o)
            ex.trackSelectionParameters = b.build(); tracks = null
        }
        val groups = ex.currentTracks.groups.filter { it.type == type }
        AlertDialog(onDismissRequest = { tracks = null }, title = { Text(tr(if (text) "Sous-titres" else "Audio")) },
            confirmButton = { TextButton({ tracks = null }) { Text(tr("Fermer")) } },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (text) TextButton({ apply(true, null) }) { Text(tr("Désactivés")) }
                    if (groups.isEmpty()) Text(tr("Aucune piste disponible"), color = MUT)
                    groups.forEach { g ->
                        for (k in 0 until g.length) if (g.isTrackSupported(k)) {
                            val f = g.getTrackFormat(k)
                            val name = f.label ?: f.language?.let { java.util.Locale.forLanguageTag(it).displayLanguage } ?: "Piste ${k + 1}"
                            TextButton({ apply(false, TrackSelectionOverride(g.mediaTrackGroup, k)) }) { Text((if (g.isTrackSelected(k)) "✓ " else "") + name) }
                        }
                    }
                    if (text && !live) TextButton({ tracks = null; pick.launch(arrayOf("*/*")) }) { Text(tr("Importer un fichier .srt / .vtt")) }
                }
            })
    }
}
