package com.ruru.dandori.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.os.LocaleListCompat
import com.ruru.dandori.R
import com.ruru.dandori.ui.components.Segmented

/** App 的語言（D-14）：跟隨系統、繁體中文、English。用 Android 的 App 內語言設定，切換後畫面會重新建立 */
@Composable
fun LanguagePicker(modifier: Modifier = Modifier) {
    val current = AppCompatDelegate.getApplicationLocales().toLanguageTags()
    val options = listOf(
        "" to stringResource(R.string.language_system),
        "zh-Hant" to "繁體中文",
        "en" to "English",
    )
    val selected = options.firstOrNull { current.startsWith(it.first) && it.first.isNotEmpty() }?.first ?: ""
    Segmented(options, selected, "language", modifier) { tag ->
        AppCompatDelegate.setApplicationLocales(
            if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag),
        )
    }
}

/** 這台平板的主題：跟隨系統、亮色、暗色 */
@Composable
fun ThemePicker(vm: AppViewModel, modifier: Modifier = Modifier) {
    Segmented(
        listOf(
            ThemeMode.SYSTEM to stringResource(R.string.theme_system),
            ThemeMode.LIGHT to stringResource(R.string.theme_light),
            ThemeMode.DARK to stringResource(R.string.theme_dark),
        ),
        vm.themeMode,
        "theme",
        modifier,
    ) { vm.changeTheme(it) }
}
