package id.ac.uii.gizipedia.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.ac.uii.gizipedia.R
import id.ac.uii.gizipedia.container
import id.ac.uii.gizipedia.ui.components.LabelPanel
import id.ac.uii.gizipedia.ui.components.PanelHeader
import id.ac.uii.gizipedia.ui.components.PanelRow
import id.ac.uii.gizipedia.ui.components.PrimaryButton
import id.ac.uii.gizipedia.ui.components.Rule
import id.ac.uii.gizipedia.ui.profile.AllergenPicker
import id.ac.uii.gizipedia.ui.profile.ProfileViewModel
import id.ac.uii.gizipedia.ui.theme.LocalGizi

/** S-01: three short pages, a required consent, then an optional allergy profile. */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val c = LocalContext.current.container
    val profile: ProfileViewModel = viewModel { ProfileViewModel(c) }
    val state by profile.state.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableIntStateOf(0) }
    var agreed by rememberSaveable { mutableStateOf(false) }
    val g = LocalGizi.current

    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(g.groundTop, g.ground))).navigationBarsPadding().imePadding()) {
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 24.dp)) {
            Text(
                buildAnnotatedString {
                    append(stringResource(R.string.app_name))
                    append('\n')
                    withStyle(SpanStyle(color = g.muted, fontSize = MaterialTheme.typography.headlineSmall.fontSize)) { append(stringResource(R.string.tagline)) }
                },
                style = MaterialTheme.typography.displaySmall,
                color = g.ink,
            )
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (page) {
                0 -> LabelPanel(stringResource(R.string.onb_1_title)) {
                    PanelRow(stringResource(R.string.onb_1_row1), stringResource(R.string.onb_1_row1_body))
                    PanelRow(stringResource(R.string.onb_1_row2), stringResource(R.string.onb_1_row2_body))
                    PanelRow(stringResource(R.string.onb_1_row3), stringResource(R.string.onb_1_row3_body), divider = false)
                }
                1 -> LabelPanel(stringResource(R.string.onb_2_title)) {
                    PanelHeader(stringResource(R.string.onb_2_header))
                    Text(stringResource(R.string.disclaimer_onboarding), style = MaterialTheme.typography.bodyLarge, color = g.ink,
                        modifier = Modifier.padding(vertical = 8.dp))
                    Rule()
                    Row(
                        Modifier.fillMaxWidth().toggleable(agreed, role = Role.Checkbox) { agreed = it }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = agreed, onCheckedChange = null)
                        Text(stringResource(R.string.onb_agree), style = MaterialTheme.typography.titleMedium, color = g.ink, modifier = Modifier.padding(start = 8.dp))
                    }
                }
                else -> LabelPanel(stringResource(R.string.onb_3_title)) {
                    Text(stringResource(R.string.profile_allergy_body), style = MaterialTheme.typography.bodyMedium, color = g.inkSoft, modifier = Modifier.padding(vertical = 8.dp))
                    AllergenPicker(state, { profile.toggle(it) }, { profile.addCustom(it) }, { profile.removeCustom(it) })
                }
            }
        }
        Column(Modifier.padding(20.dp)) {
            PrimaryButton(
                stringResource(
                    when (page) {
                        0 -> R.string.onb_next
                        1 -> R.string.onb_agree_next
                        else -> R.string.onb_start
                    }
                ),
                onClick = { if (page < 2) page++ else onDone() },
                modifier = Modifier.fillMaxWidth(),
                enabled = page != 1 || agreed,
            )
            Spacer(Modifier.height(4.dp))
            if (page == 2) TextButton(onClick = onDone, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(stringResource(R.string.onb_skip_profile))
            }
            if (page == 1) TextButton(onClick = { page = 0 }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(stringResource(R.string.action_back))
            }
        }
    }
}
