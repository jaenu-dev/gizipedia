package id.ac.uii.gizipedia.ui.account

import android.net.Uri
import android.util.Patterns
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import id.ac.uii.gizipedia.AppContainer
import id.ac.uii.gizipedia.R
import id.ac.uii.gizipedia.container
import id.ac.uii.gizipedia.data.Contribution
import id.ac.uii.gizipedia.data.Images
import id.ac.uii.gizipedia.domain.Barcode
import id.ac.uii.gizipedia.ui.components.EmptyState
import id.ac.uii.gizipedia.ui.components.LabelPanel
import id.ac.uii.gizipedia.ui.components.Loading
import id.ac.uii.gizipedia.ui.components.PanelHeader
import id.ac.uii.gizipedia.ui.components.PanelRow
import id.ac.uii.gizipedia.ui.components.PillKind
import id.ac.uii.gizipedia.ui.components.PrimaryButton
import id.ac.uii.gizipedia.ui.components.Screen
import id.ac.uii.gizipedia.ui.components.SecondaryButton
import id.ac.uii.gizipedia.ui.components.StatusPill
import id.ac.uii.gizipedia.ui.scan.rememberPhotoCapture
import id.ac.uii.gizipedia.ui.theme.LocalGizi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** Maps Firebase errors to plain-language messages; never shows raw exception text. */
fun authMessage(e: Throwable): Int = when (e) {
    is FirebaseAuthWeakPasswordException -> R.string.auth_error_weak
    is FirebaseAuthUserCollisionException -> R.string.auth_error_exists
    is FirebaseAuthInvalidUserException, is FirebaseAuthInvalidCredentialsException -> R.string.auth_error_credentials
    is FirebaseAuthRecentLoginRequiredException -> R.string.auth_error_recent_login
    is FirebaseTooManyRequestsException -> R.string.auth_error_too_many
    is FirebaseNetworkException -> R.string.error_offline_body
    else -> R.string.error_generic_body
}

class AuthViewModel(private val c: AppContainer) : ViewModel() {
    val busy = MutableStateFlow(false)
    val message = MutableStateFlow<Int?>(null)
    val done = MutableStateFlow(false)

    private fun act(block: suspend () -> Unit, ok: Int? = null) = viewModelScope.launch {
        busy.value = true
        try {
            block()
            message.value = ok
            if (ok == null) done.value = true
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            message.value = authMessage(e)
        } finally {
            busy.value = false
        }
    }

    fun signIn(email: String, pw: String) = act({ c.cloud.signIn(email, pw) })
    fun signUp(email: String, pw: String) = act({ c.cloud.signUp(email, pw) })
    fun reset(email: String) = act({ c.cloud.resetPassword(email) }, ok = R.string.auth_reset_sent)
    fun deleteAccount(pw: String?) = act({ c.cloud.deleteAccount(pw) })
}

private fun validEmail(s: String) = Patterns.EMAIL_ADDRESS.matcher(s.trim()).matches()

@Composable
fun AuthScreen(onBack: () -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val c = context.container
    val vm: AuthViewModel = viewModel { AuthViewModel(c) }
    val busy by vm.busy.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val done by vm.done.collectAsStateWithLifecycle()
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var signUp by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val g = LocalGizi.current

    LaunchedEffect(done) { if (done) onDone() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(context.getString(it)); vm.message.value = null } }

    val emailOk = validEmail(email)
    val pwOk = if (signUp) password.length >= 8 else password.isNotEmpty()

    Screen(stringResource(if (signUp) R.string.auth_sign_up_title else R.string.auth_sign_in_title), onBack = onBack, snackbar = snackbar) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.auth_why), style = MaterialTheme.typography.bodyLarge, color = g.ink)
            OutlinedTextField(
                email, { email = it.take(120) }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.auth_email)) }, singleLine = true,
                isError = email.isNotEmpty() && !emailOk,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            )
            OutlinedTextField(
                password, { password = it.take(128) }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.auth_password)) }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                supportingText = if (signUp) ({ Text(stringResource(R.string.auth_password_rule)) }) else null,
            )
            PrimaryButton(
                stringResource(if (signUp) R.string.auth_sign_up else R.string.auth_sign_in),
                { if (signUp) vm.signUp(email, password) else vm.signIn(email, password) },
                Modifier.fillMaxWidth(),
                enabled = emailOk && pwOk && !busy,
            )
            TextButton(onClick = { signUp = !signUp }) {
                Text(stringResource(if (signUp) R.string.auth_have_account else R.string.auth_no_account))
            }
            if (!signUp) TextButton(onClick = { vm.reset(email) }, enabled = emailOk && !busy) { Text(stringResource(R.string.auth_forgot)) }
            Text(stringResource(R.string.auth_privacy_note), style = MaterialTheme.typography.bodySmall, color = g.inkSoft)
        }
    }
}

@Composable
fun DeleteAccountScreen(onBack: () -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val c = context.container
    val vm: AuthViewModel = viewModel { AuthViewModel(c) }
    val busy by vm.busy.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val done by vm.done.collectAsStateWithLifecycle()
    var confirm by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val snackbar = remember { SnackbarHostState() }
    val g = LocalGizi.current
    val word = stringResource(R.string.delete_confirm_word)

    LaunchedEffect(done) { if (done) onDone() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(context.getString(it)); vm.message.value = null } }

    Screen(stringResource(R.string.profile_delete_account), onBack = onBack, snackbar = snackbar) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LabelPanel(stringResource(R.string.delete_what_title)) {
                listOf(R.string.delete_what_1, R.string.delete_what_2, R.string.delete_what_3).forEach { PanelRow(stringResource(it)) }
                PanelRow(stringResource(R.string.delete_what_kept), divider = false)
            }
            OutlinedTextField(password, { password = it.take(128) }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.auth_password)) }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                supportingText = { Text(stringResource(R.string.delete_password_hint)) })
            OutlinedTextField(confirm, { confirm = it.take(20) }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.delete_type_word, word)) }, singleLine = true)
            PrimaryButton(
                stringResource(R.string.profile_delete_account),
                { vm.deleteAccount(password.ifEmpty { null }) },
                Modifier.fillMaxWidth(),
                enabled = confirm.trim().equals(word, ignoreCase = true) && !busy,
            )
            Text(stringResource(R.string.delete_local_note), style = MaterialTheme.typography.bodySmall, color = g.inkSoft)
        }
    }
}

class ContributionsViewModel(private val c: AppContainer) : ViewModel() {
    val items = MutableStateFlow<List<Contribution>?>(null)
    val failed = MutableStateFlow(false)
    init { load() }
    fun load() = viewModelScope.launch {
        failed.value = false
        items.value = runCatching { c.cloud.myContributions() }.onFailure { failed.value = true }.getOrNull() ?: emptyList()
    }
}

@Composable
fun StatusBadge(status: String) = when (status) {
    "APPROVED" -> StatusPill(stringResource(R.string.status_approved), PillKind.INFO)
    "REJECTED" -> StatusPill(stringResource(R.string.status_rejected), PillKind.CRITICAL)
    else -> StatusPill(stringResource(R.string.status_pending), PillKind.CHECK)
}

@Composable
fun ContributionsScreen(onBack: () -> Unit) {
    val c = LocalContext.current.container
    val vm: ContributionsViewModel = viewModel { ContributionsViewModel(c) }
    val items by vm.items.collectAsStateWithLifecycle()
    val failed by vm.failed.collectAsStateWithLifecycle()
    Screen(stringResource(R.string.profile_my_contributions), onBack = onBack) { padding ->
        val list = items
        when {
            list == null -> Loading(Modifier.padding(padding))
            failed -> EmptyState(stringResource(R.string.error_generic_title), stringResource(R.string.error_generic_body), Modifier.padding(padding)) {
                PrimaryButton(stringResource(R.string.action_retry), { vm.load() })
            }
            list.isEmpty() -> EmptyState(stringResource(R.string.contrib_empty_title), stringResource(R.string.contrib_empty_body), Modifier.padding(padding))
            else -> Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp)) {
                LabelPanel(null) {
                    list.forEachIndexed { i, item ->
                        val detail = listOf(item.barcode, item.rejectReason.takeIf { it.isNotBlank() }?.let { "Alasan: $it" }).filterNotNull().joinToString(" · ")
                        PanelRow(item.name, detail, divider = i < list.lastIndex) { StatusBadge(item.status) }
                    }
                }
            }
        }
    }
}

class ContributeViewModel(private val c: AppContainer) : ViewModel() {
    val busy = MutableStateFlow(false)
    val message = MutableStateFlow<Int?>(null)
    val done = MutableStateFlow(false)
    val draft: String = c.draftIngredients.orEmpty().also { c.draftIngredients = null }

    fun submit(context: android.content.Context, barcode: String, name: String, brand: String, ingredients: String, note: String, photos: Map<String, Uri>) =
        viewModelScope.launch {
            busy.value = true
            try {
                if (c.cloud.barcodeTaken(barcode)) {
                    message.value = R.string.contrib_taken
                    return@launch
                }
                // ~250 KB each keeps a contribution well under Firestore's 1 MiB document limit.
                val bytes = photos.mapValues { (_, uri) -> Images.jpeg(context, uri, maxSide = 1280, maxBytes = 250_000) }
                c.cloud.submitContribution(barcode, name, brand, ingredients, note, bytes)
                done.value = true
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                message.value = authMessage(e)
            } finally {
                busy.value = false
            }
        }
}

private val PHOTO_KINDS = listOf(
    Triple("front", R.string.contrib_photo_front, true),
    Triple("ingredients", R.string.contrib_photo_ingredients, true),
    Triple("nutrition", R.string.contrib_photo_nutrition, false),
)

@Composable
fun ContributeScreen(initialBarcode: String?, onBack: () -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val c = context.container
    val vm: ContributeViewModel = viewModel { ContributeViewModel(c) }
    val busy by vm.busy.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val done by vm.done.collectAsStateWithLifecycle()
    var barcode by rememberSaveable { mutableStateOf(initialBarcode.orEmpty()) }
    var name by rememberSaveable { mutableStateOf("") }
    var brand by rememberSaveable { mutableStateOf("") }
    var ingredients by rememberSaveable { mutableStateOf(vm.draft) }
    var note by rememberSaveable { mutableStateOf("") }
    val photos = remember { mutableStateMapOf<String, Uri>() }
    var target by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val g = LocalGizi.current
    val capture = rememberPhotoCapture(
        onPhoto = { uri -> target?.let { photos[it] = uri } },
        onError = { scope.launch { snackbar.showSnackbar(it) } },
    )

    LaunchedEffect(done) { if (done) { snackbar.showSnackbar(context.getString(R.string.contrib_sent)); onDone() } }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(context.getString(it)); vm.message.value = null } }

    val validCode = Barcode.normalize(barcode)
    val ready = validCode != null && name.isNotBlank() && brand.isNotBlank() && ingredients.trim().length >= 10 &&
        PHOTO_KINDS.filter { it.third }.all { it.first in photos }

    Screen(stringResource(R.string.contrib_title), onBack = onBack, snackbar = snackbar) { padding ->
        if (busy) Loading(Modifier.padding(padding), stringResource(R.string.contrib_sending)) else Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.contrib_intro), style = MaterialTheme.typography.bodyMedium, color = g.inkSoft)
            OutlinedTextField(barcode, { barcode = it.filter(Char::isDigit).take(13) }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.contrib_barcode)) }, singleLine = true,
                isError = barcode.isNotEmpty() && validCode == null,
                supportingText = if (barcode.isNotEmpty() && validCode == null) ({ Text(stringResource(R.string.scan_invalid_code)) }) else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            OutlinedTextField(name, { name = it.take(120) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.contrib_name)) }, singleLine = true)
            OutlinedTextField(brand, { brand = it.take(80) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.contrib_brand)) }, singleLine = true)
            OutlinedTextField(ingredients, { ingredients = it.take(4000) }, Modifier.fillMaxWidth(), minLines = 4,
                label = { Text(stringResource(R.string.contrib_ingredients)) })
            OutlinedTextField(note, { note = it.take(500) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.contrib_note)) })

            LabelPanel(stringResource(R.string.contrib_photos)) {
                PanelHeader(stringResource(R.string.contrib_photos_hint))
                PHOTO_KINDS.forEachIndexed { i, (kind, label, required) ->
                    val uri = photos[kind]
                    PanelRow(
                        stringResource(label) + if (required) " *" else "",
                        if (uri == null) stringResource(R.string.contrib_photo_missing) else stringResource(R.string.contrib_photo_ready),
                        divider = i < PHOTO_KINDS.lastIndex,
                    ) {
                        if (uri != null) AsyncImage(uri, null, Modifier.size(48.dp), contentScale = ContentScale.Crop)
                        Row {
                            TextButton(onClick = { target = kind; capture.camera() }) { Text(stringResource(R.string.contrib_camera)) }
                            TextButton(onClick = { target = kind; capture.gallery() }) { Text(stringResource(R.string.contrib_gallery)) }
                        }
                    }
                }
            }
            PrimaryButton(
                stringResource(R.string.action_send),
                { vm.submit(context.applicationContext, validCode ?: return@PrimaryButton, name, brand, ingredients, note, photos.toMap()) },
                Modifier.fillMaxWidth(),
                enabled = ready && !busy,
                icon = painterResource(R.drawable.ic_label),
            )
            Text(stringResource(R.string.contrib_review_note), style = MaterialTheme.typography.bodySmall, color = g.inkSoft)
        }
    }
}
