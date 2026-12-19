@file:OptIn(ExperimentalComposeUiApi::class)

package com.ruru.dandori.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ruru.dandori.R
import com.ruru.dandori.ui.theme.LocalTokens

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val tokens = LocalTokens.current
    Column(
        modifier
            .background(tokens.colors.surface, MaterialTheme.shapes.medium)
            .border(1.dp, tokens.colors.outline, MaterialTheme.shapes.medium)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
fun Title(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

@Composable
fun Heading(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

@Composable
fun Body(text: String, modifier: Modifier = Modifier, bold: Boolean = false) =
    Text(text, modifier, style = MaterialTheme.typography.bodyLarge, fontWeight = if (bold) FontWeight.SemiBold else null)

@Composable
fun Muted(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = LocalTokens.current.colors.muted)

@Composable
fun ErrorText(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.testTag("error"), style = MaterialTheme.typography.bodyMedium, color = LocalTokens.current.colors.danger)

@Composable
fun EmptyText(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.bodyLarge, color = LocalTokens.current.colors.muted)

@Composable
fun PrimaryButton(text: String, tag: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    Button(onClick, modifier.heightIn(min = 48.dp).testTag(tag), enabled = enabled) { Text(text, fontSize = 16.sp) }

@Composable
fun SecondaryButton(text: String, tag: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    OutlinedButton(onClick, modifier.heightIn(min = 48.dp).testTag(tag), enabled = enabled) { Text(text, fontSize = 16.sp) }

@Composable
fun DangerButton(text: String, tag: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalTokens.current.colors
    Button(
        onClick,
        modifier.heightIn(min = 48.dp).testTag(tag),
        colors = ButtonDefaults.buttonColors(containerColor = c.danger, contentColor = c.onDanger),
    ) { Text(text, fontSize = 16.sp) }
}

@Composable
fun SmallAction(text: String, tag: String, modifier: Modifier = Modifier, danger: Boolean = false, onClick: () -> Unit) =
    TextButton(onClick, modifier.testTag(tag)) {
        Text(text, color = if (danger) LocalTokens.current.colors.danger else MaterialTheme.colorScheme.primary)
    }

@Composable
fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    number: Boolean = false,
    singleLine: Boolean = true,
    placeholder: String? = null,
    secret: Boolean = false,
    phone: Boolean = false,
    onDone: (() -> Unit)? = null,
) = OutlinedTextField(
    value = value,
    onValueChange = onChange,
    label = { Text(label) },
    placeholder = placeholder?.let { { Text(it) } },
    singleLine = singleLine,
    visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
    // 有 onDone 的欄位，按鍵盤上的完成鍵就直接送出，不用先收鍵盤再找按鈕
    keyboardOptions = KeyboardOptions(
        keyboardType = when {
            secret -> KeyboardType.NumberPassword
            phone -> KeyboardType.Phone
            number -> KeyboardType.Number
            else -> KeyboardType.Unspecified
        },
        imeAction = if (onDone != null) ImeAction.Done else ImeAction.Default,
    ),
    keyboardActions = KeyboardActions(onDone = onDone?.let { done -> { done() } }),
    modifier = modifier.testTag(tag),
)

/** 登入用的數字鍵盤 */
@Composable
fun PinPad(enabled: Boolean, onDigit: (Char) -> Unit, onClear: () -> Unit, onBack: () -> Unit) {
    val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("C", "0", "<"))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    val (label, tag) = when (key) {
                        "C" -> stringResource(R.string.pin_clear) to "key_clear"
                        "<" -> stringResource(R.string.pin_backspace) to "key_back"
                        else -> key to "key_$key"
                    }
                    OutlinedButton(
                        onClick = {
                            when (key) {
                                "C" -> onClear()
                                "<" -> onBack()
                                else -> onDigit(key[0])
                            }
                        },
                        enabled = enabled,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.width(88.dp).height(64.dp).testTag(tag),
                    ) { Text(label, fontSize = if (key.length == 1 && key[0].isDigit()) 22.sp else 16.sp, maxLines = 1) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T, tag: String, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    // Material 的 SegmentedButtonRow 用最小寬度排版，中文一個字就能斷行，選項會被截成「第二」「指定」。
    // 先量最長的選項，讓每一格至少放得下它（加上打勾圖示與左右留白）
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val density = LocalDensity.current
    val minWidth = remember(options, style) {
        with(density) { options.maxOf { measurer.measure(it.second, style).size.width }.toDp() } + 56.dp
    }
    SingleChoiceSegmentedButtonRow(modifier.testTag(tag)) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = value == selected,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                modifier = Modifier.defaultMinSize(minWidth = minWidth).testTag("${tag}_$index"),
            ) { Text(label, maxLines = 1) }
        }
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, tag: String, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Body(label, Modifier.weight(1f, fill = false))
        Switch(checked, onChange, Modifier.testTag(tag))
    }
}

@Composable
fun CheckRow(label: String, checked: Boolean, tag: String, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, onChange, Modifier.testTag(tag))
        Body(label)
    }
}

/** 表格的一列：每格用 weight 分配寬度 */
@Composable
fun TableRow(modifier: Modifier = Modifier, header: Boolean = false, content: @Composable RowScope.() -> Unit) {
    val c = LocalTokens.current.colors
    Row(
        modifier
            .fillMaxWidth()
            .then(if (header) Modifier.background(c.surfaceAlt) else Modifier)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
fun RowScope.Cell(text: String, weight: Float, bold: Boolean = false, muted: Boolean = false) = Text(
    text,
    Modifier.weight(weight),
    maxLines = 2,
    overflow = TextOverflow.Ellipsis,
    fontWeight = if (bold) FontWeight.SemiBold else null,
    color = if (muted) LocalTokens.current.colors.muted else MaterialTheme.colorScheme.onSurface,
)

@Composable
fun FormDialog(
    title: String,
    confirmLabel: String,
    error: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    extra: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    AlertDialog(
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                content()
                error?.let { ErrorText(it) }
            }
        },
        confirmButton = { PrimaryButton(confirmLabel, "dialog_confirm", onClick = onConfirm) },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                extra?.invoke()
                SecondaryButton(stringResource(R.string.cancel), "dialog_cancel", onClick = onDismiss)
            }
        },
    )
}

@Composable
fun ConfirmDialog(title: String, text: String, confirmLabel: String, danger: Boolean = false, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Body(text) },
        confirmButton = {
            if (danger) DangerButton(confirmLabel, "confirm_ok", onClick = onConfirm) else PrimaryButton(confirmLabel, "confirm_ok", onClick = onConfirm)
        },
        dismissButton = { SecondaryButton(stringResource(R.string.cancel), "confirm_cancel", onClick = onDismiss) },
    )
}

/** 頁首：標題＋右邊的按鈕 */
@Composable
fun PageHeader(title: String, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Title(title, Modifier.weight(1f))
        actions()
    }
}

@Composable
fun Badge(text: String, danger: Boolean = false) {
    val c = LocalTokens.current.colors
    Box(
        Modifier
            .background(if (danger) c.danger else c.surfaceAlt, MaterialTheme.shapes.small)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = if (danger) c.onDanger else c.onSurface)
    }
}
