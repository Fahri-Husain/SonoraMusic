package com.fahrii.musicapp.ui

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.fahrii.musicapp.shared.resources.Res
import com.fahrii.musicapp.shared.resources.inter_bold
import com.fahrii.musicapp.shared.resources.inter_medium
import com.fahrii.musicapp.shared.resources.inter_regular
import com.fahrii.musicapp.shared.resources.inter_semibold
import org.jetbrains.compose.resources.Font
import com.fahrii.musicapp.shared.resources.outfit_semibold
import com.fahrii.musicapp.shared.resources.outfit_bold
import com.fahrii.musicapp.shared.resources.outfit_medium
import com.fahrii.musicapp.shared.resources.outfit_regular



@Composable
fun interFamily(): FontFamily = FontFamily(
    Font(Res.font.inter_regular, FontWeight.Normal),
    Font(Res.font.inter_medium, FontWeight.Medium),
    Font(Res.font.inter_semibold, FontWeight.SemiBold),
    Font(Res.font.inter_bold, FontWeight.Bold)
)

@Composable
fun outfitFamily(): FontFamily = FontFamily(
    Font(Res.font.outfit_regular, FontWeight.Normal),
    Font(Res.font.outfit_medium, FontWeight.Medium),
    Font(Res.font.outfit_semibold, FontWeight.SemiBold),
    Font(Res.font.outfit_bold, FontWeight.Bold)
)

/** Font dari Compose Resources bersifat @Composable, jadi Typography juga harus dibuat di dalam komposisi. */
@Composable
fun sonoraTypography(): Typography {
    val inter = interFamily()
    val outfit = outfitFamily()
    return remember(inter, outfit) { buildTypography(inter, outfit) }
}

private fun buildTypography(family: FontFamily, headingFamily: FontFamily): Typography {
    fun TextStyle.inter(weight: FontWeight? = null, size: TextUnit = fontSize): TextStyle = copy(
        fontFamily = family, fontWeight = weight ?: fontWeight, fontSize = size, letterSpacing = 0.sp
    )

    // Judul memakai Outfit; teks lain tetap Inter
    fun TextStyle.heading(weight: FontWeight? = null, size: TextUnit = fontSize): TextStyle = copy(
        fontFamily = headingFamily, fontWeight = weight ?: fontWeight, fontSize = size, letterSpacing = 0.sp
    )

    val base = Typography()

    // Ukuran disesuaikan mendekati iOS (body 17, subheadline 15, caption 13)
    return Typography(
        displayLarge = base.displayLarge.inter(),
        displayMedium = base.displayMedium.inter(),
        displaySmall = base.displaySmall.inter(),
        titleMedium = base.titleMedium.inter(FontWeight.SemiBold, 17.sp),
        titleSmall = base.titleSmall.inter(FontWeight.Medium, 15.sp),
        bodyLarge = base.bodyLarge.inter(FontWeight.Normal, 17.sp),
        bodyMedium = base.bodyMedium.inter(FontWeight.Normal, 15.sp),
        bodySmall = base.bodySmall.inter(FontWeight.Normal, 13.sp),
        labelLarge = base.labelLarge.inter(FontWeight.Medium, 15.sp),
        labelMedium = base.labelMedium.inter(FontWeight.Medium, 13.sp),
        labelSmall = base.labelSmall.inter(FontWeight.Medium, 11.sp)
    )
}