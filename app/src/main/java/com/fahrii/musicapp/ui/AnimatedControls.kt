package com.fahrii.musicapp.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer

/** Skala saat ditekan: kartu/ubin, baris selebar layar, dan tombol kecil. */
internal const val PRESS_SCALE_CARD = 0.96f
internal const val PRESS_SCALE_ROW = 0.98f
internal const val PRESS_SCALE_BUTTON = 0.88f

/**
 * Pengganti `.clickable` yang juga mengecilkan elemen sedikit selagi ditekan lalu memantul kembali.
 *
 * Taruh di AWAL rantai modifier (sebelum background/border/padding), karena yang diskalakan hanya
 * bagian yang digambar setelahnya. [shape] dipakai untuk memotong elemen dan ripple-nya, jadi
 * `.clip(shape)` yang tadinya terpisah tidak perlu dipasang lagi. Pembatalan tekan (mis. karena
 * baris digeser) ditangani oleh `clickable` sendiri lewat interactionSource.
 */
internal fun Modifier.pressClickable(
    enabled: Boolean = true,
    shape: Shape = RectangleShape,
    pressedScale: Float = PRESS_SCALE_CARD,
    onClick: () -> Unit
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 800f),
        label = "pressScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .then(if (shape == RectangleShape) Modifier else Modifier.clip(shape))
        .clickable(
            interactionSource = interaction,
            indication = LocalIndication.current,
            enabled = enabled,
            onClick = onClick
        )
}

/** Ikon Play/Pause yang berganti dengan fade + sedikit skala, bukan langsung tukar. */
@Composable
internal fun PlayPauseIcon(
    isPlaying: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    playDescription: String = "Play",
    pauseDescription: String = "Pause"
) {
    AnimatedContent(
        targetState = isPlaying,
        transitionSpec = {
            (fadeIn(tween(160, delayMillis = 40)) + scaleIn(tween(160, delayMillis = 40), initialScale = 0.6f)) togetherWith
                (fadeOut(tween(100)) + scaleOut(tween(100), targetScale = 0.6f)) using
                SizeTransform(clip = false)
        },
        label = "playPauseIcon"
    ) { playing ->
        Icon(
            imageVector = if (playing) AppIcons.Pause else AppIcons.Play,
            contentDescription = if (playing) pauseDescription else playDescription,
            tint = tint,
            modifier = modifier
        )
    }
}

/**
 * Ikon hati tombol Suka: warnanya berubah halus, bentuk kosong<->isi memudar, dan hati memantul
 * sebentar saat statusnya berganti. Pantulan tidak muncul saat pertama tampil, dan tidak muncul
 * saat [songKey] ikut berubah (ganti lagu otomatis, bukan orang menekan tombol).
 */
@Composable
internal fun LikeHeartIcon(
    isLiked: Boolean,
    likedTint: Color,
    unlikedTint: Color,
    modifier: Modifier = Modifier,
    songKey: Any? = null
) {
    val tint by animateColorAsState(if (isLiked) likedTint else unlikedTint, tween(200), label = "heartTint")
    val pop = remember { Animatable(1f) }
    var lastLiked by remember { mutableStateOf(isLiked) }
    var lastSongKey by remember { mutableStateOf(songKey) }

    LaunchedEffect(isLiked, songKey) {
        val likedChanged = lastLiked != isLiked
        val songChanged = lastSongKey != songKey
        lastLiked = isLiked
        lastSongKey = songKey
        if (likedChanged && !songChanged) {
            pop.snapTo(if (isLiked) 0.7f else 0.85f)
            pop.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium))
        }
    }

    Crossfade(targetState = isLiked, animationSpec = tween(140), label = "heartShape") { liked ->
        Icon(
            imageVector = if (liked) AppIcons.HeartFilled else AppIcons.Heart,
            contentDescription = "Suka",
            tint = tint,
            modifier = modifier.graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            }
        )
    }
}
