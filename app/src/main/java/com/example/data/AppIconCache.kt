package com.example.data

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap

/**
 * High-capacity icon cache for crisp high-resolution app icons without artificial RAM limits.
 */
class AppIconCache(private val packageManager: PackageManager) {

    private val cache = object : LruCache<String, ImageBitmap>(512) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = 1
    }

    fun getIcon(packageName: String): ImageBitmap? {
        cache.get(packageName)?.let { return it }
        return try {
            val drawable = packageManager.getApplicationIcon(packageName)
            val bitmap = if (drawable is BitmapDrawable && drawable.bitmap != null) {
                val src = drawable.bitmap
                if (src.width <= ICON_PX && src.height <= ICON_PX) {
                    src
                } else {
                    Bitmap.createScaledBitmap(src, ICON_PX, ICON_PX, true)
                }
            } else {
                val bmp = createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                drawable.setBounds(0, 0, ICON_PX, ICON_PX)
                drawable.draw(canvas)
                bmp
            }
            val imageBitmap = bitmap.asImageBitmap()
            cache.put(packageName, imageBitmap)
            imageBitmap
        } catch (_: Throwable) {
            null
        }
    }

    fun clear() {
        cache.evictAll()
    }

    companion object {
        private const val ICON_PX = 128
    }
}
