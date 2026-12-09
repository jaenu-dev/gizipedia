package id.ac.uii.gizipedia.ui.encyclopedia

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.ac.uii.gizipedia.R
import id.ac.uii.gizipedia.container
import id.ac.uii.gizipedia.domain.AllergenGroup
import id.ac.uii.gizipedia.domain.Rule
import id.ac.uii.gizipedia.domain.RuleSet
import id.ac.uii.gizipedia.ui.components.CategoryPill
import id.ac.uii.gizipedia.ui.components.Disclaimer
import id.ac.uii.gizipedia.ui.components.EmptyState
import id.ac.uii.gizipedia.ui.components.LabelPanel
import id.ac.uii.gizipedia.ui.components.PanelRow
import id.ac.uii.gizipedia.ui.components.PillKind
import id.ac.uii.gizipedia.ui.components.Screen
import id.ac.uii.gizipedia.ui.components.StatusPill
import id.ac.uii.gizipedia.ui.theme.LocalGizi

private const val ALLERGEN_PREFIX = "allergen:"

private fun Rule.matches(q: String) =
    name.contains(q, true) || synonyms.any { it.contains(q, true) } || eCodes.any { it.replace(" ", "").contains(q.replace(" ", ""), true) }

private fun AllergenGroup.matches(q: String) = label.contains(q, true) || keywords.any { it.contains(q, true) }

/** Encyclopedia list. Reads the rule set straight from the repository's StateFlow (it is already UI state). */
@Composable
fun EncyclopediaScreen(onOpen: (String) -> Unit) {
    val c = LocalContext.current.container
    val set by c.rules.ruleSet.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val q = query.trim()
    val rules = set.rules.filter { it.category != id.ac.uii.gizipedia.domain.Category.NONE || q.isNotEmpty() }
        .filter { q.isEmpty() || it.matches(q) }.sortedBy { it.name }
    val groups = set.allergens.filter { q.isEmpty() || it.matches(q) }

    Screen(stringResource(R.string.tab_encyclopedia)) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it.take(60) },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    placeholder = { Text(stringResource(R.string.home_search_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (rules.isEmpty() && groups.isEmpty()) item {
                EmptyState(stringResource(R.string.encyclopedia_empty_title), stringResource(R.string.encyclopedia_empty_body, q))
            }
            if (rules.isNotEmpty()) item {
                LabelPanel(stringResource(R.string.encyclopedia_ingredients)) {
                    rules.forEachIndexed { i, r ->
                        PanelRow(r.name, r.eCodes.joinToString(", ") { it.uppercase() }.ifEmpty { null }, onClick = { onOpen(r.id) }, divider = i < rules.lastIndex) {
                            CategoryPill(r.category)
                        }
                    }
                }
            }
            if (groups.isNotEmpty()) item {
                LabelPanel(stringResource(R.string.encyclopedia_allergens)) {
                    groups.forEachIndexed { i, a ->
                        PanelRow(a.label, a.keywords.take(4).joinToString(", "), onClick = { onOpen(ALLERGEN_PREFIX + a.id) }, divider = i < groups.lastIndex)
                    }
                }
            }
            item { Disclaimer(text = stringResource(R.string.encyclopedia_draft, set.version)) }
        }
    }
}

@Composable
fun IngredientScreen(id: String, onBack: () -> Unit) {
    val c = LocalContext.current.container
    val set: RuleSet by c.rules.ruleSet.collectAsStateWithLifecycle()
    val rule = set.rules.firstOrNull { it.id == id }
    val group = if (id.startsWith(ALLERGEN_PREFIX)) set.allergens.firstOrNull { it.id == id.removePrefix(ALLERGEN_PREFIX) } else null
    val g = LocalGizi.current

    Screen(rule?.name ?: group?.label ?: stringResource(R.string.tab_encyclopedia), onBack = onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when {
                rule != null -> LabelPanel(rule.name) {
                    PanelRow(stringResource(R.string.ingredient_category)) { CategoryPill(rule.category) }
                    PanelRow(stringResource(R.string.ingredient_reason), rule.reason)
                    if (rule.eCodes.isNotEmpty()) PanelRow(stringResource(R.string.ingredient_codes), rule.eCodes.joinToString(", ") { it.uppercase() })
                    PanelRow(stringResource(R.string.ingredient_synonyms), rule.synonyms.joinToString(", "))
                    rule.allergen?.let { a ->
                        PanelRow(stringResource(R.string.ingredient_allergen), set.allergens.firstOrNull { it.id == a }?.label ?: a)
                    }
                    PanelRow(stringResource(R.string.ingredient_source), stringResource(R.string.encyclopedia_draft, set.version), divider = false)
                }
                group != null -> LabelPanel(group.label) {
                    PanelRow(stringResource(R.string.ingredient_category)) { StatusPill(stringResource(R.string.pill_allergen), PillKind.CRITICAL) }
                    PanelRow(stringResource(R.string.ingredient_keywords), group.keywords.joinToString(", "), divider = false)
                }
                else -> EmptyState(stringResource(R.string.error_generic_title), null)
            }
            Text(stringResource(R.string.ingredient_footer), style = MaterialTheme.typography.bodySmall, color = g.inkSoft)
        }
    }
}
