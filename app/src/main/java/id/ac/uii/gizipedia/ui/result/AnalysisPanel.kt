package id.ac.uii.gizipedia.ui.result

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import id.ac.uii.gizipedia.R
import id.ac.uii.gizipedia.domain.AllergenLevel
import id.ac.uii.gizipedia.domain.Analysis
import id.ac.uii.gizipedia.ui.components.CategoryPill
import id.ac.uii.gizipedia.ui.components.HalalIndication
import id.ac.uii.gizipedia.ui.components.LabelPanel
import id.ac.uii.gizipedia.ui.components.PanelHeader
import id.ac.uii.gizipedia.ui.components.PanelRow
import id.ac.uii.gizipedia.ui.components.PillKind
import id.ac.uii.gizipedia.ui.components.StatusPill
import id.ac.uii.gizipedia.ui.components.highlighted
import id.ac.uii.gizipedia.ui.theme.LocalGizi

/** The result panel shared by barcode and label scans. */
@Composable
fun AnalysisPanel(
    a: Analysis,
    allergenLabel: (String) -> String,
    onIngredient: (String) -> Unit,
    onProfile: () -> Unit,
    footer: @Composable ColumnScope.() -> Unit = {},
) {
    val g = LocalGizi.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HalalIndication(a.halal)
        LabelPanel(null) {
            PanelHeader(stringResource(R.string.section_allergen), trailing = stringResource(R.string.section_status))
            fun words(id: String) = a.findings.filter { it.allergenId == id && it.matched.isNotBlank() }.map { it.matched }.distinct()
                .joinToString(", ").ifEmpty { null }
            val rows = a.profileContains.map { it to 0 } + a.profileMayContain.map { it to 1 } + a.otherAllergens.map { it to 2 }
            rows.forEach { (id, kind) ->
                PanelRow(allergenLabel(id), detail = words(id) ?: stringResource(R.string.allergen_from_product_data)) {
                    when (kind) {
                        0 -> StatusPill(stringResource(R.string.pill_contains), PillKind.CRITICAL)
                        1 -> StatusPill(stringResource(R.string.pill_may_contain), PillKind.CHECK)
                        else -> StatusPill(stringResource(R.string.pill_detected), PillKind.INFO)
                    }
                }
            }
            when (a.allergen) {
                AllergenLevel.NO_PROFILE -> PanelRow(stringResource(R.string.allergen_no_profile), stringResource(R.string.allergen_no_profile_body), onClick = onProfile)
                AllergenLevel.NOT_DETECTED -> PanelRow(stringResource(R.string.allergen_not_detected))
                else -> Unit
            }
        }

        LabelPanel(null) {
            PanelHeader(stringResource(R.string.section_critical), trailing = stringResource(R.string.section_status))
            val critical = a.critical.distinctBy { it.ruleId }
            if (critical.isEmpty()) PanelRow(stringResource(R.string.critical_none))
            critical.forEach { f ->
                val detail = buildString {
                    if (f.matched.isNotBlank()) append("“").append(f.matched.replace('\n', ' ')).append("” · ")
                    append(f.reason)
                    if (f.mayContain) append(" ").append(stringResource(R.string.finding_may_contain_note))
                }
                PanelRow(f.label, detail, onClick = { f.ruleId?.let(onIngredient) }, divider = f != critical.last()) { CategoryPill(f.category) }
            }
        }

        if (a.text.isNotBlank()) LabelPanel(null) {
            PanelHeader(stringResource(R.string.section_composition))
            Text(highlighted(a.text, a.findings), style = MaterialTheme.typography.bodyMedium, color = g.ink, modifier = Modifier.padding(vertical = 8.dp))
        }
        footer()
    }
}
