package id.ac.uii.gizipedia.ui.history

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import id.ac.uii.gizipedia.domain.AllergenLevel
import id.ac.uii.gizipedia.domain.HalalLevel
import id.ac.uii.gizipedia.domain.HistoryItem
import id.ac.uii.gizipedia.domain.HistoryType
import id.ac.uii.gizipedia.ui.components.ConfirmDialog
import id.ac.uii.gizipedia.ui.components.EmptyState
import id.ac.uii.gizipedia.ui.components.LabelPanel
import id.ac.uii.gizipedia.ui.components.PanelRow
import id.ac.uii.gizipedia.ui.components.PillKind
import id.ac.uii.gizipedia.ui.components.PrimaryButton
import id.ac.uii.gizipedia.ui.components.Screen
import id.ac.uii.gizipedia.ui.components.StatusPill
import id.ac.uii.gizipedia.ui.theme.LocalGizi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HistoryViewModel(private val c: AppContainer) : ViewModel() {
    val items: StateFlow<List<HistoryItem>?> = c.prefs.history.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    fun remove(item: HistoryItem) = viewModelScope.launch { c.prefs.removeHistory(item.id) }
    fun restore(item: HistoryItem) = viewModelScope.launch { c.prefs.restoreHistory(item) }
    fun clear() = viewModelScope.launch { c.prefs.clearHistory() }
}

@Composable
fun HistoryScreen(onOpen: (HistoryItem) -> Unit, onHome: () -> Unit) {
    val c = LocalContext.current.container
    val vm: HistoryViewModel = viewModel { HistoryViewModel(c) }
    val items by vm.items.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var confirmClear by remember { mutableStateOf(false) }
    val removed = stringResource(R.string.history_removed)
    val undo = stringResource(R.string.action_undo)

    Screen(
        title = stringResource(R.string.tab_history),
        snackbar = snackbar,
        actions = {
            if (!items.isNullOrEmpty()) TextButton(onClick = { confirmClear = true }) {
                Text(stringResource(R.string.history_clear_all), color = LocalGizi.current.ink)
            }
        },
    ) { padding ->
        val list = items
        when {
            list == null -> Unit
            list.isEmpty() -> EmptyState(
                stringResource(R.string.history_empty_title), stringResource(R.string.history_empty_body), Modifier.padding(padding),
            ) { PrimaryButton(stringResource(R.string.history_go_scan), onHome) }
            else -> LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                item {
                    LabelPanel(title = null) {
                        list.forEachIndexed { i, entry ->
                            HistoryRow(entry, onClick = { onOpen(entry) }, divider = i < list.lastIndex) {
                                IconButton(onClick = {
                                    vm.remove(entry)
                                    scope.launch {
                                        val r = snackbar.showSnackbar(removed, undo, duration = SnackbarDuration.Short)
                                        if (r == SnackbarResult.ActionPerformed) vm.restore(entry)
                                    }
                                }) { Icon(Icons.Filled.Delete, stringResource(R.string.history_remove_one, entry.title)) }
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirmClear) ConfirmDialog(
        stringResource(R.string.history_clear_title), stringResource(R.string.history_clear_body),
        stringResource(R.string.history_clear_all), vm::clear,
    ) { confirmClear = false }
}

/** One ruled row: what was checked, when, and its indication. */
@Composable
fun HistoryRow(item: HistoryItem, onClick: () -> Unit, divider: Boolean = true, trailing: (@Composable () -> Unit)? = null) {
    val when_ = DateUtils.getRelativeTimeSpanString(item.id).toString()
    val type = stringResource(
        when (item.type) {
            HistoryType.BARCODE -> R.string.history_type_barcode
            HistoryType.LABEL -> R.string.history_type_label
            HistoryType.UNLABELED -> R.string.history_type_unlabeled
        }
    )
    PanelRow(label = item.title, detail = "$type · $when_", onClick = onClick, divider = divider) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (item.allergen == AllergenLevel.CONTAINS) StatusPill(stringResource(R.string.pill_allergen), PillKind.CRITICAL)
            when (item.halal) {
                HalalLevel.HARAM -> StatusPill(stringResource(R.string.pill_haram), PillKind.CRITICAL)
                HalalLevel.CHECK -> StatusPill(stringResource(R.string.pill_check), PillKind.CHECK)
                else -> Unit
            }
            if (item.type == HistoryType.UNLABELED) Icon(painterResource(R.drawable.ic_bowl), null, Modifier.size(20.dp), tint = LocalGizi.current.inkSoft)
            trailing?.invoke()
        }
    }
}
