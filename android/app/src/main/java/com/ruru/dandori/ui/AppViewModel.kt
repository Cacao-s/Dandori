package com.ruru.dandori.ui

import android.app.Application
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.sqlite.db.SupportSQLiteDatabase
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.ruru.dandori.R
import com.ruru.dandori.data.Actor
import com.ruru.dandori.data.AppError
import com.ruru.dandori.data.BackupManager
import com.ruru.dandori.data.CartLine
import com.ruru.dandori.data.ClockResult
import com.ruru.dandori.data.Inspection
import com.ruru.dandori.data.MemberRepository
import com.ruru.dandori.data.MenuRepository
import com.ruru.dandori.data.OrderRepository
import com.ruru.dandori.data.OrderType
import com.ruru.dandori.data.PromotionRepository
import com.ruru.dandori.data.Role
import com.ruru.dandori.data.ShopRepository
import com.ruru.dandori.data.StaffRepository
import com.ruru.dandori.db.DandoriDatabase
import com.ruru.dandori.db.Staff
import java.io.File
import java.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Tab { POS, BOARD, MENU, MEMBERS, STOCK, SCHEDULE, MANAGE }

enum class ManageTab { PROMOTIONS, STAFF, REPORTS, SETTINGS }

enum class Screen { SETUP, LOGIN, MAIN }

/** 主題是這台平板的設定（照 Cacao），存在偏好設定、不進備份 */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * 整個 App 共用的狀態（D-10，照 Cacao）：寫入資料後 dataVersion 加一，畫面用 remember(vm.dataVersion) 重新查詢。
 * 登入狀態只在記憶體（auth-design〈工作階段〉）。
 */
class AppViewModel @JvmOverloads constructor(
    application: Application,
    val clock: Clock = Clock.systemDefaultZone(),
) : AndroidViewModel(application) {

    private val driver = AndroidSqliteDriver(
        schema = DandoriDatabase.Schema,
        context = application,
        name = BackupManager.DB_NAME,
        callback = object : AndroidSqliteDriver.Callback(DandoriDatabase.Schema) {
            override fun onConfigure(db: SupportSQLiteDatabase) {
                super.onConfigure(db)
                db.setForeignKeyConstraintsEnabled(true)
            }
        },
    )
    private val db = DandoriDatabase(driver)

    val shop = ShopRepository(db, clock)
    val staff = StaffRepository(db, clock)
    val menu = MenuRepository(db, clock)
    val members = MemberRepository(db, clock)
    val promotions = PromotionRepository(db, clock)
    val orders = OrderRepository(db, promotions, clock)
    val backup = BackupManager(application, driver)

    var dataVersion by mutableIntStateOf(0)
        private set
    var screen by mutableStateOf(if (shop.shop() == null) Screen.SETUP else Screen.LOGIN)
        private set
    var user: Staff? by mutableStateOf(null)
        private set
    var tab by mutableStateOf(Tab.POS)
    var manageTab by mutableStateOf(ManageTab.PROMOTIONS)
    var notice: UiMessage? by mutableStateOf(null)
    var busy by mutableStateOf(false)
        private set

    // 購物車：換人時清空
    var cartLines by mutableStateOf(listOf<CartLine>())
    var orderType by mutableStateOf(OrderType.TAKEOUT)
    var tableNo by mutableStateOf("")
    var orderNote by mutableStateOf("")
    var memberId: String? by mutableStateOf(null)

    // 由 MainActivity 提供：開系統的儲存、開啟檔案畫面
    var requestExport: ((fileName: String) -> Unit)? = null
    var requestImport: (() -> Unit)? = null
    var pendingRestore: File? by mutableStateOf(null)

    // 由 MainActivity 提供：開系統的相片挑選器；選好、縮好的圖放在 pickedImage 給品項對話框取走
    var requestImage: (() -> Unit)? = null
    var pickedImage: ByteArray? by mutableStateOf(null)

    private val prefs = application.getSharedPreferences("dandori_device", Context.MODE_PRIVATE)
    var themeMode by mutableStateOf(
        ThemeMode.entries.firstOrNull { it.name == prefs.getString("theme_mode", null) } ?: ThemeMode.SYSTEM,
    )
        private set

    fun changeTheme(mode: ThemeMode) {
        themeMode = mode
        prefs.edit().putString("theme_mode", mode.name).apply()
    }

    /** 品項圖片解碼後的快取；key 含更新時間，換圖後自動失效 */
    private val imageCache = LruCache<String, ImageBitmap>(64)

    fun cachedImage(itemId: String, stamp: Long): ImageBitmap? = imageCache.get("$itemId@$stamp")

    /** 在背景執行緒呼叫：從資料庫讀出圖片並解碼 */
    fun loadImage(itemId: String, stamp: Long): ImageBitmap? {
        cachedImage(itemId, stamp)?.let { return it }
        val bytes = menu.image(itemId) ?: return null
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() ?: return null
        imageCache.put("$itemId@$stamp", bitmap)
        return bitmap
    }

    val actor: Actor get() = user?.let { Actor(it.id, Role.of(it.role)) } ?: error("not signed in")
    val isOwner: Boolean get() = user?.role == Role.OWNER.code

    fun refresh() {
        dataVersion++
        val current = user ?: return
        val fresh = staff.byId(current.id)
        if (fresh == null || fresh.active == 0L) switchUser() else user = fresh
    }

    /** 執行寫入；成功就刷新畫面並回傳 null，被資料層拒絕就回傳原因 */
    fun attempt(block: () -> Unit): AppError? = try {
        block()
        refresh()
        null
    } catch (e: AppError) {
        e
    }

    /** 不在對話框裡的操作：失敗時用底部訊息顯示原因 */
    fun act(block: () -> Unit) {
        attempt(block)?.let { notice = it.message() }
    }

    fun setup(shopName: String, ownerName: String, pin: String, pinAgain: String, notes: List<String>): AppError? = attempt {
        user = shop.setup(shopName, ownerName, pin, pinAgain, notes)
        tab = Tab.POS
        screen = Screen.MAIN
    }

    /** Argon2id 驗證放背景執行緒（auth-design〈實作注意事項〉） */
    fun signIn(code: String, pin: String, onError: (AppError) -> Unit) = background({ staff.verify(code, pin) }, onError) {
        user = it
        clearCart()
        tab = Tab.POS
        manageTab = ManageTab.PROMOTIONS
        screen = Screen.MAIN
    }

    fun clockToggle(code: String, pin: String, onError: (AppError) -> Unit, onDone: (ClockResult) -> Unit) =
        background({ staff.clockToggle(code, pin) }, onError) {
            dataVersion++
            onDone(it)
        }

    private fun <T> background(work: () -> T, onError: (AppError) -> Unit, onDone: (T) -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) { runCatching(work) }
            busy = false
            result.onSuccess(onDone).onFailure { if (it is AppError) onError(it) else throw it }
        }
    }

    fun switchUser() {
        user = null
        clearCart()
        screen = Screen.LOGIN
    }

    fun clearCart() {
        cartLines = emptyList()
        orderType = OrderType.TAKEOUT
        tableNo = ""
        orderNote = ""
        memberId = null
    }

    fun exportBackup(uri: Uri) {
        val ok = runCatching { backup.exportTo(uri) }.isSuccess
        if (ok) {
            act { shop.markBackedUp(actor) }
            notice = UiMessage(R.string.backup_exported)
        } else {
            notice = UiMessage(R.string.backup_export_failed)
        }
    }

    fun inspectBackup(uri: Uri) {
        when (val result = runCatching { backup.inspect(uri) }.getOrNull()) {
            is Inspection.Ok -> pendingRestore = result.candidate
            is Inspection.Rejected -> notice = UiMessage(backupProblemRes(result.problem))
            null -> notice = UiMessage(R.string.backup_corrupted)
        }
    }

    fun confirmRestore() {
        val file = pendingRestore ?: return
        if (!isOwner) return
        backup.replaceWith(file)
        BackupManager.restartApp(getApplication())
    }
}
