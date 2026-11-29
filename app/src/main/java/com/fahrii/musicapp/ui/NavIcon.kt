package com.fahrii.musicapp.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

@Composable
fun NavIcon(
    on: Int,
    off: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    selectedTint: Color = Color.White,
    unselectedTint: Color = Color.White.copy(alpha = 0.7f),
    /** Kalau diisi, dipakai langsung tanpa animasi sendiri (bar bawah: warna ikut posisi pil). */
    tint: Color? = null
) {
    val animatedTint by animateColorAsState(
        targetValue = if (selected) selectedTint else unselectedTint,
        animationSpec = tween(200),
        label = "navIconTint"
    )
    Image(
        painter = painterResource(if (selected) on else off),
        contentDescription = null,
        // PNG-nya putih, jadi warnanya diatur di sini
        colorFilter = ColorFilter.tint(tint ?: animatedTint),
        modifier = modifier.size(26.dp)
    )
}