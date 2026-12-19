package com.ruru.dandori.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 存進資料庫的品項圖片是 WebP（D-20），讀得回來，透明的地方鋪白底 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ImageShrinkerTest {

    @Test
    fun encodesWebpThatDecodesBack() {
        val source = Bitmap.createBitmap(448, 336, Bitmap.Config.ARGB_8888)
        Canvas(source).drawColor(Color.rgb(176, 92, 40))
        val bytes = ImageShrinker.encode(source)

        assertEquals("RIFF", String(bytes.copyOfRange(0, 4), Charsets.US_ASCII))
        assertEquals("WEBP", String(bytes.copyOfRange(8, 12), Charsets.US_ASCII))
        assertTrue("一張單色圖不該超過幾 KB：${bytes.size}", bytes.size < 8 * 1024)
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertNotNull(decoded)
        assertEquals(448, decoded.width)
        assertEquals(336, decoded.height)
    }

    @Test
    fun transparentAreasBecomeWhite() {
        val source = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.TRANSPARENT)
        val bytes = ImageShrinker.encode(source)
        val pixel = BitmapFactory.decodeByteArray(bytes, 0, bytes.size).getPixel(32, 32)
        assertTrue("透明的地方要變白：${Integer.toHexString(pixel)}", Color.red(pixel) > 240 && Color.green(pixel) > 240 && Color.blue(pixel) > 240)
    }
}
