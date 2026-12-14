package com.fahrii.musicapp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.compose.rememberAsyncImagePainter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Dekorasi musiman (salju, daun, dll.) yang diatur dari file seasonal.json di GitHub.
 * Ganti isi file itu untuk menyalakan/mematikan atau mengganti tema TANPA update aplikasi.
 */
data class SeasonalConfig(
    val enabled: Boolean = false,
    val from: LocalDate? = null,
    val to: LocalDate? = null,
    val particleCount: Int = 45,
    val particleSpeed: Float = 1f,
    /** Kosong = kristal salju digambar sendiri. Isi URL PNG untuk tema lain (daun, bunga, dll.). */
    val particleImageUrl: String? = null,
    val particleColor: Color = Color.White,
    /** Tumpukan di atas mini player (selebar bar, ujungnya menipis). */
    val pileEnabled: Boolean = true,
    val pileImageUrl: String? = null,
    val pileColor: Color = Color(0xFFE8F7FF),
    /** Tumpukan di bawah navbar, ujung ke ujung layar. */
    val bottomEnabled: Boolean = true,
    val bottomImageUrl: String? = null,
    val bottomBackColor: Color = Color(0xFFBFE6F7)
) {
    fun isActive(today: LocalDate = LocalDate.now()): Boolean {
        if (!enabled) return false
        if (from != null && today.isBefore(from)) return false
        if (to != null && today.isAfter(to)) return false
        return true
    }
}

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
            from = o.optString("from").takeIf { it.isNotBlank() }?.let(LocalDate::parse),
            to = o.optString("to").takeIf { it.isNotBlank() }?.let(LocalDate::parse),
            particleCount = (p?.optInt("count", 45) ?: 45).coerceIn(0, 120),
            particleSpeed = (p?.optDouble("speed", 1.0) ?: 1.0).toFloat().coerceIn(0.2f, 3f),
            particleImageUrl = p?.optString("imageUrl")?.takeIf { it.isNotBlank() },
            particleColor = parseColor(p?.optString("color"), Color.White),
            pileEnabled = pile?.optBoolean("enabled", true) ?: true,
            pileImageUrl = pile?.optString("imageUrl")?.takeIf { it.isNotBlank() },
            pileColor = parseColor(pile?.optString("color"), Color(0xFFE8F7FF)),
            bottomEnabled = pile?.optBoolean("bottomEnabled", true) ?: true,
            bottomImageUrl = pile?.optString("bottomImageUrl")?.takeIf { it.isNotBlank() },
            bottomBackColor = parseColor(pile?.optString("bottomBackColor"), Color(0xFFBFE6F7))
        )
    }.getOrNull()

    private fun parseColor(hex: String?, fallback: Color): Color =
        if (hex.isNullOrBlank()) fallback
        else runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)
}

class SeasonalViewModel : ViewModel() {
    private val _config = MutableStateFlow<SeasonalConfig?>(null)
    val config: StateFlow<SeasonalConfig?> = _config.asStateFlow()

    init {
        viewModelScope.launch { _config.value = SeasonalRepository.fetch() }
    }
}

/**
 * Pasang di dalam Box layar penuh (AppRoot), setelah bottom bar.
 * [barHeightPx] = tinggi bottom bar; tumpukan atas diletakkan di tepi atasnya.
 */
@Composable
fun SeasonalDecor(
    showPile: Boolean,
    barHeightPx: Int,
    modifier: Modifier = Modifier,
    viewModel: SeasonalViewModel = viewModel()
) {
    val config by viewModel.config.collectAsState()
    val c = config ?: return
    if (!c.isActive()) return

    val barHeight = with(LocalDensity.current) { barHeightPx.toDp() }
    Box(modifier.fillMaxSize()) {
        if (c.particleCount > 0) FallingParticles(c)
        if (showPile && c.pileEnabled) {
            // Selebar bar (margin samping 12dp seperti SideMargin di SonoraBottomBar), ujung menipis
            SnowPile(
                imageUrl = c.pileImageUrl,
                color = c.pileColor,
                backColor = null,
                height = 18.dp,
                taper = true,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 12.dp, end = 12.dp, bottom = (barHeight - 4.dp).coerceAtLeast(0.dp))
            )
        }
        if (showPile && c.bottomEnabled) {
            // Ujung ke ujung layar, di bawah navbar
            SnowPile(
                imageUrl = c.bottomImageUrl,
                color = c.pileColor,
                backColor = c.bottomBackColor,
                height = 22.dp,
                taper = false,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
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
    val painter = if (c.particleImageUrl != null) rememberAsyncImagePainter(c.particleImageUrl) else null

    // Canvas tidak menangkap sentuhan, jadi layar di bawahnya tetap bisa disentuh
    Canvas(Modifier.fillMaxSize()) {
        val sec = ((time / 1e9) % 100000.0).toFloat()
        particles.forEach { p ->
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
                drawFlake(Offset(x, y), r, p.phase + sec * p.spin, c.particleColor, p.alpha)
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

@Composable
private fun SnowPile(
    imageUrl: String?,
    color: Color,
    backColor: Color?,
    height: Dp,
    taper: Boolean,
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
            drawPath(wavePath(size.width, size.height, k * 0.8f, 2.2f, taper), backColor)
        }
        drawPath(wavePath(size.width, size.height * 0.8f, k, 0f, taper).also {
            it.translate(Offset(0f, size.height * 0.2f))
        }, color)
    }
}
