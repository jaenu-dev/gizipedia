package id.ac.uii.gizipedia.ui.result

import id.ac.uii.gizipedia.ui.components.Glow
import id.ac.uii.gizipedia.ui.components.CardShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.clickable
import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import id.ac.uii.gizipedia.domain.Analysis
import id.ac.uii.gizipedia.domain.Analyzer
import id.ac.uii.gizipedia.domain.HistoryItem
import id.ac.uii.gizipedia.domain.HistoryType
import id.ac.uii.gizipedia.ui.components.AllergenAlert
import id.ac.uii.gizipedia.ui.components.Disclaimer
import id.ac.uii.gizipedia.ui.components.LabelPanel
import id.ac.uii.gizipedia.ui.components.Loading
import id.ac.uii.gizipedia.ui.components.PanelHeader
import id.ac.uii.gizipedia.ui.components.PrimaryButton
import id.ac.uii.gizipedia.ui.components.Screen
import id.ac.uii.gizipedia.ui.components.SecondaryButton
import id.ac.uii.gizipedia.ui.scan.readText
import id.ac.uii.gizipedia.ui.scan.rememberPhotoCapture
import id.ac.uii.gizipedia.ui.theme.LocalGizi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LabelStep { CAPTURE, READING, EDIT, RESULT }

class LabelViewModel(private val c: AppContainer, private val app: Context, val barcode: String?, historyId: Long?) : ViewModel() {
    val step = MutableStateFlow(LabelStep.CAPTURE)
    val text = MutableStateFlow("")
    val message = MutableStateFlow<Int?>(null)
    val cloudEnabled = c.cloud.enabled

    val analysis: StateFlow<Pair<Analysis, Analyzer>?> =
        combine(step, text, c.prefs.allergens, c.prefs.customAllergens, c.rules.analyzer) { s, t, p, cu, an ->
            if (s == LabelStep.RESULT) an.analyze(t, p, cu) to an else null
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        if (historyId != null) viewModelScope.launch {
            c.prefs.historyItem(historyId)?.let {
                text.value = it.ref
                step.value = LabelStep.RESULT
            }
        }
    }

    fun onPhoto(uri: Uri) = viewModelScope.launch {
        step.value = LabelStep.READING
        val read = runCatching { readText(app, uri) }.getOrNull()
        when {
            read == null -> { message.value = R.string.label_ocr_failed; step.value = LabelStep.CAPTURE }
            read.trim().length < 10 -> { message.value = R.string.label_ocr_too_little; step.value = LabelStep.CAPTURE }
            else -> { text.value = read.trim().take(MAX_TEXT); step.value = LabelStep.EDIT }
        }
    }

    fun typeManually() { step.value = LabelStep.EDIT }
    fun edit() { step.value = LabelStep.EDIT }
    fun retake() { step.value = LabelStep.CAPTURE }
    fun setText(value: String) { text.value = value.take(MAX_TEXT) }

    fun analyze() = viewModelScope.launch {
        val t = text.value.trim()
        if (t.isEmpty()) return@launch
        step.value = LabelStep.RESULT
        val a = c.rules.analyzer.value.analyze(t, c.prefs.allergens.first(), c.prefs.customAllergens.first())
        val title = app.getString(R.string.label_history_title, t.lineSequence().first().take(40))
        c.prefs.addHistory(HistoryItem(System.currentTimeMillis(), HistoryType.LABEL, title, t, a.halal, a.allergen))
    }

    /** Hands the read composition to the contribution form. */
    fun draftForContribution() { c.draftIngredients = text.value }

    companion object {
        const val MAX_TEXT = 4000
    }
}

@Composable
fun LabelScreen(
    barcode: String?,
    historyId: Long?,
    onBack: () -> Unit,
    onIngredient: (String) -> Unit,
    onProfile: () -> Unit,
    onContribute: (String) -> Unit,
) {
    val context = LocalContext.current
    val c = context.container
    val vm: LabelViewModel = viewModel(key = "label-$barcode-$historyId") { LabelViewModel(c, context.applicationContext, barcode, historyId) }
    val step by vm.step.collectAsStateWithLifecycle()
    val text by vm.text.collectAsStateWithLifecycle()
    val result by vm.analysis.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val photo = rememberPhotoCapture(onPhoto = { vm.onPhoto(it) }, onError = { scope.launch { snackbar.showSnackbar(it) } })
    val g = LocalGizi.current

    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(context.getString(it)); vm.message.value = null }
    }

    Screen(stringResource(R.string.label_title), onBack = onBack, snackbar = snackbar) { padding ->
        if (step == LabelStep.READING) Loading(Modifier.padding(padding), stringResource(R.string.label_reading)) else Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (step) {
                LabelStep.CAPTURE, LabelStep.READING -> {
                    ScanFrame(photo.camera)
                    LabelPanel(stringResource(R.string.label_howto_title)) {
                        PanelHeader(stringResource(R.string.label_howto_subtitle))
                        listOf(R.string.label_tip_1, R.string.label_tip_2, R.string.label_tip_3).forEachIndexed { i, tip ->
                            Text("${i + 1}. " + stringResource(tip), style = MaterialTheme.typography.bodyLarge, color = g.ink, modifier = Modifier.padding(vertical = 6.dp))
                        }
                    }
                    PrimaryButton(stringResource(R.string.label_take_photo), photo.camera, Modifier.fillMaxWidth().heightIn(min = 64.dp), icon = painterResource(R.drawable.ic_camera))
                    SecondaryButton(stringResource(R.string.label_from_gallery), photo.gallery, Modifier.fillMaxWidth(), icon = painterResource(R.drawable.ic_gallery))
                    TextButton(onClick = vm::typeManually) { Text(stringResource(R.string.label_type_manually)) }
                }
                LabelStep.EDIT -> {
                    Text(stringResource(R.string.label_edit_title), style = MaterialTheme.typography.headlineSmall, color = g.ink)
                    Text(stringResource(R.string.label_edit_body), style = MaterialTheme.typography.bodyMedium, color = g.inkSoft)
                    OutlinedTextField(
                        value = text,
                        onValueChange = vm::setText,
                        label = { Text(stringResource(R.string.label_text_field)) },
                        minLines = 6,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    PrimaryButton(stringResource(R.string.label_analyze), { vm.analyze() }, Modifier.fillMaxWidth(), enabled = text.isNotBlank())
                    TextButton(onClick = vm::retake) { Text(stringResource(R.string.label_retake)) }
                }
                LabelStep.RESULT -> result?.let { (a, an) ->
                    AllergenAlert(a.profileContains.map(an::allergenLabel), a.profileMayContain.map(an::allergenLabel))
                    AnalysisPanel(a, an::allergenLabel, onIngredient, onProfile) { Disclaimer() }
                    SecondaryButton(stringResource(R.string.label_edit_text), vm::edit, Modifier.fillMaxWidth())
                    if (vm.barcode != null && vm.cloudEnabled) {
                        PrimaryButton(stringResource(R.string.action_add_product), {
                            vm.draftForContribution()
                            onContribute(vm.barcode)
                        }, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

/** Lime corner brackets around the composition, like a camera finder; tapping it opens the camera. */
@Composable
private fun ScanFrame(onClick: () -> Unit) {
    val g = LocalGizi.current
    Glow(
        Modifier
            .fillMaxWidth()
            .aspectRatio(4f / 3f)
            .clip(CardShape)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.label_take_photo), onClick = onClick)
            .drawWithContent {
                drawContent()
                val inset = 20.dp.toPx()
                val arm = 36.dp.toPx()
                val stroke = Stroke(5.dp.toPx(), cap = StrokeCap.Round)
                val (l, t, r, b) = listOf(inset, inset, size.width - inset, size.height - inset)
                listOf(
                    Triple(Offset(l, t + arm), Offset(l, t), Offset(l + arm, t)),
                    Triple(Offset(r - arm, t), Offset(r, t), Offset(r, t + arm)),
                    Triple(Offset(r, b - arm), Offset(r, b), Offset(r - arm, b)),
                    Triple(Offset(l + arm, b), Offset(l, b), Offset(l, b - arm)),
                ).forEach { (a, corner, c) ->
                    drawPath(Path().apply { moveTo(a.x, a.y); lineTo(corner.x, corner.y); lineTo(c.x, c.y) }, g.lime, style = stroke)
                }
            },
    ) {
        Icon(painterResource(R.drawable.ic_label), null, tint = g.ink, modifier = Modifier.size(56.dp))
    }
}

