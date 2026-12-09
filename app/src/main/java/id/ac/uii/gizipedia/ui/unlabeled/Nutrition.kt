package id.ac.uii.gizipedia.ui.unlabeled

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import id.ac.uii.gizipedia.R
import id.ac.uii.gizipedia.container
import id.ac.uii.gizipedia.data.Images
import id.ac.uii.gizipedia.domain.FoodGuess
import id.ac.uii.gizipedia.domain.FoodItem
import id.ac.uii.gizipedia.domain.Nutrients
import id.ac.uii.gizipedia.domain.NutritionSource
import id.ac.uii.gizipedia.ui.components.Disclaimer
import id.ac.uii.gizipedia.ui.components.LabelPanel
import id.ac.uii.gizipedia.ui.components.Loading
import id.ac.uii.gizipedia.ui.components.PanelHeader
import id.ac.uii.gizipedia.ui.components.PanelRow
import id.ac.uii.gizipedia.ui.components.PillKind
import id.ac.uii.gizipedia.ui.components.PrimaryButton
import id.ac.uii.gizipedia.ui.components.Rule
import id.ac.uii.gizipedia.ui.components.Screen
import id.ac.uii.gizipedia.ui.components.SecondaryButton
import id.ac.uii.gizipedia.ui.components.StatusPill
import id.ac.uii.gizipedia.ui.scan.rememberPhotoCapture
import id.ac.uii.gizipedia.ui.theme.LocalGizi
import id.ac.uii.gizipedia.ui.theme.Tabular
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/** One line of a plate: grams times nutrients per 100 g; [fromSource] is false for an AI estimate. */
data class Portion(val name: String, val grams: Int, val per100: Nutrients, val fromSource: Boolean)

/**
 * Nutrition estimate UI on top of the teammate's [NutritionSource] (TKPI). Numbers come from the source,
 * never from the UI; the user picks items and grams.
 */
@Composable
fun NutritionEstimator(source: NutritionSource, initial: List<Portion> = emptyList()) {
    val g = LocalGizi.current
    val portions = remember(initial) { mutableStateListOf<Portion>().apply { addAll(initial) } }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<FoodItem>>(emptyList()) }

    LaunchedEffect(query) {
        if (query.trim().length < 2) { results = emptyList(); return@LaunchedEffect }
        delay(300)
        results = runCatching { source.search(query.trim(), 6) }.getOrDefault(emptyList())
    }

    LabelPanel(stringResource(R.string.nutrition_estimate_title)) {
        OutlinedTextField(query, { query = it.take(60) }, Modifier.fillMaxWidth().padding(vertical = 6.dp),
            label = { Text(stringResource(R.string.nutrition_search)) }, singleLine = true)
        results.forEach { item ->
            PanelRow(item.name, stringResource(R.string.nutrition_add_hint), onClick = {
                portions += Portion(item.name, 100, item.per100g, true)
                query = ""
            })
        }
        if (portions.isNotEmpty()) {
            Rule(6.dp)
            PanelHeader(stringResource(R.string.nutrition_portions), trailing = stringResource(R.string.nutrition_grams))
            portions.forEachIndexed { i, p ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(p.name, style = MaterialTheme.typography.titleMedium, color = g.ink)
                        if (!p.fromSource) StatusPill(stringResource(R.string.nutrition_ai_estimate), PillKind.CHECK)
                    }
                    OutlinedTextField(
                        value = p.grams.toString(),
                        onValueChange = { v -> v.filter(Char::isDigit).take(4).toIntOrNull()?.let { portions[i] = p.copy(grams = it.coerceIn(1, 1500)) } },
                        modifier = Modifier.width(96.dp),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        suffix = { Text("g") },
                    )
                    IconButton(onClick = { portions.removeAt(i) }) { Icon(Icons.Filled.Close, stringResource(R.string.action_remove)) }
                }
                Rule()
            }
            val total = portions.fold(Nutrients.ZERO) { acc, p -> acc + p.per100.forGrams(p.grams) }
            Rule(6.dp)
            PanelHeader(stringResource(R.string.nutrition_total))
            NutrientLine(stringResource(R.string.nutrient_energy), total.kcal, "kkal")
            NutrientLine(stringResource(R.string.nutrient_protein), total.proteinG, "g")
            NutrientLine(stringResource(R.string.nutrient_fat), total.fatG, "g")
            NutrientLine(stringResource(R.string.nutrient_carbs), total.carbG, "g", divider = false)
        }
        Disclaimer(text = stringResource(R.string.estimate_label))
    }
}

@Composable
private fun NutrientLine(label: String, value: Double, unit: String, divider: Boolean = true) {
    PanelRow(label, divider = divider) {
        Text(String.format(Locale.forLanguageTag("id"), "%.0f %s", value, unit), style = Tabular, color = LocalGizi.current.ink)
    }
}

/** S-18: photo -> recognizer -> confirm dish -> portions. Shown only when AppContainer.foodPhoto is set. */
@Composable
fun FoodPhotoScreen(onBack: () -> Unit, onCategory: (String) -> Unit) {
    val context = LocalContext.current
    val c = context.container
    val recognizer = c.foodPhoto ?: return
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var guess by remember { mutableStateOf<FoodGuess?>(null) }
    var chosen by remember { mutableStateOf<String?>(null) }
    var portions by remember { mutableStateOf<List<Portion>>(emptyList()) }
    val g = LocalGizi.current

    fun recognize(uri: Uri) = scope.launch {
        busy = true
        try {
            val result = recognizer.recognize(Images.jpeg(context, uri, maxSide = 1024))
            portions = result.components.map { comp ->
                val match = c.nutrition?.let { src -> runCatching { src.search(comp.name, 1).firstOrNull() }.getOrNull() }
                if (match != null) Portion(match.name, comp.grams.coerceIn(1, 1500), match.per100g, true)
                else Portion(comp.name, comp.grams.coerceIn(1, 1500), comp.estimatePer100g ?: Nutrients.ZERO, false)
            }
            guess = result
            chosen = null
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            snackbar.showSnackbar(context.getString(R.string.photo_failed))
        } finally {
            busy = false
        }
    }

    val capture = rememberPhotoCapture(onPhoto = { recognize(it) }, onError = { scope.launch { snackbar.showSnackbar(it) } })

    Screen(stringResource(R.string.photo_title), onBack = onBack, snackbar = snackbar) { padding ->
        if (busy) Loading(Modifier.padding(padding), stringResource(R.string.photo_recognizing)) else Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val current = guess
            when {
                current == null -> {
                    Text(stringResource(R.string.photo_tips), style = MaterialTheme.typography.bodyLarge, color = g.ink)
                    Text(stringResource(R.string.photo_privacy), style = MaterialTheme.typography.bodySmall, color = g.inkSoft)
                    PrimaryButton(stringResource(R.string.label_take_photo), capture.camera, Modifier.fillMaxWidth(), icon = painterResource(R.drawable.ic_camera))
                    SecondaryButton(stringResource(R.string.label_from_gallery), capture.gallery, Modifier.fillMaxWidth(), icon = painterResource(R.drawable.ic_gallery))
                }
                !current.isFood -> {
                    Text(stringResource(R.string.photo_not_food), style = MaterialTheme.typography.headlineSmall, color = g.ink)
                    PrimaryButton(stringResource(R.string.label_retake), { guess = null }, Modifier.fillMaxWidth())
                }
                chosen == null -> LabelPanel(stringResource(R.string.photo_which)) {
                    current.dishes.take(3).forEach { d -> PanelRow(d.name, onClick = { chosen = d.name }) }
                    PanelRow(stringResource(R.string.photo_none_match), onClick = { guess = null }, divider = false)
                }
                else -> {
                    Text(chosen.orEmpty(), style = MaterialTheme.typography.headlineMedium, color = g.ink)
                    c.nutrition?.let { NutritionEstimator(it, portions) }
                    current.categoryId?.let { id -> PrimaryButton(stringResource(R.string.photo_ask_seller), { onCategory(id) }, Modifier.fillMaxWidth()) }
                    SecondaryButton(stringResource(R.string.label_retake), { guess = null }, Modifier.fillMaxWidth())
                }
            }
        }
    }
}
