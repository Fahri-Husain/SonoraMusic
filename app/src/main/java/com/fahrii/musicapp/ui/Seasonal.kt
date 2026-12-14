package com.fahrii.musicapp.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.compose.rememberAsyncImagePainter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.time.LocalDate
import java.time.MonthDay
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Dekorasi musiman (salju, daun, dll.) yang diatur dari file seasonal.json di GitHub.
 * Ganti isi file itu untuk menyalakan/mematikan atau mengganti tema TANPA update aplikasi.
 */
enum class SeasonalTheme { SNOW, AUTUMN, SUMMER, EID, LUNAR }

data class SeasonalSlot(val theme: SeasonalTheme, val from: String, val to: String) {
    fun matches(today: LocalDate): Boolean = runCatching {
        if (from.length == 5 && to.length == 5) {
            val day = MonthDay.from(today)
            val start = MonthDay.parse("--$from")
            val end = MonthDay.parse("--$to")
            if (start <= end) day >= start && day <= end else day >= start || day <= end
        } else {
            !today.isBefore(LocalDate.parse(from)) && !today.isAfter(LocalDate.parse(to))
        }
    }.getOrDefault(false)
}

data class SeasonalConfig(
    val enabled: Boolean = false,
    val schedule: List<SeasonalSlot>? = null,
    val theme: SeasonalTheme = SeasonalTheme.SNOW,
    val from: LocalDate? = null,
    val to: LocalDate? = null,
    val particleCount: Int = 45,
    val particleSpeed: Float = 1f,
    /** Kosong = kristal salju digambar sendiri. Isi URL PNG untuk tema lain (daun, bunga, dll.). */
    val particleImageUrl: String? = null,
    val particleColor: Color? = null,
    /** Tumpukan di atas mini player (selebar bar, ujungnya menipis). */
    val pileEnabled: Boolean = true,
    val pileImageUrl: String? = null,
    val pileColor: Color? = null,
    /** Tumpukan di bawah navbar, ujung ke ujung layar. */
    val bottomEnabled: Boolean = true,
    val bottomImageUrl: String? = null,
    val bottomBackColor: Color? = null
) {
    fun resolve(today: LocalDate): SeasonalConfig? {
        if (!enabled) return null
        if (schedule != null) {
            return schedule.firstOrNull { it.matches(today) }?.let { copy(theme = it.theme) }
        }
        if (from != null && today.isBefore(from)) return null
        if (to != null && today.isAfter(to)) return null
        return this
    }
}

private const val REFRESH_INTERVAL_MS = 60_000L

object SeasonalRepository {
    private const val URL =
        "https://raw.githubusercontent.com/Fahri-Husain/SonoraMusic/main/seasonal.json"

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    /** Null kalau gagal koneksi atau isi file salah: dekorasi tidak muncul, aplikasi tetap normal. */
    suspend fun fetch(): SeasonalConfig? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(URL).header("User-Agent", "SonoraMusic").build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                parse(response.body?.string().orEmpty())
            }
        }.getOrNull()
    }

    private fun parse(text: String): SeasonalConfig? = runCatching {
        val o = JSONObject(text)
        val p = o.optJSONObject("particles")
        val pile = o.optJSONObject("pile")
        SeasonalConfig(
            enabled = o.optBoolean("enabled", false),
            theme = parseTheme(o.optString("theme")),
            schedule = o.optJSONArray("schedule")?.let { list ->
                (0 until list.length()).mapNotNull { index ->
                    list.optJSONObject(index)?.let { item ->
                        SeasonalSlot(
                            theme = parseTheme(item.optString("theme")),
                            from = item.optString("from").trim(),
                            to = item.optString("to").trim()
                        )
                    }
                }
            },
            from = o.optString("from").takeIf { it.isNotBlank() }?.let(LocalDate::parse),
            to = o.optString("to").takeIf { it.isNotBlank() }?.let(LocalDate::parse),
            particleCount = (p?.optInt("count", 45) ?: 45).coerceIn(0, 120),
            particleSpeed = (p?.optDouble("speed", 1.0) ?: 1.0).toFloat().coerceIn(0.2f, 3f),
            particleImageUrl = p?.optString("imageUrl")?.takeIf { it.isNotBlank() },
            particleColor = parseColor(p?.optString("color")),
            pileEnabled = pile?.optBoolean("enabled", true) ?: true,
            pileImageUrl = pile?.optString("imageUrl")?.takeIf { it.isNotBlank() },
            pileColor = parseColor(pile?.optString("color")),
            bottomEnabled = pile?.optBoolean("bottomEnabled", true) ?: true,
            bottomImageUrl = pile?.optString("bottomImageUrl")?.takeIf { it.isNotBlank() },
            bottomBackColor = parseColor(pile?.optString("bottomBackColor"))
        )
    }.getOrNull()

    private fun parseTheme(name: String): SeasonalTheme = when (name.trim().lowercase()) {
        "gugur" -> SeasonalTheme.AUTUMN
        "panas" -> SeasonalTheme.SUMMER
        "lebaran" -> SeasonalTheme.EID
        "imlek" -> SeasonalTheme.LUNAR
        else -> SeasonalTheme.SNOW
    }

    private fun parseColor(hex: String?): Color? =
        if (hex.isNullOrBlank()) null
        else runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()
}

class SeasonalViewModel : ViewModel() {
    private val _config = MutableStateFlow<SeasonalConfig?>(null)
    val config: StateFlow<SeasonalConfig?> = _config.asStateFlow()

    private var source: SeasonalConfig? = null

    suspend fun refresh() {
        SeasonalRepository.fetch()?.let { source = it }
        _config.value = source?.resolve(LocalDate.now())
    }
}

/**
 * Pasang di dalam Box layar penuh (AppRoot), setelah bottom bar.
 * Partikel jatuh diatur [showParticles], salju di bawah navbar diatur [showPile].
 * Salju di atas mini player digambar oleh [SeasonalMiniCap].
 */
@Composable
fun SeasonalDecor(
    showParticles: Boolean,
    showPile: Boolean,
    modifier: Modifier = Modifier,
    viewModel: SeasonalViewModel = viewModel()
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, viewModel) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                viewModel.refresh()
                delay(REFRESH_INTERVAL_MS)
            }
        }
    }

    val config by viewModel.config.collectAsState()
    val c = config ?: return

    Box(modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = showParticles && c.particleCount > 0,
            enter = fadeIn(tween(250)),
            exit = fadeOut(tween(250))
        ) {
            FallingParticles(c)
        }
        AnimatedVisibility(
            visible = showPile && c.bottomEnabled,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(150))
        ) {
            DecorPile(c)
        }
    }
}

/**
 * Salju di tepi atas kaca MiniPlayer. Dipasang di dalam Box milik MiniPlayer supaya selalu
 * ikut posisi, lebar, dan kemunculannya. [glassInset] = jarak kaca dari tepi Box.
 */
@Composable
fun SeasonalMiniCap(
    glassInset: PaddingValues,
    modifier: Modifier = Modifier,
    viewModel: SeasonalViewModel = viewModel()
) {
    val config by viewModel.config.collectAsState()
    val c = config ?: return
    if (!c.pileEnabled) return

    val direction = LocalLayoutDirection.current
    DecorCap(
        config = c,
        modifier = modifier.padding(
            start = glassInset.calculateStartPadding(direction) - CapMargin,
            end = glassInset.calculateEndPadding(direction) - CapMargin,
            top = glassInset.calculateTopPadding() - CapCardTop
        )
    )
}

private class Particle {
    val x = Random.nextFloat()
    val offset = Random.nextFloat()
    val radius = 3.5f + Random.nextFloat() * 4.5f      // dp
    val speed = 0.6f + Random.nextFloat() * 0.8f
    val freq = 0.8f + Random.nextFloat() * 1.2f
    val phase = Random.nextFloat() * 6.28f
    val spin = (Random.nextFloat() - 0.5f) * 1.2f       // rad/detik
    val alpha = 0.6f + Random.nextFloat() * 0.4f
}

/** Kristal salju 6 sisi. Kecil = 3 garis lurus, besar = ditambah cabang di tiap lengan. */
private fun DrawScope.drawFlake(center: Offset, r: Float, rot: Float, color: Color, alpha: Float) {
    val stroke = (r * 0.16f).coerceAtLeast(1.2f)
    val col = color.copy(alpha = alpha)
    val branches = r > 6.dp.toPx()
    for (i in 0 until 3) {
        val a = rot + i * (PI.toFloat() / 3f)
        val dx = cos(a)
        val dy = sin(a)
        drawLine(
            col,
            Offset(center.x - dx * r, center.y - dy * r),
            Offset(center.x + dx * r, center.y + dy * r),
            stroke, StrokeCap.Round
        )
    }
    if (branches) {
        for (i in 0 until 6) {
            val a = rot + i * (PI.toFloat() / 3f)
            val bx = center.x + cos(a) * r * 0.58f
            val by = center.y + sin(a) * r * 0.58f
            for (sgn in intArrayOf(-1, 1)) {
                val ba = a + sgn * (PI.toFloat() / 4f)
                drawLine(
                    col,
                    Offset(bx, by),
                    Offset(bx + cos(ba) * r * 0.34f, by + sin(ba) * r * 0.34f),
                    stroke * 0.8f, StrokeCap.Round
                )
            }
        }
    }
}

@Composable
private fun FallingParticles(c: SeasonalConfig) {
    val particles = remember(c.particleCount) { List(c.particleCount) { Particle() } }
    var time by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) withFrameNanos { time = it }
    }
    val colors = remember(c.theme, c.particleColor) {
        c.particleColor?.let { listOf(it) } ?: themeColors(c.theme)
    }
    val painter = if (c.particleImageUrl != null) rememberAsyncImagePainter(c.particleImageUrl) else null

    // Canvas tidak menangkap sentuhan, jadi layar di bawahnya tetap bisa disentuh
    Canvas(Modifier.fillMaxSize()) {
        val sec = ((time / 1e9) % 100000.0).toFloat()
        particles.forEachIndexed { index, p ->
            val r = p.radius.dp.toPx()
            val progress = (p.offset + sec * p.speed * c.particleSpeed * 0.06f) % 1f
            val y = progress * (size.height + 4 * r) - 2 * r
            val x = p.x * size.width + sin(sec * p.freq + p.phase) * 14.dp.toPx()
            if (painter != null) {
                val s = r * 2.5f
                translate(x - s / 2, y - s / 2) {
                    with(painter) { draw(Size(s, s), alpha = p.alpha) }
                }
            } else {
                val color = colors[index % colors.size]
                val rotation = p.phase + sec * p.spin
                when (c.theme) {
                    SeasonalTheme.SNOW -> drawFlake(Offset(x, y), r, rotation, color, p.alpha)
                    SeasonalTheme.AUTUMN -> drawLeaf(Offset(x, y), r * 1.3f, rotation, color, p.alpha)
                    SeasonalTheme.SUMMER -> drawPetal(Offset(x, y), r, rotation, color, p.alpha)
                    SeasonalTheme.EID ->
                        if (index % 3 == 0) drawCrescent(Offset(x, y), r * 1.2f, color, p.alpha)
                        else drawStar(Offset(x, y), r, rotation, color, p.alpha)
                    SeasonalTheme.LUNAR ->
                        if (index % 3 == 0) drawCoin(Offset(x, y), r, color = Color(0xFFF2B72E), alpha = p.alpha)
                        else drawFlower(Offset(x, y), r, color.copy(alpha = p.alpha))
                }
            }
        }
    }
}

/** Bukit salju bergelombang. [taper] = tinggi mengecil ke 0 di kedua ujung. */
private fun wavePath(w: Float, h: Float, k: Float, phase: Float, taper: Boolean): Path = Path().apply {
    moveTo(0f, h)
    var x = 0f
    while (x <= w) {
        val env = if (taper) sin(PI.toFloat() * x / w).coerceAtLeast(0f).pow(0.6f) else 1f
        val wave = 0.55f + sin(x * k + phase) * 0.25f + sin(x * k * 2.3f + phase + 1f) * 0.2f
        lineTo(x, h - h * wave * env)
        x += 4f
    }
    lineTo(w, h)
    close()
}

/** Jarak kartu dari tepi kanvas (ruang untuk salju yang sedikit menonjol keluar). */
private val CapMargin = 3.dp
private val CapHeight = 33.dp
/** Posisi tepi atas kartu (kaca MiniPlayer) di dalam kanvas, dihitung dari atas kanvas. */
private val CapCardTop = 5.dp

private class OutlinePt(val x: Float, val y: Float, val nx: Float, val ny: Float)

/**
 * Titik di garis tepi atas kartu (sisi kiri naik, sudut membulat, sisi atas, sudut kanan, sisi kanan turun)
 * pada jarak [s] dari ujung kiri-bawah, lengkap dengan arah normal ke luar.
 */
private fun outlineAt(s: Float, l: Float, rt: Float, top: Float, r: Float, d: Float, t: Float): OutlinePt {
    val arc = (PI * r / 2).toFloat()
    return when {
        s <= d -> OutlinePt(l, top + r + d - s, -1f, 0f)
        s <= d + arc -> {
            val phi = (PI + (s - d) / r).toFloat()
            OutlinePt(l + r + r * cos(phi), top + r + r * sin(phi), cos(phi), sin(phi))
        }
        s <= d + arc + t -> OutlinePt(l + r + (s - d - arc), top, 0f, -1f)
        s <= d + 2 * arc + t -> {
            val phi = (3 * PI / 2 + (s - d - arc - t) / r).toFloat()
            OutlinePt(rt - r + r * cos(phi), top + r + r * sin(phi), cos(phi), sin(phi))
        }
        else -> OutlinePt(rt, top + r + (s - d - 2 * arc - t), 1f, 0f)
    }
}

/**
 * Salju yang menumpuk di tepi atas kartu MiniPlayer: tipis dan tak seragam, mengikuti lengkung sudut kartu,
 * dengan beberapa tetesan pendek dan ujung membulat yang sedikit turun di sisi kartu.
 */
@Composable
private fun SnowCap(imageUrl: String?, color: Color, modifier: Modifier = Modifier) {
    if (imageUrl != null) {
        Box(modifier.fillMaxWidth().height(CapHeight)) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(align = Alignment.Bottom, unbounded = true)
            )
        }
        return
    }
    Canvas(modifier.fillMaxWidth().height(CapHeight)) {
        val dp = 1.dp.toPx()
        val l = CapMargin.toPx()
        val rt = size.width - l
        val top = CapCardTop.toPx()
        val r = 16f * dp
        val d = 10f * dp                                   // panjang salju yang turun di sisi kartu
        val arc = (PI * r / 2).toFloat()
        val t = (rt - l) - 2 * r                           // panjang sisi atas yang lurus
        val total = 2 * d + 2 * arc + t
        val endLen = 9f * dp
        val topStart = d + arc

        fun envelope(s: Float): Float {
            val u = (minOf(s, total - s) / endLen).coerceIn(0f, 1f)
            return sqrt(1f - (1f - u) * (1f - u))
        }
        fun drip(s: Float, f: Float, depth: Float, half: Float): Float {
            val c = topStart + t * f
            return depth * dp * exp(-((s - c) / (half * dp)).pow(2))
        }
        fun outer(s: Float) = envelope(s) *
                (2f * dp + 0.8f * dp * sin(s / (17f * dp)) + 0.5f * dp * sin(s / (7f * dp) + 1f))
        fun inner(s: Float) = envelope(s) *
                (4f * dp + 1.2f * dp * sin(s / (13f * dp) + 2f) +
                        drip(s, 0.18f, 5f, 5f) + drip(s, 0.47f, 3.5f, 4f) + drip(s, 0.76f, 7f, 6f))

        val path = Path()
        var s = 0f
        var first = true
        while (s <= total) {
            val p = outlineAt(s, l, rt, top, r, d, t)
            val o = outer(s)
            if (first) { path.moveTo(p.x + p.nx * o, p.y + p.ny * o); first = false }
            else path.lineTo(p.x + p.nx * o, p.y + p.ny * o)
            s += 2f
        }
        s = total
        while (s >= 0f) {
            val p = outlineAt(s, l, rt, top, r, d, t)
            val i = inner(s)
            path.lineTo(p.x - p.nx * i, p.y - p.ny * i)
            s -= 2f
        }
        path.close()
        drawPath(path, color)
    }
}

@Composable
private fun SnowPile(
    imageUrl: String?,
    color: Color,
    backColor: Color?,
    height: Dp,
    modifier: Modifier = Modifier
) {
    if (imageUrl != null) {
        AsyncImage(
            model = imageUrl,
            contentDescription = null,
            contentScale = ContentScale.FillWidth,
            modifier = modifier.fillMaxWidth()
        )
        return
    }
    Canvas(modifier.fillMaxWidth().height(height)) {
        val k = (2 * PI / 90.dp.toPx()).toFloat()
        if (backColor != null) {
            drawPath(wavePath(size.width, size.height, k * 0.8f, 2.2f, false), backColor)
        }
        drawPath(wavePath(size.width, size.height * 0.8f, k, 0f, false).also {
            it.translate(Offset(0f, size.height * 0.2f))
        }, color)
    }
}

private fun themeColors(theme: SeasonalTheme): List<Color> = when (theme) {
    SeasonalTheme.SNOW -> listOf(Color.White)
    SeasonalTheme.AUTUMN -> listOf(Color(0xFFE8862B), Color(0xFFC4481F), Color(0xFFE5B53A), Color(0xFF9A5A2C))
    SeasonalTheme.SUMMER -> listOf(Color(0xFFFF8FB1), Color(0xFFFFD166), Color(0xFFFF7A6B), Color(0xFFFFF1F5))
    SeasonalTheme.EID -> listOf(Color(0xFFF2C14E), Color(0xFFFFE29A), Color(0xFF7BC67E))
    SeasonalTheme.LUNAR -> listOf(Color(0xFFE5383B), Color(0xFFFF8FA3), Color(0xFFC1121F))
}

private fun DrawScope.drawLeaf(center: Offset, r: Float, rot: Float, color: Color, alpha: Float) {
    rotate(degrees = rot * 180f / PI.toFloat(), pivot = center) {
        val leaf = Path().apply {
            moveTo(center.x, center.y - r)
            quadraticBezierTo(center.x + r, center.y - r * 0.2f, center.x, center.y + r)
            quadraticBezierTo(center.x - r, center.y - r * 0.2f, center.x, center.y - r)
            close()
        }
        drawPath(leaf, color.copy(alpha = alpha))
        drawLine(
            Color(0xFF6B3A1A).copy(alpha = alpha * 0.7f),
            Offset(center.x, center.y - r * 0.6f),
            Offset(center.x, center.y + r * 1.3f),
            (r * 0.12f).coerceAtLeast(1f),
            StrokeCap.Round
        )
    }
}

private fun DrawScope.drawPetal(center: Offset, r: Float, rot: Float, color: Color, alpha: Float) {
    rotate(degrees = rot * 180f / PI.toFloat(), pivot = center) {
        drawOval(
            color = color.copy(alpha = alpha),
            topLeft = Offset(center.x - r * 0.55f, center.y - r),
            size = Size(r * 1.1f, r * 2f)
        )
    }
}

private fun DrawScope.drawFlower(center: Offset, r: Float, color: Color) {
    for (i in 0 until 5) {
        val a = i * (2f * PI.toFloat() / 5f)
        drawCircle(color, r * 0.52f, Offset(center.x + cos(a) * r * 0.6f, center.y + sin(a) * r * 0.6f))
    }
    drawCircle(Color(0xFFF59E0B), r * 0.38f, center)
}

private fun DrawScope.drawOrnament(theme: SeasonalTheme, index: Int, center: Offset, r: Float) {
    val colors = themeColors(theme)
    val color = colors[index % colors.size]
    when (theme) {
        SeasonalTheme.AUTUMN -> drawLeaf(center, r, 1.2f + index * 1.9f, color, 1f)
        SeasonalTheme.SUMMER -> drawFlower(center, r * 0.75f, color)
        SeasonalTheme.EID ->
            if (index % 3 == 1) drawCrescent(center, r * 0.8f, Color(0xFFF2C14E), 1f)
            else drawKetupat(center, r * 0.9f)
        SeasonalTheme.LUNAR ->
            if (index % 3 == 1) drawCoin(center, r * 0.7f, Color(0xFFF2B72E), 1f)
            else drawLantern(center, r)
        SeasonalTheme.SNOW -> Unit
    }
}

private fun DrawScope.drawStar(center: Offset, r: Float, rot: Float, color: Color, alpha: Float) {
    val star = Path()
    for (i in 0 until 10) {
        val radius = if (i % 2 == 0) r else r * 0.45f
        val a = rot + i * (PI.toFloat() / 5f)
        val x = center.x + cos(a) * radius
        val y = center.y + sin(a) * radius
        if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
    }
    star.close()
    drawPath(star, color.copy(alpha = alpha))
}

private fun DrawScope.drawCrescent(center: Offset, r: Float, color: Color, alpha: Float) {
    val full = Path().apply { addOval(Rect(center, r)) }
    val bite = Path().apply { addOval(Rect(Offset(center.x + r * 0.5f, center.y - r * 0.25f), r * 0.85f)) }
    val moon = Path().apply { op(full, bite, PathOperation.Difference) }
    drawPath(moon, color.copy(alpha = alpha))
}

private fun DrawScope.drawKetupat(center: Offset, r: Float) {
    val body = Path().apply {
        moveTo(center.x, center.y - r)
        lineTo(center.x + r, center.y)
        lineTo(center.x, center.y + r)
        lineTo(center.x - r, center.y)
        close()
    }
    drawPath(body, Color(0xFF8BBF3F))
    val weave = Color(0xFFE6F08A)
    val half = r / 2
    val stroke = (r * 0.14f).coerceAtLeast(1f)
    drawLine(weave, Offset(center.x - half, center.y - half), Offset(center.x + half, center.y + half), stroke)
    drawLine(weave, Offset(center.x - half, center.y + half), Offset(center.x + half, center.y - half), stroke)
    drawLine(weave, Offset(center.x, center.y + r), Offset(center.x - half, center.y + r * 1.6f), stroke, StrokeCap.Round)
    drawLine(weave, Offset(center.x, center.y + r), Offset(center.x + half, center.y + r * 1.6f), stroke, StrokeCap.Round)
}

private fun DrawScope.drawLantern(center: Offset, r: Float) {
    val gold = Color(0xFFF2B72E)
    drawOval(Color(0xFFD62828), Offset(center.x - r, center.y - r * 0.8f), Size(r * 2f, r * 1.6f))
    drawRect(gold, Offset(center.x - r * 0.5f, center.y - r), Size(r, r * 0.3f))
    drawRect(gold, Offset(center.x - r * 0.5f, center.y + r * 0.7f), Size(r, r * 0.3f))
    drawLine(gold, Offset(center.x, center.y + r), Offset(center.x, center.y + r * 1.6f), (r * 0.18f).coerceAtLeast(1f), StrokeCap.Round)
}

private fun DrawScope.drawCoin(center: Offset, r: Float, color: Color, alpha: Float) {
    drawCircle(color.copy(alpha = alpha), r, center)
    drawRect(
        Color(0xFF9A6A00).copy(alpha = alpha),
        Offset(center.x - r * 0.3f, center.y - r * 0.3f),
        Size(r * 0.6f, r * 0.6f)
    )
}

private val CapSpots = listOf(0.07f, 0.12f, 0.17f, 0.43f, 0.48f, 0.74f, 0.81f, 0.86f, 0.93f)

@Composable
private fun DecorCap(config: SeasonalConfig, modifier: Modifier = Modifier) {
    if (config.theme == SeasonalTheme.SNOW || config.pileImageUrl != null) {
        SnowCap(
            imageUrl = config.pileImageUrl,
            color = config.pileColor ?: Color(0xFFE8F7FF),
            modifier = modifier
        )
        return
    }
    Canvas(modifier.fillMaxWidth().height(CapHeight)) {
        val margin = CapMargin.toPx()
        val top = CapCardTop.toPx()
        val width = size.width - 2 * margin
        CapSpots.forEachIndexed { index, spot ->
            val r = (6 + index % 3).dp.toPx()
            val y = top - (index % 2).dp.toPx()
            drawOrnament(config.theme, index, Offset(margin + width * spot, y), r)
        }
    }
}

@Composable
private fun DecorPile(config: SeasonalConfig) {
    val front = config.pileColor ?: when (config.theme) {
        SeasonalTheme.SNOW -> Color(0xFFE8F7FF)
        SeasonalTheme.AUTUMN -> Color(0xFFB8621F)
        SeasonalTheme.SUMMER -> Color(0xFF6FBF5E)
        SeasonalTheme.EID -> Color(0xFF2E8B57)
        SeasonalTheme.LUNAR -> Color(0xFFB3141D)
    }
    val back = config.bottomBackColor ?: when (config.theme) {
        SeasonalTheme.SNOW -> Color(0xFFBFE6F7)
        SeasonalTheme.AUTUMN -> Color(0xFF7A3F1D)
        SeasonalTheme.SUMMER -> Color(0xFF3E8E4A)
        SeasonalTheme.EID -> Color(0xFF1D5C3A)
        SeasonalTheme.LUNAR -> Color(0xFFE0A526)
    }
    Box(Modifier.fillMaxWidth()) {
        SnowPile(
            imageUrl = config.bottomImageUrl,
            color = front,
            backColor = back,
            height = 22.dp
        )
        if (config.theme != SeasonalTheme.SNOW && config.bottomImageUrl == null) {
            Canvas(Modifier.matchParentSize()) {
                val step = 18.dp.toPx()
                var x = step / 2
                var index = 0
                while (x < size.width) {
                    val y = size.height * 0.55f + sin(index * 2.1f) * 4.dp.toPx()
                    drawOrnament(config.theme, index, Offset(x, y), 7.dp.toPx())
                    x += step
                    index++
                }
            }
        }
    }
}