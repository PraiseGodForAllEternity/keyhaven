// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.themes

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/** Background pictures for themes: crop to the keyboard's shape, blur and dim, saved on the phone. */
object ThemeImage {
    /** width / height of the saved picture (about a phone keyboard's shape) */
    const val ASPECT = 1.55f
    private const val OUT_WIDTH = 1080

    fun dir(context: Context): File = File(context.filesDir, "keyhaven_themes").apply { mkdirs() }

    /** Loads a picture the user chose, scaled down so it's quick to edit. */
    fun load(context: Context, uri: Uri, maxSize: Int = 1600): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > maxSize) sample *= 2
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    }.getOrNull()

    /** Which part of the picture to keep: full width, [ASPECT] shape, [position] 0 = top to 1 = bottom. */
    fun cropRect(width: Int, height: Int, position: Float): Rect =
        cropBounds(width, height, position).let { Rect(it[0], it[1], it[2], it[3]) }

    /** [cropRect] as left, top, right, bottom (plain math, testable without Android) */
    fun cropBounds(width: Int, height: Int, position: Float): IntArray {
        val wantedHeight = (width / ASPECT).roundToInt()
        return if (wantedHeight <= height) {
            val top = ((height - wantedHeight) * position.coerceIn(0f, 1f)).roundToInt()
            intArrayOf(0, top, width, top + wantedHeight)
        } else {
            // picture is wider than needed: keep full height, center horizontally
            val wantedWidth = (height * ASPECT).roundToInt()
            val left = (width - wantedWidth) / 2
            intArrayOf(left, 0, left + wantedWidth, height)
        }
    }

    /**
     * Crops, blurs and dims [source]. [blur] 0..1 (none to strong), [dim] 0..1 (none to black).
     * Blur is done by shrinking and growing again with smoothing, which is fast and looks soft.
     */
    fun process(source: Bitmap, position: Float, blur: Float, dim: Float, outWidth: Int = OUT_WIDTH): Bitmap {
        val crop = cropRect(source.width, source.height, position)
        val outHeight = (outWidth / ASPECT).roundToInt()
        val out = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        if (blur > 0.01f) {
            val factor = 1 + (blur.coerceIn(0f, 1f) * 23).roundToInt() // 1..24 times smaller
            val small = Bitmap.createBitmap(max(1, outWidth / factor), max(1, outHeight / factor), Bitmap.Config.ARGB_8888)
            Canvas(small).drawBitmap(source, crop, Rect(0, 0, small.width, small.height), paint)
            canvas.drawBitmap(small, null, Rect(0, 0, outWidth, outHeight), paint)
            small.recycle()
        } else {
            canvas.drawBitmap(source, crop, Rect(0, 0, outWidth, outHeight), paint)
        }
        if (dim > 0.01f) canvas.drawColor(Color.argb((dim.coerceIn(0f, 1f) * 230).roundToInt(), 0, 0, 0))
        return out
    }

    /** average color of a picture, used for the navigation bar and other plain areas next to it */
    fun averageColor(bitmap: Bitmap): Int {
        val one = Bitmap.createScaledBitmap(bitmap, 1, 1, true)
        return one.getPixel(0, 0) or 0xFF000000.toInt()
    }

    /** Saves the processed picture for a theme and returns its file name. */
    fun save(context: Context, bitmap: Bitmap, themeId: String): String {
        val name = "$themeId.jpg"
        File(dir(context), name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return name
    }
}
