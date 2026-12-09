package id.ac.uii.gizipedia.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.ac.uii.gizipedia.R
import id.ac.uii.gizipedia.domain.Category
import id.ac.uii.gizipedia.domain.Finding
import id.ac.uii.gizipedia.domain.HalalLevel
import id.ac.uii.gizipedia.ui.theme.LocalGizi
import id.ac.uii.gizipedia.ui.theme.Tabular

val CardShape = RoundedCornerShape(28.dp)
val TileShape = RoundedCornerShape(16.dp)

/** Low, soft shadow: cards float on the ground instead of sitting in boxes. */
fun Modifier.softShadow(shape: Shape = CardShape, elevation: Dp = 14.dp) =
    shadow(elevation, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.05f), spotColor = Color.Black.copy(alpha = 0.08f))

/** White pillowy card. [title] is optional; sections inside are separated by [Rule]. */
@Composable
fun LabelPanel(title: String?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val g = LocalGizi.current
    Column(
        modifier
            .fillMaxWidth()
            .softShadow()
            .clip(CardShape)
            .background(g.panel)
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        if (title != null) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = g.ink, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(6.dp))
        }
        content()
    }
}

/** A hairline; anything thicker means "new section" and becomes breathing room. */
@Composable
fun Rule(thickness: Dp = 1.dp, color: Color = LocalGizi.current.hairline) {
    if (thickness > 1.dp) Spacer(Modifier.height(16.dp))
    else Box(Modifier.fillMaxWidth().height(1.dp).background(color))
}

@Composable
fun PanelHeader(text: String, trailing: String? = null) {
    val g = LocalGizi.current
    Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 4.dp), verticalAlignment = Alignment.Bottom) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = g.ink, modifier = Modifier.weight(1f).semantics { heading() })
        if (trailing != null) Text(trailing, style = MaterialTheme.typography.labelMedium, color = g.muted)
    }
}

@Composable
fun PanelRow(
    label: String,
    detail: String? = null,
    onClick: (() -> Unit)? = null,
    divider: Boolean = true,
    trailing: @Composable (() -> Unit)? = null,
) {
    val g = LocalGizi.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = g.ink)
            if (!detail.isNullOrBlank()) Text(detail, style = MaterialTheme.typography.bodySmall, color = g.inkSoft)
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
    if (divider) Rule()
}

/** Section title with an optional quiet action on the right ("Lihat semua"). */
@Composable
fun SectionHeader(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    val g = LocalGizi.current
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.headlineSmall, color = g.ink, modifier = Modifier.weight(1f).semantics { heading() })
        if (action != null && onAction != null) TextButton(onClick = onAction) {
            Text(action, style = MaterialTheme.typography.labelLarge, color = g.muted)
        }
    }
}

/** 48 dp white rounded tile holding one icon, like the reference's top-bar buttons. */
@Composable
fun IconTile(
    contentDescription: String?,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    painter: Painter? = null,
    background: Color = LocalGizi.current.panel,
    tint: Color = LocalGizi.current.ink,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier
            .size(48.dp)
            .softShadow(TileShape, 8.dp)
            .clip(TileShape)
            .background(background)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(22.dp))
        else if (painter != null) Icon(painter, contentDescription, tint = tint, modifier = Modifier.size(22.dp))
    }
}

/** Food accent tile: icon, a number, a label (carbs / fat / sugar). */
@Composable
fun MacroTile(painter: Painter, tint: Color, value: String, label: String, modifier: Modifier = Modifier) {
    val g = LocalGizi.current
    Column(
        modifier
            .softShadow(RoundedCornerShape(24.dp), 10.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(g.panel)
            .padding(vertical = 16.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(painter, null, tint = tint, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(10.dp))
        Text(value, style = Tabular.copy(fontSize = MaterialTheme.typography.titleLarge.fontSize), color = g.ink, textAlign = TextAlign.Center)
        Text(label, style = MaterialTheme.typography.bodySmall, color = g.muted, textAlign = TextAlign.Center)
    }
}

/** Soft lime-and-peach glow behind a hero image. */
@Composable
fun Glow(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val g = LocalGizi.current
    Box(
        modifier.background(Brush.radialGradient(listOf(g.lime.copy(alpha = 0.45f), g.orange.copy(alpha = 0.18f), Color.Transparent))),
        contentAlignment = Alignment.Center,
    ) { content() }
}

enum class PillKind { CRITICAL, CHECK, INFO }

/** Status is always words plus colour, never colour alone. */
@Composable
fun StatusPill(text: String, kind: PillKind) {
    val g = LocalGizi.current
    val (bg, fg) = when (kind) {
        PillKind.CRITICAL -> g.critical to g.onCritical
        PillKind.CHECK -> g.check to g.onCheck
        PillKind.INFO -> g.info to g.onInfo
    }
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = fg,
        modifier = Modifier.clip(CircleShape).background(bg).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
fun CategoryPill(category: Category) = when (category) {
    Category.HARAM -> StatusPill(stringResource(R.string.pill_haram), PillKind.CRITICAL)
    Category.SYUBHAT -> StatusPill(stringResource(R.string.pill_check), PillKind.CHECK)
    Category.NONE -> StatusPill(stringResource(R.string.pill_info), PillKind.INFO)
}

@Composable
private fun AlertCard(bg: Color, fg: Color, icon: ImageVector, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Row(modifier.fillMaxWidth().clip(CardShape).background(bg).padding(18.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(fg.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(content = content)
    }
}

/** The answer card at the top of a result. */
@Composable
fun HalalIndication(level: HalalLevel, modifier: Modifier = Modifier) {
    val g = LocalGizi.current
    val (bg, fg) = when (level) {
        HalalLevel.HARAM -> g.critical to g.onCritical
        HalalLevel.CHECK -> g.check to g.onCheck
        HalalLevel.NONE -> g.info to g.onInfo
    }
    val (title, body) = when (level) {
        HalalLevel.HARAM -> R.string.halal_haram_title to R.string.halal_haram_body
        HalalLevel.CHECK -> R.string.halal_check_title to R.string.halal_check_body
        HalalLevel.NONE -> R.string.halal_none_title to R.string.halal_none_body
    }
    AlertCard(bg, fg, if (level == HalalLevel.NONE) Icons.Filled.Info else Icons.Filled.Warning, modifier) {
        Text(stringResource(title), style = MaterialTheme.typography.titleLarge, color = fg)
        Spacer(Modifier.height(2.dp))
        Text(stringResource(body), style = MaterialTheme.typography.bodyMedium, color = fg)
    }
}

/** Allergens from the user's own profile outrank everything else on screen. */
@Composable
fun AllergenAlert(contains: List<String>, mayContain: List<String>, modifier: Modifier = Modifier) {
    if (contains.isEmpty() && mayContain.isEmpty()) return
    val g = LocalGizi.current
    val critical = contains.isNotEmpty()
    val fg = if (critical) g.onCritical else g.onCheck
    AlertCard(if (critical) g.critical else g.check, fg, Icons.Filled.Warning, modifier) {
        if (critical) {
            Text(stringResource(R.string.allergen_contains, contains.joinToString(", ")), style = MaterialTheme.typography.titleLarge, color = fg)
        }
        if (mayContain.isNotEmpty()) {
            Text(stringResource(R.string.allergen_may_contain, mayContain.joinToString(", ")),
                style = if (critical) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge, color = fg)
        }
        Text(stringResource(R.string.allergen_alert_body), style = MaterialTheme.typography.bodySmall, color = fg)
    }
}

/** Composition text with flagged words marked, as if with a highlighter. */
@Composable
fun highlighted(text: String, findings: List<Finding>): AnnotatedString {
    val g = LocalGizi.current
    val marks = findings.filter { it.start >= 0 && (it.category != Category.NONE || it.allergenId != null) }.sortedBy { it.start }
    return buildAnnotatedString {
        var at = 0
        for (f in marks) {
            if (f.start < at) continue
            append(text.substring(at, f.start))
            val haram = f.category == Category.HARAM
            withStyle(
                SpanStyle(
                    background = if (haram) g.critical else g.highlight,
                    color = if (haram) g.onCritical else g.onHighlight,
                    fontWeight = FontWeight.SemiBold,
                )
            ) { append(text.substring(f.start, f.end)) }
            at = f.end
        }
        append(text.substring(at))
    }
}

@Composable
fun Disclaimer(modifier: Modifier = Modifier, text: String = stringResource(R.string.disclaimer_short)) {
    val g = LocalGizi.current
    Row(modifier.fillMaxWidth().padding(vertical = 6.dp, horizontal = 4.dp), verticalAlignment = Alignment.Top) {
        Icon(Icons.Filled.Info, null, tint = g.muted, modifier = Modifier.size(16.dp).padding(top = 2.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = g.inkSoft)
    }
}
