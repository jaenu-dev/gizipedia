package id.ac.uii.gizipedia.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import id.ac.uii.gizipedia.AppContainer
import id.ac.uii.gizipedia.R
import id.ac.uii.gizipedia.container
import id.ac.uii.gizipedia.domain.AllergenLevel
import id.ac.uii.gizipedia.domain.HalalLevel
import id.ac.uii.gizipedia.domain.HistoryItem
import id.ac.uii.gizipedia.domain.HistoryType
import id.ac.uii.gizipedia.ui.components.CardShape
import id.ac.uii.gizipedia.ui.components.Glow
import id.ac.uii.gizipedia.ui.components.IconTile
import id.ac.uii.gizipedia.ui.components.PillKind
import id.ac.uii.gizipedia.ui.components.SectionHeader
import id.ac.uii.gizipedia.ui.components.StatusPill
import id.ac.uii.gizipedia.ui.components.softShadow
import id.ac.uii.gizipedia.ui.scan.rememberBarcodeScan
import id.ac.uii.gizipedia.ui.theme.LocalGizi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeState(val recent: List<HistoryItem> = emptyList(), val allergens: List<String> = emptyList())

class HomeViewModel(c: AppContainer) : ViewModel() {
    val state: StateFlow<HomeState> = combine(c.prefs.history, c.prefs.allergens, c.prefs.customAllergens, c.rules.analyzer) { h, a, cu, an ->
        HomeState(h.take(8), a.map(an::allergenLabel).sorted() + cu.sorted())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())
}

@Composable
fun HomeScreen(
    onProduct: (String) -> Unit,
    onLabel: () -> Unit,
    onUnlabeled: () -> Unit,
    onSearch: () -> Unit,
    onProfile: () -> Unit,
    onHistoryItem: (HistoryItem) -> Unit,
    onAllHistory: () -> Unit,
) {
    val c = LocalContext.current.container
    val vm: HomeViewModel = viewModel { HomeViewModel(c) }
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scan = rememberBarcodeScan(onCode = onProduct, onError = { scope.launch { snackbar.showSnackbar(it) } })
    val g = LocalGizi.current

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(g.groundTop, g.ground)))) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.ic_logo_mark), null, Modifier.size(36.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, color = g.ink, modifier = Modifier.weight(1f))
                    IconTile(stringResource(R.string.tab_profile), icon = Icons.Filled.Person, onClick = onProfile)
                }
                Text(
                    buildAnnotatedString {
                        append(stringResource(R.string.home_head_1))
                        append('\n')
                        withStyle(SpanStyle(color = g.muted)) { append(stringResource(R.string.home_head_2)) }
                    },
                    style = MaterialTheme.typography.displaySmall,
                    color = g.ink,
                    modifier = Modifier.semantics { heading() },
                )
                SearchRow(onSearch, onProfile)
                ScanCard(onScan = scan.camera, onGallery = scan.gallery)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ActionCard(painterResource(R.drawable.ic_label), g.leaf, stringResource(R.string.home_scan_label),
                        stringResource(R.string.home_label_body), onLabel, Modifier.weight(1f))
                    ActionCard(painterResource(R.drawable.ic_bowl), g.orange, stringResource(R.string.home_unlabeled),
                        stringResource(R.string.home_unlabeled_body), onUnlabeled, Modifier.weight(1f))
                }
                Column {
                    SectionHeader(stringResource(R.string.home_profile_title), stringResource(R.string.action_edit), onProfile)
                    AllergyChips(state.allergens, onProfile)
                }
                SectionHeader(
                    stringResource(R.string.home_recent_title),
                    stringResource(R.string.home_see_all).takeIf { state.recent.isNotEmpty() },
                    onAllHistory,
                )
            }
            if (state.recent.isEmpty()) {
                Text(stringResource(R.string.history_empty_short), style = MaterialTheme.typography.bodyMedium, color = g.inkSoft,
                    modifier = Modifier.padding(horizontal = 20.dp))
            } else {
                LazyRow(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(state.recent, key = { it.id }) { RecentCard(it) { onHistoryItem(it) } }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun SearchRow(onSearch: () -> Unit, onFilter: () -> Unit) {
    val g = LocalGizi.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = 56.dp)
                .softShadow(CircleShape, 8.dp)
                .clip(CircleShape)
                .background(g.panel)
                .clickable(role = Role.Button, onClick = onSearch)
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, null, tint = g.muted, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.home_search_hint), style = MaterialTheme.typography.bodyLarge, color = g.muted,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(12.dp))
        IconTile(stringResource(R.string.home_allergy_filter), painter = painterResource(R.drawable.ic_tune),
            background = g.band, tint = g.onBand, onClick = onFilter, modifier = Modifier.size(56.dp))
    }
}

/** The black hero: barcode scan is the app's main move. */
@Composable
private fun ScanCard(onScan: () -> Unit, onGallery: () -> Unit) {
    val g = LocalGizi.current
    Row(
        Modifier
            .fillMaxWidth()
            .softShadow()
            .clip(CardShape)
            .background(g.band)
            .clickable(role = Role.Button, onClick = onScan)
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.home_scan_barcode), style = MaterialTheme.typography.headlineSmall, color = g.onBand)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.home_scan_body), style = MaterialTheme.typography.bodyMedium, color = g.onBand.copy(alpha = 0.72f))
            Spacer(Modifier.height(14.dp))
            Text(
                stringResource(R.string.home_gallery_short),
                style = MaterialTheme.typography.labelLarge,
                color = g.onBand,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(g.onBand.copy(alpha = 0.14f))
                    .clickable(role = Role.Button, onClick = onGallery)
                    .heightIn(min = 40.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Box(Modifier.size(72.dp).clip(CircleShape).background(g.lime), contentAlignment = Alignment.Center) {
            // Lime stays lime in both themes, so its icon is always dark.
            Icon(painterResource(R.drawable.ic_scan), null, tint = Color(0xFF1B1B1A), modifier = Modifier.size(34.dp))
        }
    }
}

@Composable
private fun ActionCard(icon: Painter, tint: Color, title: String, body: String, onClick: () -> Unit, modifier: Modifier) {
    val g = LocalGizi.current
    Column(
        modifier
            .softShadow()
            .clip(CardShape)
            .background(g.panel)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(18.dp),
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = g.ink)
        Spacer(Modifier.height(2.dp))
        Text(body, style = MaterialTheme.typography.bodySmall, color = g.muted)
    }
}

@Composable
private fun AllergyChips(allergens: List<String>, onEdit: () -> Unit) {
    val g = LocalGizi.current
    if (allergens.isEmpty()) {
        Text(stringResource(R.string.home_profile_empty), style = MaterialTheme.typography.bodyMedium, color = g.inkSoft,
            modifier = Modifier.clickable(role = Role.Button, onClick = onEdit).padding(vertical = 8.dp))
        return
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        allergens.forEach {
            Text(it, style = MaterialTheme.typography.labelLarge, color = g.ink,
                modifier = Modifier.clip(CircleShape).background(g.panel).padding(horizontal = 16.dp, vertical = 10.dp))
        }
    }
}

/** Floating "last checked" card: picture (or type icon) on a soft glow, name, status. */
@Composable
private fun RecentCard(item: HistoryItem, onClick: () -> Unit) {
    val g = LocalGizi.current
    Column(
        Modifier
            .width(172.dp)
            .softShadow()
            .clip(CardShape)
            .background(g.panel)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(12.dp),
    ) {
        Glow(Modifier.fillMaxWidth().height(112.dp)) {
            if (item.imageUrl != null) {
                AsyncImage(item.imageUrl, null, Modifier.size(96.dp).clip(CardShape), contentScale = ContentScale.Fit)
            } else {
                Icon(painterResource(typeIcon(item.type)), null, tint = g.ink, modifier = Modifier.size(40.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(item.title, style = MaterialTheme.typography.titleMedium, color = g.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.heightIn(min = 44.dp))
        Spacer(Modifier.height(8.dp))
        when {
            item.allergen == AllergenLevel.CONTAINS -> StatusPill(stringResource(R.string.pill_allergen), PillKind.CRITICAL)
            item.halal == HalalLevel.HARAM -> StatusPill(stringResource(R.string.pill_haram), PillKind.CRITICAL)
            item.halal == HalalLevel.CHECK -> StatusPill(stringResource(R.string.pill_check), PillKind.CHECK)
            else -> StatusPill(stringResource(typeLabel(item.type)), PillKind.INFO)
        }
    }
}

private fun typeIcon(t: HistoryType) = when (t) {
    HistoryType.BARCODE -> R.drawable.ic_barcode
    HistoryType.LABEL -> R.drawable.ic_label
    HistoryType.UNLABELED -> R.drawable.ic_bowl
}

private fun typeLabel(t: HistoryType) = when (t) {
    HistoryType.BARCODE -> R.string.history_type_barcode
    HistoryType.LABEL -> R.string.history_type_label
    HistoryType.UNLABELED -> R.string.history_type_unlabeled
}
