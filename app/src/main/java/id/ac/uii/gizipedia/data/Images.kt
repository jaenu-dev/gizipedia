package id.ac.uii.gizipedia.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

object Images {

    /** A fresh file in cache/photos for the system camera to write into. */
    fun newPhotoUri(context: Context): Uri {
        val dir = File(context.cacheDir, "photos").apply { mkdirs() }
        dir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 60 * 60 * 1000 }?.forEach { it.delete() }
        val file = File.createTempFile("photo", ".jpg", dir)
        return FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }

    /** Decodes, scales to [maxSide] and re-encodes as JPEG under [maxBytes]; also strips EXIF/location metadata. */
    suspend fun jpeg(context: Context, uri: Uri, maxSide: Int = 1600, maxBytes: Int = 1_000_000): ByteArray =
        withContext(Dispatchers.IO) {
            var bmp = decode(context, uri, maxSide)
            var quality = 85
            fun encode() = ByteArrayOutputStream().use { s -> bmp.compress(Bitmap.CompressFormat.JPEG, quality, s); s.toByteArray() }
            var out = encode()
            // Lower the quality first, then shrink: the result must fit, or the server rejects the upload.
            while (out.size > maxBytes) {
                if (quality > 45) {
                    quality -= 10
                } else {
                    val smaller = Bitmap.createScaledBitmap(bmp, bmp.width * 4 / 5, bmp.height * 4 / 5, true)
                    bmp.recycle()
                    bmp = smaller
                }
                out = encode()
            }
            bmp.recycle()
            out
        }

    private fun decode(context: Context, uri: Uri, maxSide: Int): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val scale = maxSide.toFloat() / maxOf(info.size.width, info.size.height)
                if (scale < 1f) decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }
        // shortcut: Android 8.x ignores EXIF rotation here, so a camera photo may arrive sideways; add ExifInterface if that matters.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, opts) }
            ?: throw IllegalArgumentException("Gambar tidak bisa dibaca")
    }
}
