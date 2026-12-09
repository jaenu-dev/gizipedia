package id.ac.uii.gizipedia.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import id.ac.uii.gizipedia.R
import id.ac.uii.gizipedia.ui.theme.LocalGizi
import kotlin.math.PI
import kotlin.math.sin

/**
 * Opening: picks up where the system splash leaves off (same mark, same spot), then the scan line
 * sweeps while [progress] (0..1, real loading steps) fills the bar.
 */
@Composable
fun OpeningScreen(progress: Float) {
    val g = LocalGizi.current
    val shown by animateFloatAsState(progress, tween(450, easing = FastOutSlowInEasing), label = "progress")
    val sweep by rememberInfiniteTransition(label = "scan")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "sweep")
    val intro = remember { Animatable(0f) }
    LaunchedEffect(Unit) { intro.animateTo(1f, tween(500, delayMillis = 150, easing = FastOutSlowInEasing)) }
    val loading = stringResource(R.string.opening_loading)

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(g.groundTop, g.ground)))) {
        Image(
            painterResource(R.drawable.ic_logo),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.Center)
                .size(144.dp)
                .drawWithContent {
                    drawContent()
                    // The mark is drawn on a 72-unit grid; the line spans 6..66 and starts at the centre, like the icon.
                    val unit = size.height / 72f
                    val y = size.height * (0.5f + 0.2f * sin(sweep * 2 * PI).toFloat())
                    val left = 6 * unit
                    val width = 60 * unit
                    drawRect(
                        Brush.verticalGradient(listOf(Color.Transparent, g.lime.copy(alpha = 0.55f), Color.Transparent), y - 5 * unit, y + 5 * unit),
                        Offset(left, y - 5 * unit), Size(width, 10 * unit),
                    )
                    drawRect(g.lime, Offset(left, y - unit), Size(width, 2 * unit))
                },
        )
        Column(
            Modifier
                .align(Alignment.Center)
                .offset(y = 132.dp)
                .graphicsLayer {
                    alpha = intro.value
                    translationY = (1 - intro.value) * 24.dp.toPx()
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displaySmall, color = g.ink)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.opening_tagline), style = MaterialTheme.typography.bodyLarge, color = g.muted)
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 72.dp)
                .width(160.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(g.hairline)
                .semantics {
                    contentDescription = loading
                    progressBarRangeInfo = ProgressBarRangeInfo(shown, 0f..1f)
                },
        ) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(shown).clip(CircleShape).background(g.leaf))
        }
    }
}
