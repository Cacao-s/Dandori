package com.ruru.dandori.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ruru.dandori.R
import com.ruru.dandori.data.AppError
import com.ruru.dandori.ui.AppViewModel
import com.ruru.dandori.ui.LanguagePicker
import com.ruru.dandori.ui.UiMessage
import com.ruru.dandori.ui.components.Body
import com.ruru.dandori.ui.components.ErrorText
import com.ruru.dandori.ui.components.Field
import com.ruru.dandori.ui.components.Muted
import com.ruru.dandori.ui.components.Panel
import com.ruru.dandori.ui.components.PinPad
import com.ruru.dandori.ui.components.PrimaryButton
import com.ruru.dandori.ui.components.Segmented
import com.ruru.dandori.ui.components.SmallAction
import com.ruru.dandori.ui.components.Title
import com.ruru.dandori.ui.hm
import com.ruru.dandori.ui.message
import com.ruru.dandori.ui.text
import com.ruru.dandori.ui.theme.LocalTokens

/** 開店設定（F1）：店名＋第一位老闆；最上面可以先選語言 */
@Composable
fun SetupScreen(vm: AppViewModel) {
    var shopName by remember { mutableStateOf("") }
    var ownerName by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var pinAgain by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<UiMessage?>(null) }
    val notes = stringResource(R.string.default_quick_notes).split("|")

    fun submit() {
        error = when {
            shopName.isBlank() -> UiMessage(R.string.setup_need_shop)
            ownerName.isBlank() -> UiMessage(R.string.setup_need_owner)
            else -> vm.setup(shopName, ownerName, pin, pinAgain, notes)?.message()
        }
    }

    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Panel(Modifier.width(520.dp).padding(vertical = 48.dp)) {
            LanguagePicker(Modifier.align(Alignment.End))
            Title(stringResource(R.string.setup_title))
            Field(stringResource(R.string.setup_shop_name), shopName, { shopName = it }, "setup_shop", Modifier.fillMaxWidth())
            Field(stringResource(R.string.setup_owner_name), ownerName, { ownerName = it }, "setup_owner", Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Field(stringResource(R.string.setup_pin), pin, { pin = it.filter(Char::isDigit).take(4) }, "setup_pin", Modifier.weight(1f), secret = true)
                Field(
                    stringResource(R.string.setup_pin_again), pinAgain, { pinAgain = it.filter(Char::isDigit).take(4) }, "setup_pin_again", Modifier.weight(1f),
                    secret = true, onDone = ::submit,
                )
            }
            Muted(stringResource(R.string.setup_code_hint))
            error?.let { ErrorText(it.text()) }
            PrimaryButton(stringResource(R.string.setup_start), "setup_start", Modifier.align(Alignment.End), onClick = ::submit)
        }
    }
}

/**
 * 登入／打卡（F1）：先用數字鍵輸入員工編號、按「下一步」，再按 4 位 PIN（按滿自動送出）。
 * 編號也用畫面上的數字鍵輸入，不叫出系統鍵盤：系統鍵盤會蓋住 PIN 的數字鍵。
 */
@Composable
fun LoginScreen(vm: AppViewModel) {
    var clockMode by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    var codeDone by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<UiMessage?>(null) }
    var result by remember { mutableStateOf<UiMessage?>(null) }
    val shopName = remember(vm.dataVersion) { vm.shop.shop()?.shop_name.orEmpty() }

    fun editCode() {
        codeDone = false
        pin = ""
    }

    fun submit() {
        error = null
        result = null
        val onError: (AppError) -> Unit = { error = it.message(); pin = "" }
        if (clockMode) {
            vm.clockToggle(code, pin, onError) { r ->
                result = UiMessage(if (r.clockedIn) R.string.clock_in_done else R.string.clock_out_done, listOf(r.staff.name, hm(r.at)))
                // 打完卡換下一個人
                code = ""
                editCode()
            }
        } else {
            vm.signIn(code, pin, onError)
        }
    }

    LaunchedEffect(pin) { if (pin.length == 4) submit() }

    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Panel(Modifier.width(420.dp).padding(vertical = 32.dp)) {
            Title(shopName, Modifier.align(Alignment.CenterHorizontally))
            Segmented(
                listOf(false to stringResource(R.string.login_mode_sign_in), true to stringResource(R.string.login_mode_clock)),
                clockMode,
                "login_mode",
                Modifier.fillMaxWidth(),
            ) { clockMode = it; error = null; result = null; pin = "" }
            CodeBox(code, active = !codeDone, onClick = ::editCode)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (codeDone) {
                    Text(
                        (1..4).joinToString(" ") { if (it <= pin.length) "●" else "○" },
                        fontSize = 28.sp,
                        modifier = Modifier.testTag("pin_dots"),
                    )
                }
                PinPad(
                    enabled = !vm.busy,
                    onDigit = { d ->
                        if (!codeDone) { if (code.length < 3) code += d } else if (pin.length < 4) pin += d
                    },
                    onClear = { if (codeDone) pin = "" else code = "" },
                    onBack = { if (codeDone) pin = pin.dropLast(1) else code = code.dropLast(1) },
                )
            }
            if (!codeDone) {
                PrimaryButton(stringResource(R.string.login_next), "login_next", Modifier.fillMaxWidth(), enabled = code.isNotEmpty()) {
                    codeDone = true
                    error = null
                    result = null
                }
                Muted(stringResource(R.string.login_code_hint))
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Muted(stringResource(R.string.login_pin_hint), Modifier.weight(1f))
                    SmallAction(stringResource(R.string.login_change_code), "login_change_code", onClick = ::editCode)
                }
            }
            error?.let { ErrorText(it.text()) }
            result?.let { Body(it.text(), Modifier.testTag("clock_result"), bold = true) }
        }
    }
}

/** 員工編號那一格：看起來像輸入框，但用下面的數字鍵輸入；點它回到輸入編號 */
@Composable
private fun CodeBox(code: String, active: Boolean, onClick: () -> Unit) {
    val c = LocalTokens.current.colors
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .border(if (active) 2.dp else 1.dp, if (active) c.primary else c.outline, MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("login_code"),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(stringResource(R.string.login_code), style = MaterialTheme.typography.labelMedium, color = if (active) c.primary else c.muted)
        Text(code.ifEmpty { "—" }, fontSize = 22.sp, color = if (code.isEmpty()) c.muted else c.onSurface, modifier = Modifier.testTag("login_code_value"))
    }
}
