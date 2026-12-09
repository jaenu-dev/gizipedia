package id.ac.uii.gizipedia.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp

private fun scheme(g: GiziColors, dark: Boolean) = (if (dark) darkColorScheme() else lightColorScheme()).copy(
    primary = g.band,
    onPrimary = g.onBand,
    primaryContainer = g.lime,
    onPrimaryContainer = g.ink,
    secondary = g.leaf,
    onSecondary = g.panel,
    secondaryContainer = g.lime,
    onSecondaryContainer = g.ink,
    tertiary = g.orange,
    background = g.ground,
    onBackground = g.ink,
    surface = g.panel,
    onSurface = g.ink,
    surfaceVariant = g.ground,
    onSurfaceVariant = g.inkSoft,
    surfaceContainerLowest = g.panel,
    surfaceContainerLow = g.panel,
    surfaceContainer = g.panel,
    surfaceContainerHigh = g.panel,
    surfaceContainerHighest = g.ground,
    inverseSurface = g.ink,
    inverseOnSurface = g.panel,
    error = g.critical,
    onError = g.onCritical,
    outline = g.muted,
    outlineVariant = g.hairline,
)

/** Pillowy corners, as in the reference: cards 28 dp, tiles and fields 16-20 dp. */
val GiziShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun GiziPediaTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val g = if (darkTheme) DarkGizi else LightGizi
    CompositionLocalProvider(LocalGizi provides g) {
        MaterialTheme(colorScheme = scheme(g, darkTheme), typography = GiziTypography, shapes = GiziShapes, content = content)
    }
}
