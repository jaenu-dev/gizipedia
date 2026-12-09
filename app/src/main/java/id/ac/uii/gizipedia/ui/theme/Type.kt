@file:OptIn(ExperimentalTextApi::class)

package id.ac.uii.gizipedia.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import id.ac.uii.gizipedia.R

// Archivo (SIL OFL, self-hosted variable font) at normal width: a friendly, sturdy grotesk.
private fun archivo(weight: Int) = Font(
    R.font.archivo,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(100f)),
)

val Archivo = FontFamily(archivo(400), archivo(500), archivo(600), archivo(700), archivo(800))

private fun style(size: Int, line: Int, weight: FontWeight, tracking: TextUnit = 0.sp) =
    TextStyle(fontFamily = Archivo, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = tracking)

val GiziTypography = Typography(
    displaySmall = style(34, 38, FontWeight.ExtraBold, (-0.8).sp),
    headlineMedium = style(28, 32, FontWeight.Bold, (-0.5).sp),
    headlineSmall = style(22, 28, FontWeight.Bold, (-0.3).sp),
    titleLarge = style(20, 26, FontWeight.Bold, (-0.2).sp),
    titleMedium = style(16, 22, FontWeight.SemiBold),
    titleSmall = style(14, 20, FontWeight.SemiBold),
    bodyLarge = style(16, 24, FontWeight.Normal),
    bodyMedium = style(14, 20, FontWeight.Normal),
    bodySmall = style(12, 16, FontWeight.Normal),
    labelLarge = style(15, 20, FontWeight.SemiBold),
    labelMedium = style(12, 16, FontWeight.SemiBold),
    labelSmall = style(11, 16, FontWeight.Medium),
)

/** Numbers line up in columns. */
val Tabular = style(15, 20, FontWeight.SemiBold).copy(fontFeatureSettings = "tnum")
