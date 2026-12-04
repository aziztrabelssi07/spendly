package com.spendly.app.ui.tickets

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/** Decodes a downloaded part at a size the screen can afford (a long ticket has up to 10 parts). */
object PartImages {

    const val THUMB_SIDE = 480      // enough for the small preview in the list of parts
    const val VIEW_SIDE = 2000      // enough to read the text when zooming

    suspend fun decode(bytes: ByteArray, maxSide: Int): Bitmap? = withContext(Dispatchers.Default) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val longSide = max(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (longSide / (sample * 2) >= maxSide) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }
}
