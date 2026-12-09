package id.ac.uii.gizipedia.ui.result

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import id.ac.uii.gizipedia.AppContainer
import id.ac.uii.gizipedia.R
import id.ac.uii.gizipedia.container
import id.ac.uii.gizipedia.data.Account
import id.ac.uii.gizipedia.data.Lookup
import id.ac.uii.gizipedia.domain.Analysis
import id.ac.uii.gizipedia.domain.Analyzer
import id.ac.uii.gizipedia.domain.HistoryItem
import id.ac.uii.gizipedia.domain.HistoryType
import id.ac.uii.gizipedia.domain.Product
import id.ac.uii.gizipedia.domain.Source
import id.ac.uii.gizipedia.ui.components.AllergenAlert
import id.ac.uii.gizipedia.ui.components.CardShape
import id.ac.uii.gizipedia.ui.components.Glow
import id.ac.uii.gizipedia.ui.components.MacroTile
import id.ac.uii.gizipedia.ui.components.LabelPanel
import id.ac.uii.gizipedia.ui.components.Disclaimer
import id.ac.uii.gizipedia.ui.components.EmptyState
import id.ac.uii.gizipedia.ui.components.Loading
import id.ac.uii.gizipedia.ui.components.PanelHeader
import id.ac.uii.gizipedia.ui.components.PanelRow
import id.ac.uii.gizipedia.ui.components.PrimaryButton
import id.ac.uii.gizipedia.ui.components.Rule
import id.ac.uii.gizipedia.ui.components.Screen
import id.ac.uii.gizipedia.ui.components.SecondaryButton
import id.ac.uii.gizipedia.ui.components.copyText
import id.ac.uii.gizipedia.ui.components.openWeb
import id.ac.uii.gizipedia.ui.theme.LocalGizi
import id.ac.uii.gizipedia.ui.theme.Tabular
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.util.Locale

sealed interface ProductState {
    data object Loading : ProductState
    data class Found(val product: Product, val analysis: Analysis, val analyzer: Analyzer) : ProductState
    data object NotFound : ProductState
    data object Offline : ProductState
    data class Failed(val message: String) : ProductState
}

class ProductViewModel(private val c: AppContainer, private val barcode: String) : ViewModel() {
    private val lookup = MutableStateFlow<Lookup?>(null)
    val account: StateFlow<Account?> = c.cloud.account.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val cloudEnabled = c.cloud.enabled

    val state: StateFlow<ProductState> =
        combine(lookup, c.prefs.allergens, c.prefs.customAllergens, c.rules.analyzer) { l, profile, custom, an ->
            when (l) {
                null -> ProductState.Loading
                is Lookup.Found -> ProductState.Found(
                    l.product,
                    an.analyze(l.product.ingredients, profile, custom, l.product.allergenTags, l.product.traceTags),
                    an,
                )
                Lookup.NotFound -> ProductState.NotFound
                Lookup.Offline -> ProductState.Offline
                is Lookup.Failed -> ProductState.Failed(l.message)
            }
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProductState.Loading)

    init { load(false) }

    fun load(fresh: Boolean) = viewModelScope.launch {
        lookup.value = null
        val r = c.products.lookup(barcode, fresh)
        lookup.value = r
        if (r is Lookup.Found) {
            val p = r.product
            val a = c.rules.analyzer.value.analyze(p.ingredients, c.prefs.allergens.first(), c.prefs.customAllergens.first(), p.allergenTags, p.traceTags)
            c.prefs.addHistory(HistoryItem(System.currentTimeMillis(), HistoryType.BARCODE, p.name.ifBlank { barcode }, barcode, a.halal, a.allergen, p.imageUrl))
        }
    }

    suspend fun report(reason: String, note: String): Boolean = runCatching { c.cloud.report(barcode, reason, note) }.isSuccess
}

@Composable
fun ProductScreen(
    barcode: String,
    onBack: () -> Unit,
    onIngredient: (String) -> Unit,
    onProfile: () -> Unit,
    onScanLabel: () -> Unit,
    onContribute: () -> Unit,
    onSignIn: () -> Unit,
) {
    val context = LocalContext.current
    val c = context.container
    val vm: ProductViewModel = viewModel(key = "product-$barcode") { ProductViewModel(c, barcode) }
    val state by vm.state.collectAsStateWithLifecycle()
    val account by vm.account.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var reporting by rememberSaveable { mutableStateOf(false) }
    val g = LocalGizi.current

    Screen(
        title = stringResource(R.string.product_title),
        onBack = onBack,
        snackbar = snackbar,
        actions = {
            IconButton(onClick = { vm.load(true) }) { Icon(Icons.Filled.Refresh, stringResource(R.string.action_refresh)) }
        },
    ) { padding ->
        when (val s = state) {
            ProductState.Loading -> Loading(Modifier.padding(padding), stringResource(R.string.product_loading))
            ProductState.NotFound -> EmptyState(
                stringResource(R.string.product_not_found_title), stringResource(R.string.product_not_found_body, barcode), Modifier.padding(padding),
            ) {
                PrimaryButton(stringResource(R.string.action_scan_label), onScanLabel, icon = painterResource(R.drawable.ic_label))
                if (vm.cloudEnabled) SecondaryButton(stringResource(R.string.action_add_product), onContribute)
            }
            ProductState.Offline -> EmptyState(
                stringResource(R.string.error_offline_title), stringResource(R.string.error_offline_body), Modifier.padding(padding),
            ) {
                PrimaryButton(stringResource(R.string.action_retry), { vm.load(true) })
                SecondaryButton(stringResource(R.string.action_scan_label), onScanLabel)
            }
            is ProductState.Failed -> EmptyState(
                stringResource(R.string.error_generic_title), stringResource(R.string.error_generic_body), Modifier.padding(padding),
            ) { PrimaryButton(stringResource(R.string.action_retry), { vm.load(true) }) }
            is ProductState.Found -> Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val p = s.product
                AllergenAlert(
                    s.analysis.profileContains.map(s.analyzer::allergenLabel),
                    s.analysis.profileMayContain.map(s.analyzer::allergenLabel),
                )
                Glow(Modifier.fillMaxWidth().height(220.dp)) {
                    if (p.imageUrl != null) {
                        AsyncImage(p.imageUrl, null, Modifier.size(180.dp).clip(CardShape), contentScale = ContentScale.Fit)
                    } else {
                        Icon(painterResource(R.drawable.ic_barcode), null, tint = g.ink, modifier = Modifier.size(64.dp))
                    }
                }
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(p.name.ifBlank { stringResource(R.string.product_unnamed) }, style = MaterialTheme.typography.headlineMedium,
                        color = g.ink, textAlign = TextAlign.Center)
                    if (p.brand.isNotBlank()) Text(p.brand, style = MaterialTheme.typography.bodyLarge, color = g.inkSoft, textAlign = TextAlign.Center)
                    Text(barcode, style = Tabular, color = g.muted)
                }
                p.nutrition?.per100?.let { n ->
                    val macros = listOf(
                        Triple("carbohydrates", R.string.nutrient_carbs, R.drawable.ic_leaf to g.leaf),
                        Triple("fat", R.string.nutrient_fat, R.drawable.ic_drop to g.orange),
                        Triple("sugars", R.string.nutrient_sugars, R.drawable.ic_cube to g.critical),
                    ).filter { n[it.first] != null }
                    if (macros.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        macros.forEach { (key, label, look) ->
                            MacroTile(painterResource(look.first), look.second, grams(n.getValue(key)), stringResource(label), Modifier.weight(1f))
                        }
                    }
                }
                if (p.ingredients.isBlank()) {
                    EmptyState(stringResource(R.string.product_no_ingredients_title), stringResource(R.string.product_no_ingredients_body)) {
                        PrimaryButton(stringResource(R.string.action_scan_label), onScanLabel, icon = painterResource(R.drawable.ic_label))
                    }
                }
                AnalysisPanel(s.analysis, s.analyzer::allergenLabel, onIngredient, onProfile) {
                    p.nutrition?.let { n -> LabelPanel(null) {
                        PanelHeader(stringResource(R.string.section_nutrition), trailing = stringResource(R.string.nutrition_per, n.perUnit))
                        NUTRIENT_ROWS.forEach { (key, label, unit) ->
                            n.per100[key]?.let { v ->
                                PanelRow(stringResource(label), divider = true) {
                                    Text(amount(v, unit), style = Tabular, color = g.ink)
                                }
                            }
                        }
                        n.serving?.let { PanelRow(stringResource(R.string.nutrition_serving), it, divider = false) }
                    } }
                    Disclaimer(text = stringResource(if (p.source == Source.OFF) R.string.source_off else R.string.source_gizipedia))
                    Disclaimer()
                }
                SecondaryButton(
                    stringResource(R.string.action_check_bpjph),
                    onClick = {
                        val name = p.name.ifBlank { barcode }
                        context.copyText("GiziPedia", name)
                        context.openWeb("https://bpjph.halal.go.id/cari/sertifikat?produk=" + URLEncoder.encode(name, "UTF-8"))
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.bpjph_hint), style = MaterialTheme.typography.bodySmall, color = g.inkSoft)
                if (vm.cloudEnabled) TextButton(onClick = { if (account == null) onSignIn() else reporting = true }) {
                    Text(stringResource(R.string.action_report))
                }
            }
        }
    }

    if (reporting) ReportSheet(
        onDismiss = { reporting = false },
        onSend = { reason, note ->
            scope.launch {
                val ok = vm.report(reason, note)
                reporting = false
                snackbar.showSnackbar(context.getString(if (ok) R.string.report_sent else R.string.report_failed))
            }
        },
    )
}

private fun amount(v: Double, unit: String) = String.format(Locale.forLanguageTag("id"), if (v >= 10) "%.0f %s" else "%.1f %s", v, unit)
private fun grams(v: Double) = amount(v, "g")

private val NUTRIENT_ROWS = listOf(
    Triple("energy-kcal", R.string.nutrient_energy, "kkal"),
    Triple("fat", R.string.nutrient_fat, "g"),
    Triple("saturated-fat", R.string.nutrient_saturated_fat, "g"),
    Triple("carbohydrates", R.string.nutrient_carbs, "g"),
    Triple("sugars", R.string.nutrient_sugars, "g"),
    Triple("fiber", R.string.nutrient_fiber, "g"),
    Triple("proteins", R.string.nutrient_protein, "g"),
    Triple("salt", R.string.nutrient_salt, "g"),
)

private val REPORT_REASONS = listOf(
    "composition" to R.string.report_reason_composition,
    "nutrition" to R.string.report_reason_nutrition,
    "identity" to R.string.report_reason_identity,
    "other" to R.string.report_reason_other,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportSheet(onDismiss: () -> Unit, onSend: (String, String) -> Unit) {
    var reason by rememberSaveable { mutableStateOf(REPORT_REASONS.first().first) }
    var note by rememberSaveable { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.report_title), style = MaterialTheme.typography.headlineSmall)
            REPORT_REASONS.forEach { (id, label) ->
                Row(
                    Modifier.fillMaxWidth().selectable(reason == id, role = Role.RadioButton) { reason = id }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = reason == id, onClick = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
                }
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(1000) },
                label = { Text(stringResource(R.string.report_note)) },
                supportingText = { Text(stringResource(R.string.report_note_hint)) },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            PrimaryButton(
                stringResource(R.string.action_send),
                onClick = { sending = true; onSend(reason, note) },
                enabled = note.trim().length >= 10 && !sending,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
