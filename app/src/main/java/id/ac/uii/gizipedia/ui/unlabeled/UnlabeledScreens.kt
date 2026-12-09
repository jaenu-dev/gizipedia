package id.ac.uii.gizipedia.ui.unlabeled

import id.ac.uii.gizipedia.ui.components.softShadow
import id.ac.uii.gizipedia.ui.components.SectionHeader
import id.ac.uii.gizipedia.ui.components.CardShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import id.ac.uii.gizipedia.AppContainer
import id.ac.uii.gizipedia.R
import id.ac.uii.gizipedia.container
import id.ac.uii.gizipedia.domain.FoodCategory
import id.ac.uii.gizipedia.domain.HistoryItem
import id.ac.uii.gizipedia.domain.HistoryType
import id.ac.uii.gizipedia.ui.components.Disclaimer
import id.ac.uii.gizipedia.ui.components.EmptyState
import id.ac.uii.gizipedia.ui.components.LabelPanel
import id.ac.uii.gizipedia.ui.components.PanelHeader
import id.ac.uii.gizipedia.ui.components.PanelRow
import id.ac.uii.gizipedia.ui.components.PillKind
import id.ac.uii.gizipedia.ui.components.PrimaryButton
import id.ac.uii.gizipedia.ui.components.Rule
import id.ac.uii.gizipedia.ui.components.Screen
import id.ac.uii.gizipedia.ui.components.SecondaryButton
import id.ac.uii.gizipedia.ui.components.StatusPill
import id.ac.uii.gizipedia.ui.components.copyText
import id.ac.uii.gizipedia.ui.components.shareText
import id.ac.uii.gizipedia.ui.theme.LocalGizi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class UnlabeledState(val categories: List<FoodCategory> = emptyList(), val profile: Set<String> = emptySet(), val labels: Map<String, String> = emptyMap())

class UnlabeledViewModel(private val c: AppContainer) : ViewModel() {
    val hasPhoto = c.foodPhoto != null
    val nutrition = c.nutrition
    val state: StateFlow<UnlabeledState> = combine(c.prefs.allergens, c.rules.analyzer) { p, an ->
        val cats = c.rules.categories
        UnlabeledState(cats, p, cats.flatMap { it.allergens }.distinct().associateWith(an::allergenLabel))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UnlabeledState())

    fun opened(category: FoodCategory) = viewModelScope.launch {
        c.prefs.addHistory(HistoryItem(System.currentTimeMillis(), HistoryType.UNLABELED, category.name, category.id, null, null))
    }
}

@Composable
fun UnlabeledListScreen(onBack: () -> Unit, onCategory: (String) -> Unit, onPhoto: () -> Unit) {
    val c = LocalContext.current.container
    val vm: UnlabeledViewModel = viewModel { UnlabeledViewModel(c) }
    val state by vm.state.collectAsStateWithLifecycle()
    Screen(stringResource(R.string.unlabeled_title), onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.unlabeled_intro), style = MaterialTheme.typography.bodyLarge, color = LocalGizi.current.ink)
            if (vm.hasPhoto) PrimaryButton(stringResource(R.string.unlabeled_photo), onPhoto, Modifier.fillMaxWidth(), icon = painterResource(R.drawable.ic_camera))
            SectionHeader(stringResource(R.string.unlabeled_pick))
            state.categories.chunked(2).forEachIndexed { r, pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(IntrinsicSize.Max)) {
                    pair.forEachIndexed { i, cat -> CategoryCard(cat, (r + i) % 2 == 0, Modifier.weight(1f).fillMaxHeight()) { onCategory(cat.id) } }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** Two-up tile: bowl badge, dish name, the first thing to ask about. */
@Composable
private fun CategoryCard(cat: FoodCategory, leaf: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val g = LocalGizi.current
    val tint = if (leaf) g.leaf else g.orange
    Column(
        modifier.softShadow().clip(CardShape).background(g.panel).clickable(role = Role.Button, onClick = onClick).padding(16.dp),
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_bowl), null, tint = tint, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(cat.name, style = MaterialTheme.typography.titleMedium, color = g.ink)
        cat.critical.firstOrNull()?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = g.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun UnlabeledDetailScreen(id: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val c = context.container
    val vm: UnlabeledViewModel = viewModel { UnlabeledViewModel(c) }
    val state by vm.state.collectAsStateWithLifecycle()
    val cat = state.categories.firstOrNull { it.id == id }
    val g = LocalGizi.current
    LaunchedEffect(cat?.id) { cat?.let { vm.opened(it) } }

    Screen(cat?.name ?: stringResource(R.string.unlabeled_title), onBack = onBack) { padding ->
        if (cat == null) EmptyState(stringResource(R.string.error_generic_title), null, Modifier.padding(padding)) else CategoryDetail(cat, state, vm, padding)
    }
}

@Composable
private fun CategoryDetail(cat: FoodCategory, state: UnlabeledState, vm: UnlabeledViewModel, padding: androidx.compose.foundation.layout.PaddingValues) {
    val context = LocalContext.current
    val g = LocalGizi.current
    run {
        val questions = cat.questions.mapIndexed { i, q -> "${i + 1}. $q" }.joinToString("\n")
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LabelPanel(stringResource(R.string.unlabeled_panel_title, cat.name)) {
                PanelHeader(stringResource(R.string.unlabeled_critical))
                cat.critical.forEach { PanelRow(it) }
                Rule(6.dp)
                PanelHeader(stringResource(R.string.unlabeled_allergens), trailing = stringResource(R.string.section_status))
                cat.allergens.forEach { a ->
                    PanelRow(state.labels[a] ?: a) {
                        if (a in state.profile) StatusPill(stringResource(R.string.pill_in_profile), PillKind.CRITICAL)
                        else StatusPill(stringResource(R.string.pill_possible), PillKind.INFO)
                    }
                }
                Rule(6.dp)
                PanelHeader(stringResource(R.string.unlabeled_questions))
                cat.questions.forEachIndexed { i, q ->
                    Row(Modifier.padding(vertical = 8.dp)) {
                        Text("${i + 1}.", style = MaterialTheme.typography.titleMedium, color = g.ink, modifier = Modifier.padding(end = 10.dp))
                        Text(q, style = MaterialTheme.typography.bodyLarge, color = g.ink)
                    }
                    if (i < cat.questions.lastIndex) Rule()
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SecondaryButton(stringResource(R.string.action_copy), { context.copyText(cat.name, questions) }, Modifier.weight(1f))
                SecondaryButton(stringResource(R.string.action_share), { context.shareText(questions) }, Modifier.weight(1f))
            }
            Text(stringResource(R.string.unlabeled_polite), style = MaterialTheme.typography.bodySmall, color = g.inkSoft)
            vm.nutrition?.let { NutritionEstimator(it) }
            Disclaimer(text = stringResource(R.string.unlabeled_disclaimer))
        }
    }
}
