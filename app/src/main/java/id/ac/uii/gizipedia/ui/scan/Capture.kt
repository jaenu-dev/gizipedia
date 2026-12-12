package id.ac.uii.gizipedia.ui.scan

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.common.Barcode as MlBarcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import id.ac.uii.gizipedia.R
import id.ac.uii.gizipedia.data.Images
import id.ac.uii.gizipedia.domain.Barcode
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private val FORMATS = intArrayOf(MlBarcode.FORMAT_EAN_8, MlBarcode.FORMAT_UPC_A, MlBarcode.FORMAT_UPC_E)

class BarcodeScan internal constructor(val camera: () -> Unit, val gallery: () -> Unit)

/**
 * Barcode from Google's code scanner (no camera permission needed) or from a gallery photo.
 * If the code scanner cannot run, the system camera takes a photo and the barcode is read from that.
 * Only valid EAN/UPC codes reach [onCode].
 */
@Composable
fun rememberBarcodeScan(onCode: (String) -> Unit, onError: (String) -> Unit): BarcodeScan {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val code by rememberUpdatedState(onCode)
    val error by rememberUpdatedState(onError)

    fun handle(raw: String?) {
        val valid = raw?.let(Barcode::normalize)
        if (valid != null) code(valid) else error(context.getString(R.string.scan_invalid_code))
    }

    fun decode(uri: Uri) {
        scope.launch {
            try {
                val options = BarcodeScannerOptions.Builder().setBarcodeFormats(MlBarcode.FORMAT_EAN_13, *FORMATS).build()
                val codes = BarcodeScanning.getClient(options).process(InputImage.fromFilePath(context, uri)).await()
                if (codes.isEmpty()) error(context.getString(R.string.scan_no_barcode_in_photo)) else handle(codes.first().rawValue)
            } catch (e: Exception) {
                error(context.getString(R.string.scan_failed))
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) decode(uri)
    }
    val photo = rememberPhotoCapture(onPhoto = { decode(it) }, onError = { error(it) })

    return remember {
        BarcodeScan(
            camera = {
                val options = GmsBarcodeScannerOptions.Builder()
                    .setBarcodeFormats(MlBarcode.FORMAT_EAN_13, *FORMATS)
                    .enableAutoZoom()
                    .build()
                GmsBarcodeScanning.getClient(context, options).startScan()
                    .addOnSuccessListener { handle(it.rawValue) }
                    .addOnFailureListener { e ->
                        Log.w("BarcodeScan", "Code scanner failed", e)
                        val cancelled = e is MlKitException && e.errorCode == MlKitException.CODE_SCANNER_CANCELLED
                        if (!cancelled) photo.camera()
                    }
            },
            gallery = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        )
    }
}

class PhotoCapture internal constructor(val camera: () -> Unit, val gallery: () -> Unit)

/** A photo from the system camera app or the gallery, handed over as a content Uri. */
@Composable
fun rememberPhotoCapture(onPhoto: (Uri) -> Unit, onError: (String) -> Unit): PhotoCapture {
    val context = LocalContext.current
    val photo by rememberUpdatedState(onPhoto)
    val error by rememberUpdatedState(onError)
    var pending by rememberSaveable { mutableStateOf<Uri?>(null) }
    val take = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pending
        if (ok && uri != null) photo(uri)
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) photo(uri) }
    return remember {
        PhotoCapture(
            camera = {
                runCatching {
                    val uri = Images.newPhotoUri(context)
                    pending = uri
                    take.launch(uri)
                }.onFailure { error(context.getString(R.string.camera_unavailable)) }
            },
            gallery = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        )
    }
}

/** On-device OCR (ML Kit, Latin script). */
suspend fun readText(context: Context, uri: Uri): String =
    TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(InputImage.fromFilePath(context, uri)).await().text
