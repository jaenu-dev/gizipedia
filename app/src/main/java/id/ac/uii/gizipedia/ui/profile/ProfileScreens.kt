package id.ac.uii.gizipedia.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import id.ac.uii.gizipedia.AppContainer
import id.ac.uii.gizipedia.R
import id.ac.uii.gizipedia.container
import id.ac.uii.gizipedia.data.Account
import id.ac.uii.gizipedia.domain.AllergenGroup
import id.ac.uii.gizipedia.ui.components.ConfirmDialog
import id.ac.uii.gizipedia.ui.components.LabelPanel
import id.ac.uii.gizipedia.ui.components.PanelHeader
import id.ac.uii.gizipedia.ui.components.PanelRow
import id.ac.uii.gizipedia.ui.components.Rule
import id.ac.uii.gizipedia.ui.components.Screen
import id.ac.uii.gizipedia.ui.theme.LocalGizi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProfileState(
    val groups: List<AllergenGroup> = emptyList(),
    val selected: Set<String> = emptySet(),
    val custom: Set<String> = emptySet(),
    val account: Account? = null,
)

class ProfileViewModel(private val c: AppContainer) : ViewModel() {
    val cloudEnabled = c.cloud.enabled
    val isAdmin = MutableStateFlow(false)
    val state: StateFlow<ProfileState> =
        combine(c.rules.ruleSet, c.prefs.allergens, c.prefs.customAllergens, c.cloud.account) { set, sel, cu, acc ->
            ProfileState(set.allergens, sel, cu, acc)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileState())

    init {
        viewModelScope.launch {
            c.cloud.account.collect { acc -> isAdmin.value = acc != null && runCatching { c.cloud.isAdmin() }.getOrDefault(false) }
        }
    }

    fun toggle(id: String) = viewModelScope.launch {
        val s = state.value.selected
        c.prefs.setAllergens(if (id in s) s - id else s + id)
    }

    fun addCustom(word: String) = viewModelScope.launch {
        val w = word.trim().take(30)
        if (w.length >= 2) c.prefs.setCustomAllergens(state.value.custom + w)
    }

    fun removeCustom(word: String) = viewModelScope.launch { c.prefs.setCustomAllergens(state.value.custom - word) }
    fun signOut() = c.cloud.signOut()
    fun clearHistory() = viewModelScope.launch { c.prefs.clearHistory() }
    fun clearLocal() = viewModelScope.launch { c.prefs.clearLocalData() }
}

/** Allergen chips; shared by onboarding and the profile tab. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AllergenPicker(state: ProfileState, onToggle: (String) -> Unit, onAdd: (String) -> Unit, onRemove: (String) -> Unit) {
    var word by rememberSaveable { mutableStateOf("") }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        state.groups.forEach { g ->
            val on = g.id in state.selected
            FilterChip(
                selected = on,
                onClick = { onToggle(g.id) },
                label = { Text(g.label) },
                leadingIcon = if (on) ({ Icon(Icons.Filled.Check, null) }) else null,
            )
        }
        state.custom.sorted().forEach { w ->
            InputChip(
                selected = true,
                onClick = { onRemove(w) },
                label = { Text(w) },
                trailingIcon = { Icon(Icons.Filled.Close, stringResource(R.string.action_remove_named, w)) },
            )
        }
    }
    Row {
        OutlinedTextField(
            value = word,
            onValueChange = { word = it.take(30) },
            label = { Text(stringResource(R.string.profile_custom_label)) },
            supportingText = { Text(stringResource(R.string.profile_custom_hint)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onAdd(word); word = "" }),
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = { onAdd(word); word = "" }, enabled = word.trim().length >= 2, modifier = Modifier.padding(top = 8.dp)) {
            Text(stringResource(R.string.action_add))
        }
    }
}

@Composable
fun ProfileScreen(
    onSignIn: () -> Unit,
    onContributions: () -> Unit,
    onModeration: () -> Unit,
    onDeleteAccount: () -> Unit,
    onAbout: () -> Unit,
) {
    val c = LocalContext.current.container
    val vm: ProfileViewModel = viewModel { ProfileViewModel(c) }
    val state by vm.state.collectAsStateWithLifecycle()
    val admin by vm.isAdmin.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf<String?>(null) }
    val g = LocalGizi.current

    Screen(stringResource(R.string.tab_profile)) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LabelPanel(stringResource(R.string.profile_allergy_title)) {
                Text(stringResource(R.string.profile_allergy_body), style = MaterialTheme.typography.bodyMedium, color = g.inkSoft,
                    modifier = Modifier.padding(vertical = 8.dp))
                AllergenPicker(state, { vm.toggle(it) }, { vm.addCustom(it) }, { vm.removeCustom(it) })
            }

            LabelPanel(stringResource(R.string.profile_account_title)) {
                val acc = state.account
                when {
                    !vm.cloudEnabled -> PanelRow(stringResource(R.string.profile_account_unavailable), stringResource(R.string.profile_account_unavailable_body), divider = false)
                    acc == null -> {
                        Text(stringResource(R.string.profile_account_why), style = MaterialTheme.typography.bodyMedium, color = g.inkSoft, modifier = Modifier.padding(vertical = 8.dp))
                        PanelRow(stringResource(R.string.profile_sign_in), onClick = onSignIn, divider = false)
                    }
                    else -> {
                        PanelRow(acc.email, stringResource(if (admin) R.string.profile_role_admin else R.string.profile_role_user))
                        PanelRow(stringResource(R.string.profile_my_contributions), onClick = onContributions)
                        if (admin) PanelRow(stringResource(R.string.profile_moderation), onClick = onModeration)
                        PanelRow(stringResource(R.string.profile_sign_out), onClick = { vm.signOut() })
                        PanelRow(stringResource(R.string.profile_delete_account), stringResource(R.string.profile_delete_account_body), onClick = onDeleteAccount, divider = false)
                    }
                }
            }

            LabelPanel(stringResource(R.string.profile_data_title)) {
                PanelHeader(stringResource(R.string.profile_data_body))
                PanelRow(stringResource(R.string.profile_clear_history), onClick = { confirm = "history" })
                PanelRow(stringResource(R.string.profile_clear_local), stringResource(R.string.profile_clear_local_body), onClick = { confirm = "local" })
                Rule(6.dp)
                PanelRow(stringResource(R.string.profile_about), onClick = onAbout, divider = false)
            }
        }
    }

    when (confirm) {
        "history" -> ConfirmDialog(
            stringResource(R.string.history_clear_title), stringResource(R.string.history_clear_body),
            stringResource(R.string.history_clear_all), { vm.clearHistory() },
        ) { confirm = null }
        "local" -> ConfirmDialog(
            stringResource(R.string.profile_clear_local), stringResource(R.string.profile_clear_local_confirm),
            stringResource(R.string.action_delete), { vm.clearLocal() },
        ) { confirm = null }
    }
}
