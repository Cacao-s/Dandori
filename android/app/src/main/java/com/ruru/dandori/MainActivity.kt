package com.ruru.dandori

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.lifecycleScope
import com.ruru.dandori.data.ImageShrinker
import com.ruru.dandori.ui.AppViewModel
import com.ruru.dandori.ui.DandoriApp
import com.ruru.dandori.ui.UiMessage
import com.ruru.dandori.ui.isDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** AppCompatActivity：Android 12 以下才能用 App 內切換語言（照 Cacao） */
class MainActivity : AppCompatActivity() {

    private val vm: AppViewModel by viewModels()

    // 備份用系統的儲存、開啟檔案畫面（D-13），App 不需要儲存權限
    private val exportLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) vm.exportBackup(uri)
    }

    private val importLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.inspectBackup(uri)
    }

    // 品項圖片用系統的相片挑選器，App 不需要相簿權限；縮圖後存進資料庫，不經過網路
    private val imageLauncher = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val image = withContext(Dispatchers.IO) { runCatching { ImageShrinker.shrink(contentResolver, uri) }.getOrNull() }
            if (image == null) vm.notice = UiMessage(R.string.item_image_failed) else vm.pickedImage = image
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        vm.requestExport = { name -> exportLauncher.launch(name) }
        vm.requestImport = { importLauncher.launch(arrayOf("*/*")) }
        vm.requestImage = { imageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        setContent {
            val dark = isDarkTheme(vm)
            // 系統列的圖示顏色跟著 App 的主題，不是跟著系統
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                )
                onDispose {}
            }
            DandoriApp(vm, dark)
        }
    }

    override fun onDestroy() {
        vm.requestExport = null
        vm.requestImport = null
        vm.requestImage = null
        super.onDestroy()
    }
}
