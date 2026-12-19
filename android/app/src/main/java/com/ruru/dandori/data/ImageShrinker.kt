package com.ruru.dandori.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 相片挑選器選的圖 → 長邊 448 像素以內的 WebP，存進資料庫（不經過網路，D-20）。
 * 448：點餐頁圖片格在平板上約 340×208 像素，直拍的照片也不用放大；WebP 比同畫質的 JPEG 小一半左右。
 */
object ImageShrinker {
    const val MAX_EDGE = 448
    private const val QUALITY = 80

    fun shrink(resolver: ContentResolver, uri: Uri): ByteArray {
        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // ImageDecoder 會照 EXIF 轉正，解碼時直接縮小，不會先把整張大圖讀進記憶體
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                val (w, h) = fit(info.size.width, info.size.height)
                decoder.setTargetSize(w, h)
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_EDGE) sample *= 2
            val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
                ?: error("decode failed")
            val (w, h) = fit(decoded.width, decoded.height)
            if (w == decoded.width && h == decoded.height) decoded else Bitmap.createScaledBitmap(decoded, w, h, true)
        }
        return encode(bitmap)
    }

    fun encode(bitmap: Bitmap): ByteArray {
        // 透明的 PNG 先鋪白底：品項格的底色會跟著主題變，透明的圖在暗色主題下會看不清楚
        val opaque = if (!bitmap.hasAlpha()) bitmap else Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888).also {
            val canvas = android.graphics.Canvas(it)
            canvas.drawColor(android.graphics.Color.WHITE)
            canvas.drawBitmap(bitmap, 0f, 0f, null)
        }
        return ByteArrayOutputStream().use { out ->
            opaque.compress(webp(), QUALITY, out)
            out.toByteArray()
        }
    }

    private fun fit(width: Int, height: Int): Pair<Int, Int> {
        val longest = max(width, height)
        if (longest <= MAX_EDGE) return width to height
        val scale = MAX_EDGE.toFloat() / longest
        return max(1, (width * scale).roundToInt()) to max(1, (height * scale).roundToInt())
    }

    /** Android 11 起分成有損、無損兩種；更早的版本 WEBP 在品質小於 100 時就是有損 */
    @Suppress("DEPRECATION")
    private fun webp(): Bitmap.CompressFormat =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
}
