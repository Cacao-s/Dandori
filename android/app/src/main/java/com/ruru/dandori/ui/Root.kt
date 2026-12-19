package com.ruru.dandori.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ruru.dandori.R
import com.ruru.dandori.ui.components.ConfirmDialog
import com.ruru.dandori.ui.components.SecondaryButton
import com.ruru.dandori.ui.screens.BoardScreen
import com.ruru.dandori.ui.screens.LoginScreen
import com.ruru.dandori.ui.screens.ManageScreen
import com.ruru.dandori.ui.screens.MembersScreen
import com.ruru.dandori.ui.screens.MenuScreen
import com.ruru.dandori.ui.screens.PosScreen
import com.ruru.dandori.ui.screens.ScheduleScreen
import com.ruru.dandori.ui.screens.SetupScreen
import com.ruru.dandori.ui.screens.StockScreen
import com.ruru.dandori.ui.theme.DandoriTheme
import com.ruru.dandori.ui.theme.LocalTokens
import com.ruru.dandori.ui.theme.generated.GeneratedThemes

/** 依這台平板的主題設定決定亮色或暗色 */
@Composable
fun isDarkTheme(vm: AppViewModel): Boolean = when (vm.themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun DandoriApp(vm: AppViewModel, dark: Boolean = isDarkTheme(vm)) {
    DandoriTheme(if (dark) GeneratedThemes.temporaryDark else GeneratedThemes.temporary) { AppRoot(vm) }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun AppRoot(vm: AppViewModel) {
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    LaunchedEffect(vm.notice) {
        val message = vm.notice ?: return@LaunchedEffect
        snackbar.showSnackbar(context.getString(message.res, *message.args.toTypedArray()))
        vm.notice = null
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .semantics { testTagsAsResourceId = true },
    ) {
        when (vm.screen) {
            Screen.SETUP -> SetupScreen(vm)
            Screen.LOGIN -> LoginScreen(vm)
            Screen.MAIN -> Shell(vm)
        }
        // 放在左下、避開右邊的購物車按鈕（導覽列 120dp＋間距）
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomStart).padding(start = 136.dp, bottom = 8.dp).widthIn(max = 600.dp).testTag("notice"))
    }
    vm.pendingRestore?.let {
        ConfirmDialog(
            title = stringResource(R.string.restore_confirm_title),
            text = stringResource(R.string.restore_confirm_text),
            confirmLabel = stringResource(R.string.restore_confirm_ok),
            danger = true,
            onConfirm = vm::confirmRestore,
            onDismiss = { vm.pendingRestore = null },
        )
    }
}

@Composable
private fun Shell(vm: AppViewModel) {
    val user = vm.user ?: return
    // 返回鍵回到點餐；在點餐頁不做事，避免櫃台誤觸把 App 關掉（design.md〈導覽結構〉）
    BackHandler { vm.tab = Tab.POS }
    val backupDue = remember(vm.dataVersion) { vm.isOwner && vm.shop.backupDue() }
    val shopName = remember(vm.dataVersion) { vm.shop.shop()?.shop_name.orEmpty() }
    Row(Modifier.fillMaxSize()) {
        NavBar(vm, shopName, user.name, stringResource(roleRes(user.role)))
        Column(Modifier.weight(1f).fillMaxHeight()) {
            if (backupDue) BackupBanner { vm.tab = Tab.MANAGE; vm.manageTab = ManageTab.SETTINGS }
            Box(Modifier.weight(1f).fillMaxWidth().padding(16.dp)) {
                when (vm.tab) {
                    Tab.POS -> PosScreen(vm)
                    Tab.BOARD -> BoardScreen(vm)
                    Tab.MENU -> MenuScreen(vm)
                    Tab.MEMBERS -> MembersScreen(vm)
                    Tab.STOCK -> StockScreen(vm)
                    Tab.SCHEDULE -> ScheduleScreen(vm)
                    Tab.MANAGE -> if (vm.isOwner) ManageScreen(vm) else PosScreen(vm)
                }
            }
        }
    }
}

private val TABS = listOf(
    Tab.POS to R.string.tab_pos,
    Tab.BOARD to R.string.tab_board,
    Tab.MENU to R.string.tab_menu,
    Tab.MEMBERS to R.string.tab_members,
    Tab.STOCK to R.string.tab_stock,
    Tab.SCHEDULE to R.string.tab_schedule,
)

@Composable
private fun NavBar(vm: AppViewModel, shopName: String, userName: String, roleName: String) {
    val c = LocalTokens.current.colors
    Column(
        Modifier
            .width(120.dp)
            .fillMaxHeight()
            .background(c.surfaceAlt)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(shopName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
        val tabs = if (vm.isOwner) TABS + (Tab.MANAGE to R.string.tab_manage) else TABS
        tabs.forEach { (tab, label) -> NavItem(stringResource(label), tab == vm.tab, "nav_${tab.name.lowercase()}") { vm.tab = tab } }
        Spacer(Modifier.weight(1f))
        Text(userName, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().testTag("current_user"))
        Text(roleName, color = c.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp))
        SecondaryButton(stringResource(R.string.switch_user), "switch_user", Modifier.fillMaxWidth(), onClick = vm::switchUser)
    }
}

@Composable
private fun NavItem(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    val c = LocalTokens.current.colors
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(if (selected) c.primary else c.surfaceAlt, MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (selected) c.onPrimary else c.onSurface, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun BackupBanner(onClick: () -> Unit) {
    val c = LocalTokens.current.colors
    Text(
        stringResource(R.string.backup_due_banner),
        color = c.onDanger,
        modifier = Modifier
            .fillMaxWidth()
            .background(c.danger)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("backup_banner"),
    )
}
