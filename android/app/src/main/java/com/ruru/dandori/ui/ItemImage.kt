package com.ruru.dandori.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.ruru.dandori.ui.theme.LocalTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 品項圖片；沒有圖片時顯示品名的第一個字。圖片在背景執行緒讀出、解碼，解過的放快取 */
@Composable
fun ItemImage(vm: AppViewModel, itemId: String, stamp: Long?, name: String, modifier: Modifier = Modifier, letterSize: TextUnit = 32.sp) {
    val bitmap by produceState(stamp?.let { vm.cachedImage(itemId, it) }, itemId, stamp) {
        if (stamp != null && value == null) value = withContext(Dispatchers.IO) { vm.loadImage(itemId, stamp) }
    }
    ImageOrLetter(bitmap, name, modifier, letterSize)
}

@Composable
fun ImageOrLetter(bitmap: ImageBitmap?, name: String, modifier: Modifier = Modifier, letterSize: TextUnit = 32.sp) {
    val c = LocalTokens.current.colors
    Box(modifier.background(c.surfaceAlt), contentAlignment = Alignment.Center) {
        if (bitmap != null) {
            Image(bitmap, contentDescription = name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Text(name.take(1), fontSize = letterSize, color = c.muted)
        }
    }
}
