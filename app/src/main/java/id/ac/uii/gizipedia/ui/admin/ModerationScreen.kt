package id.ac.uii.gizipedia.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import id.ac.uii.gizipedia.AppContainer
import id.ac.uii.gizipedia.R
import id.ac.uii.gizipedia.container
import id.ac.uii.gizipedia.data.Contribution
import id.ac.uii.gizipedia.data.Report
import id.ac.uii.gizipedia.ui.account.authMessage
import id.ac.uii.gizipedia.ui.components.CategoryPill
import id.ac.uii.gizipedia.ui.components.EmptyState
import id.ac.uii.gizipedia.ui.components.HalalIndication
import id.ac.uii.gizipedia.ui.components.LabelPanel
import id.ac.uii.gizipedia.ui.components.Loading
import id.ac.uii.gizipedia.ui.components.PanelHeader
import id.ac.uii.gizipedia.ui.components.PanelRow
import id.ac.uii.gizipedia.ui.components.PrimaryButton
import id.ac.uii.gizipedia.ui.components.Screen
import id.ac.uii.gizipedia.ui.components.SecondaryButton
import id.ac.uii.gizipedia.ui.theme.LocalGizi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class ModerationViewModel(private val c: AppContainer) : ViewModel() {
    val allowed = MutableStateFlow<Boolean?>(null)
    val contributions = MutableStateFlow<List<Contribution>>(emptyList())
    val reports = MutableStateFlow<List<Report>>(emptyList())
    val message = MutableStateFlow<Int?>(null)
    val analyzer get() = c.rules.analyzer.value

    init { load() }

    fun load() = viewModelScope.launch {
        // The screen hides itself for non-admins; Firestore rules enforce it regardless.
        val admin = runCatching { c.cloud.isAdmin() }.getOrDefault(false)
        allowed.value = admin
        if (!admin) return@launch
        runCatching {
            contributions.value = c.cloud.pendingContributions()
            reports.value = c.cloud.openReports()
        }.onFailure { message.value = authMessage(it) }
    }

    suspend fun photo(id: String, kind: String): ByteArray? = runCatching { c.cloud.photo(id, kind) }.getOrNull()

    private fun act(block: suspend () -> Unit) = viewModelScope.launch {
        runCatching { block() }.onSuccess { message.value = R.string.moderation_saved; load() }.onFailure { message.value = authMessage(it) }
    }

    fun approve(item: Contribution, name: String, brand: String, ingredients: String) = act { c.cloud.approve(item, name, brand, ingredients) }
    fun reject(item: Contribution, reason: String) = act { c.cloud.reject(item, reason) }
    fun resolve(r: Report) = act { c.cloud.resolveReport(r.id) }
}

@Composable
fun ModerationScreen(onBack: () -> Unit, onProduct: (String) -> Unit) {
    val context = LocalContext.current
    val c = context.container
    val vm: ModerationViewModel = viewModel { ModerationViewModel(c) }
    val allowed by vm.allowed.collectAsStateWithLifecycle()
    val items by vm.contributions.collectAsStateWithLifecycle()
    val reports by vm.reports.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(0) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(context.getString(it)); vm.message.value = null } }

    Screen(stringResource(R.string.profile_moderation), onBack = onBack, snackbar = snackbar) { padding ->
        when (allowed) {
            null -> Loading(Modifier.padding(padding))
            false -> EmptyState(stringResource(R.string.moderation_denied_title), stringResource(R.string.moderation_denied_body), Modifier.padding(padding))
            true -> Column(Modifier.fillMaxSize().padding(padding)) {
                PrimaryTabRow(selectedTabIndex = tab) {
                    Tab(tab == 0, { tab = 0 }, text = { Text(stringResource(R.string.moderation_tab_contrib, items.size)) })
                    Tab(tab == 1, { tab = 1 }, text = { Text(stringResource(R.string.moderation_tab_reports, reports.size)) })
                }
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (tab == 0) {
                        if (items.isEmpty()) EmptyState(stringResource(R.string.moderation_empty), null)
                        items.forEach { ContributionCard(it, vm) }
                    } else {
                        if (reports.isEmpty()) EmptyState(stringResource(R.string.moderation_empty), null)
                        reports.forEach { r ->
                            LabelPanel(r.barcode) {
                                PanelRow(stringResource(R.string.moderation_report_reason), r.reason)
                                PanelRow(stringResource(R.string.moderation_report_note), r.note, divider = false)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { onProduct(r.barcode) }) { Text(stringResource(R.string.moderation_open_product)) }
                                    TextButton(onClick = { vm.resolve(r) }) { Text(stringResource(R.string.moderation_mark_done)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContributionCard(item: Contribution, vm: ModerationViewModel) {
    val g = LocalGizi.current
    var name by rememberSaveable(item.id) { mutableStateOf(item.name) }
    var brand by rememberSaveable(item.id) { mutableStateOf(item.brand) }
    var ingredients by rememberSaveable(item.id) { mutableStateOf(item.ingredients) }
    var rejecting by remember { mutableStateOf(false) }
    val analysis = remember(ingredients) { vm.analyzer.analyze(ingredients, emptySet()) }

    LabelPanel(item.barcode) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item.photos.forEach { kind ->
                val bytes by produceState<ByteArray?>(null, item.id, kind) { value = vm.photo(item.id, kind) }
                AsyncImage(bytes, null, Modifier.size(140.dp).background(g.ground), contentScale = ContentScale.Fit)
            }
        }
        PanelHeader(stringResource(R.string.moderation_check_data))
        OutlinedTextField(name, { name = it.take(120) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.contrib_name)) })
        OutlinedTextField(brand, { brand = it.take(80) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.contrib_brand)) })
        OutlinedTextField(ingredients, { ingredients = it.take(4000) }, Modifier.fillMaxWidth(), minLines = 4, label = { Text(stringResource(R.string.contrib_ingredients)) })
        if (item.note.isNotBlank()) PanelRow(stringResource(R.string.contrib_note), item.note)
        PanelHeader(stringResource(R.string.moderation_engine_preview))
        HalalIndication(analysis.halal)
        analysis.critical.distinctBy { it.ruleId }.forEach { f -> PanelRow(f.label, f.matched) { CategoryPill(f.category) } }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton(stringResource(R.string.moderation_approve), { vm.approve(item, name, brand, ingredients) }, Modifier.weight(1f),
                enabled = name.isNotBlank() && ingredients.isNotBlank())
            SecondaryButton(stringResource(R.string.moderation_reject), { rejecting = true }, Modifier.weight(1f))
        }
        Text(stringResource(R.string.moderation_approve_note), style = MaterialTheme.typography.bodySmall, color = g.inkSoft)
    }

    if (rejecting) {
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejecting = false },
            title = { Text(stringResource(R.string.moderation_reject_title)) },
            text = { OutlinedTextField(reason, { reason = it.take(200) }, label = { Text(stringResource(R.string.moderation_reject_reason)) }) },
            confirmButton = {
                TextButton(onClick = { vm.reject(item, reason); rejecting = false }, enabled = reason.trim().length >= 5) {
                    Text(stringResource(R.string.moderation_reject))
                }
            },
            dismissButton = { TextButton(onClick = { rejecting = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}
