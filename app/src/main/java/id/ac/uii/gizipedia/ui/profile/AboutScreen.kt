package id.ac.uii.gizipedia.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.ac.uii.gizipedia.R
import id.ac.uii.gizipedia.container
import id.ac.uii.gizipedia.ui.components.LabelPanel
import id.ac.uii.gizipedia.ui.components.PanelHeader
import id.ac.uii.gizipedia.ui.components.PanelRow
import id.ac.uii.gizipedia.ui.components.Rule
import id.ac.uii.gizipedia.ui.components.Screen
import id.ac.uii.gizipedia.ui.components.openWeb
import id.ac.uii.gizipedia.ui.theme.LocalGizi
import kotlinx.coroutines.launch

/** Version, data sources and licences, the privacy policy, and a way back to the introduction. */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val c = context.container
    val set by c.rules.ruleSet.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var showFontLicense by remember { mutableStateOf(false) }
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty() }
    val g = LocalGizi.current

    Screen(stringResource(R.string.profile_about), onBack = onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            LabelPanel(stringResource(R.string.app_name)) {
                PanelRow(stringResource(R.string.about_version), version)
                PanelRow(stringResource(R.string.about_rules), stringResource(R.string.encyclopedia_draft, set.version))
                PanelRow(stringResource(R.string.about_intro_again), onClick = { scope.launch { c.prefs.setOnboarded(false) } }, divider = false)
            }
            LabelPanel(stringResource(R.string.about_sources)) {
                PanelRow(stringResource(R.string.about_off), stringResource(R.string.about_off_body), onClick = { context.openWeb("https://world.openfoodfacts.org") })
                PanelRow(stringResource(R.string.about_bpjph), stringResource(R.string.about_bpjph_body), onClick = { context.openWeb("https://bpjph.halal.go.id/cari/sertifikat") })
                PanelRow(stringResource(R.string.about_font), stringResource(R.string.about_font_body), onClick = { showFontLicense = !showFontLicense }, divider = showFontLicense)
                if (showFontLicense) {
                    val text = remember { runCatching { context.assets.open("licenses/archivo_ofl.txt").use { it.readBytes().decodeToString() } }.getOrDefault("") }
                    Text(text, style = MaterialTheme.typography.bodySmall, color = g.inkSoft, modifier = Modifier.padding(vertical = 8.dp))
                }
            }
            LabelPanel(stringResource(R.string.privacy_title)) {
                PanelHeader(stringResource(R.string.privacy_updated))
                listOf(
                    R.string.privacy_local to R.string.privacy_local_body,
                    R.string.privacy_off to R.string.privacy_off_body,
                    R.string.privacy_account to R.string.privacy_account_body,
                    R.string.privacy_photos to R.string.privacy_photos_body,
                    R.string.privacy_rights to R.string.privacy_rights_body,
                ).forEachIndexed { i, (t, b) -> PanelRow(stringResource(t), stringResource(b), divider = i < 4) }
            }
            Rule(6.dp)
            Text(stringResource(R.string.disclaimer_onboarding), style = MaterialTheme.typography.bodySmall, color = g.inkSoft)
            TextButton(onClick = onBack) { Text(stringResource(R.string.action_back)) }
        }
    }
}
