package id.ac.uii.gizipedia.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Soft food-scanner palette: warm light-grey ground, white pillowy cards, a black scan button,
 * and three food accents (leaf green, drop orange, cube red). Status colours only carry meaning.
 */
@Immutable
data class GiziColors(
    val ground: Color,
    val groundTop: Color,
    val panel: Color,
    val ink: Color,
    val inkSoft: Color,
    val muted: Color,
    val hairline: Color,
    val band: Color,
    val onBand: Color,
    val leaf: Color,
    val lime: Color,
    val orange: Color,
    val highlight: Color,
    val onHighlight: Color,
    val critical: Color,
    val onCritical: Color,
    val criticalSoft: Color,
    val onCriticalSoft: Color,
    val check: Color,
    val onCheck: Color,
    val info: Color,
    val onInfo: Color,
)

val LightGizi = GiziColors(
    ground = Color(0xFFEEEEEA),
    groundTop = Color(0xFFF7F7F4),
    panel = Color(0xFFFFFFFF),
    ink = Color(0xFF1B1B1A),
    inkSoft = Color(0xFF5E5F5A),
    muted = Color(0xFF8C8D87),
    hairline = Color(0xFFE9E9E4),
    band = Color(0xFF111111),
    onBand = Color(0xFFFFFFFF),
    leaf = Color(0xFF5E9E34),
    lime = Color(0xFFB9E46A),
    orange = Color(0xFFF5A524),
    highlight = Color(0xFFFFE58A),
    onHighlight = Color(0xFF1B1B1A),
    critical = Color(0xFFD93A3F),
    onCritical = Color(0xFFFFFFFF),
    criticalSoft = Color(0xFFFDECEC),
    onCriticalSoft = Color(0xFF9B1C1F),
    check = Color(0xFFFFF1D6),
    onCheck = Color(0xFF7A4A00),
    info = Color(0xFFEEF1F4),
    onInfo = Color(0xFF3D4A5C),
)

val DarkGizi = GiziColors(
    ground = Color(0xFF121312),
    groundTop = Color(0xFF1A1B1A),
    panel = Color(0xFF1F201F),
    ink = Color(0xFFF2F2EE),
    inkSoft = Color(0xFFB4B5AF),
    muted = Color(0xFF8E8F8A),
    hairline = Color(0xFF2E2F2D),
    band = Color(0xFFF2F2EE),
    onBand = Color(0xFF111111),
    leaf = Color(0xFF8CCB5E),
    lime = Color(0xFFB9E46A),
    orange = Color(0xFFF5B54A),
    highlight = Color(0xFFFFE58A),
    onHighlight = Color(0xFF1B1B1A),
    critical = Color(0xFFD93A3F),
    onCritical = Color(0xFFFFFFFF),
    criticalSoft = Color(0xFF3A1D1E),
    onCriticalSoft = Color(0xFFFFB4B2),
    check = Color(0xFF3B2E14),
    onCheck = Color(0xFFFFD9A0),
    info = Color(0xFF252B33),
    onInfo = Color(0xFFD3DCEA),
)

val LocalGizi = staticCompositionLocalOf { LightGizi }
