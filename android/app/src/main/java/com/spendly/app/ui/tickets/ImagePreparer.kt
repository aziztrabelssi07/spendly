package com.spendly.app.ui.tickets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

object ImagePreparer {
    private const val MAX_SIDE = 3000   // enough detail for small receipt text
    private const val QUALITY = 85

    suspend fun toJpeg(context: Context, uri: Uri): File = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver

        val size = resolver.openInputStream(uri)?.use { it.readBytes().size } ?: -1
        if (size <= 0) error("Camera file is empty or missing")

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
        val longSide = max(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (longSide / (sample * 2) >= MAX_SIDE) sample *= 2

        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = resolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, options) }
            ?: error("Cannot decode image")
        val degrees = resolver.openInputStream(uri)!!.use { ExifInterface(it).rotationDegrees }

        val scale = MAX_SIDE.toFloat() / max(decoded.width, decoded.height)
        val matrix = Matrix().apply {
            if (scale < 1f) postScale(scale, scale)
            postRotate(degrees.toFloat())
        }
        val result = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)

        val out = File(context.cacheDir, "upload.jpg")
        FileOutputStream(out).use { result.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
        if (result !== decoded) decoded.recycle()
        result.recycle()
        out
    }
}