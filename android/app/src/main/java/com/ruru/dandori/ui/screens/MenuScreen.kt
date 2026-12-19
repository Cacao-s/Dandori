@file:OptIn(ExperimentalLayoutApi::class)

package com.ruru.dandori.ui.screens

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.sp
import android.graphics.BitmapFactory
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ruru.dandori.R
import com.ruru.dandori.data.AppError
import com.ruru.dandori.data.ImageUpdate
import com.ruru.dandori.data.fromDb
import com.ruru.dandori.db.Category
import com.ruru.dandori.db.Item
import com.ruru.dandori.ui.AppViewModel
import com.ruru.dandori.ui.ImageOrLetter
import com.ruru.dandori.ui.ItemImage
import com.ruru.dandori.ui.components.Body
import com.ruru.dandori.ui.components.Cell
import com.ruru.dandori.ui.components.CheckRow
import com.ruru.dandori.ui.components.EmptyText
import com.ruru.dandori.ui.components.Field
import com.ruru.dandori.ui.components.FormDialog
import com.ruru.dandori.ui.components.Heading
import com.ruru.dandori.ui.components.Muted
import com.ruru.dandori.ui.components.Panel
import com.ruru.dandori.ui.components.PrimaryButton
import com.ruru.dandori.ui.components.SecondaryButton
import com.ruru.dandori.ui.components.Segmented
import com.ruru.dandori.ui.components.SmallAction
import com.ruru.dandori.ui.components.TableRow
import com.ruru.dandori.ui.message
import com.ruru.dandori.ui.money
import com.ruru.dandori.ui.text
import com.ruru.dandori.ui.theme.LocalTokens

/** 菜單（F4，全員）：左邊類別、右邊品項 */
@Composable
fun MenuScreen(vm: AppViewModel) {
    val v = vm.dataVersion
    val categories = remember(v) { vm.menu.categories() }
    val items = remember(v) { vm.menu.items() }
    val stock = remember(v) { vm.menu.stockLevels() }
    val images = remember(v) { vm.menu.imageStamps() }
    var selectedId by remember { mutableStateOf<String?>(null) }
    val selected = categories.firstOrNull { it.id == selectedId } ?: categories.firstOrNull()
    var editCategory by remember { mutableStateOf<Category?>(null) }
    var newCategory by remember { mutableStateOf(false) }
    var editItem by remember { mutableStateOf<Item?>(null) }
    var newItem by remember { mutableStateOf(false) }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Panel(Modifier.width(260.dp).fillMaxHeight()) {
            Heading(stringResource(R.string.menu_categories))
            if (categories.isEmpty()) EmptyText(stringResource(R.string.menu_no_category))
            LazyColumn(Modifier.weight(1f, fill = false)) {
                items(categories, key = { it.id }) { c ->
                    val c2 = LocalTokens.current.colors
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(if (c.id == selected?.id) c2.surfaceAlt else c2.surface, MaterialTheme.shapes.small)
                            .clickable { selectedId = c.id }
                            .padding(horizontal = 8.dp)
                            .testTag("category_${c.name}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Body(c.name, Modifier.weight(1f), bold = c.id == selected?.id)
                        SmallAction(stringResource(R.string.edit), "category_edit_${c.name}") { editCategory = c }
                    }
                }
            }
            SecondaryButton(stringResource(R.string.menu_add_category), "menu_add_category") { newCategory = true }
        }
        Panel(Modifier.weight(1f).fillMaxHeight()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Heading(selected?.let { stringResource(R.string.menu_items_of, it.name) } ?: stringResource(R.string.menu_items), Modifier.weight(1f))
                if (selected != null) PrimaryButton(stringResource(R.string.menu_add_item), "menu_add_item") { vm.pickedImage = null; newItem = true }
            }
            val shown = items.filter { it.category_id == selected?.id }
            TableRow(header = true) {
                Box(Modifier.size(48.dp))
                Cell(stringResource(R.string.menu_col_name), 2f, bold = true)
                Cell(stringResource(R.string.menu_col_price), 1f, bold = true)
                Cell(stringResource(R.string.menu_col_points), 1f, bold = true)
                Cell(stringResource(R.string.menu_col_track), 1f, bold = true)
                Cell(stringResource(R.string.menu_col_left), 1f, bold = true)
                Cell(stringResource(R.string.menu_col_sold_out), 1f, bold = true)
                Cell("", 1f)
            }
            if (selected != null && shown.isEmpty()) EmptyText(stringResource(R.string.menu_no_item))
            LazyColumn {
                items(shown, key = { it.id }) { item ->
                    TableRow(Modifier.testTag("menu_item_${item.name}")) {
                        ItemImage(vm, item.id, images[item.id], item.name, Modifier.size(48.dp).clip(MaterialTheme.shapes.small), letterSize = 18.sp)
                        Cell(item.name, 2f)
                        Cell(money(item.price), 1f)
                        Cell(if (item.earns_points.fromDb()) "✓" else "－", 1f)
                        Cell(if (item.track_stock.fromDb()) "✓" else "－", 1f)
                        Cell(if (item.track_stock.fromDb()) (stock[item.id] ?: 0).toString() else "－", 1f)
                        Row(Modifier.weight(1f)) {
                            Switch(item.sold_out.fromDb(), { on -> vm.act { vm.menu.setSoldOut(item.id, on) } }, Modifier.testTag("sold_out_${item.name}"))
                        }
                        Row(Modifier.weight(1f)) { SmallAction(stringResource(R.string.edit), "item_edit_${item.name}") { vm.pickedImage = null; editItem = item } }
                    }
                }
            }
        }
    }

    if (newCategory || editCategory != null) {
        CategoryDialog(vm, editCategory, categories.size.toLong()) { newCategory = false; editCategory = null }
    }
    if (newItem || editItem != null) {
        ItemDialog(vm, editItem, editItem?.let { images[it.id] }, categories, selected?.id, items.size.toLong()) { newItem = false; editItem = null }
    }
}

@Composable
private fun CategoryDialog(vm: AppViewModel, category: Category?, nextSort: Long, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(category?.name.orEmpty()) }
    var sort by remember { mutableStateOf((category?.sort_order ?: nextSort).toString()) }
    var error by remember { mutableStateOf<AppError?>(null) }
    FormDialog(
        stringResource(if (category == null) R.string.menu_add_category else R.string.menu_edit_category),
        stringResource(R.string.save),
        error?.message()?.text(),
        onConfirm = { error = vm.attempt { vm.menu.saveCategory(category?.id, name, sort.toLongOrNull() ?: 0) }; if (error == null) onDismiss() },
        onDismiss = onDismiss,
        extra = category?.let {
            { SmallAction(stringResource(R.string.delete), "category_delete", danger = true) { error = vm.attempt { vm.menu.deleteCategory(it.id) }; if (error == null) onDismiss() } }
        },
    ) {
        Field(stringResource(R.string.menu_category_name), name, { name = it }, "category_name", Modifier.fillMaxWidth(), placeholder = stringResource(R.string.menu_category_example))
        Field(stringResource(R.string.menu_sort), sort, { sort = it.filter(Char::isDigit) }, "category_sort", number = true)
    }
}

@Composable
private fun ItemDialog(vm: AppViewModel, item: Item?, imageStamp: Long?, categories: List<Category>, defaultCategory: String?, nextSort: Long, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(item?.name.orEmpty()) }
    var price by remember { mutableStateOf(item?.price?.toString().orEmpty()) }
    var categoryId by remember { mutableStateOf(item?.category_id ?: defaultCategory) }
    var earns by remember { mutableStateOf(item?.earns_points?.fromDb() ?: true) }
    var track by remember { mutableStateOf(item?.track_stock?.fromDb() ?: false) }
    var sort by remember { mutableStateOf((item?.sort_order ?: nextSort).toString()) }
    var image by remember { mutableStateOf<ImageUpdate>(ImageUpdate.Keep) }
    var error by remember { mutableStateOf<AppError?>(null) }
    // 相片挑選器選好、縮好的圖由 MainActivity 放進 vm.pickedImage
    LaunchedEffect(vm.pickedImage) {
        vm.pickedImage?.let { image = ImageUpdate.Set(it); vm.pickedImage = null }
    }
    FormDialog(
        stringResource(if (item == null) R.string.menu_add_item else R.string.menu_edit_item),
        stringResource(R.string.save),
        error?.message()?.text(),
        onConfirm = {
            error = vm.attempt { vm.menu.saveItem(item?.id, categoryId, name, price.toLongOrNull(), earns, track, sort.toLongOrNull() ?: 0, image) }
            if (error == null) onDismiss()
        },
        onDismiss = onDismiss,
        extra = item?.let {
            { SmallAction(stringResource(R.string.menu_delete_item), "item_delete", danger = true) { vm.act { vm.menu.deleteItem(it.id) }; onDismiss() } }
        },
    ) {
        Field(stringResource(R.string.menu_col_name), name, { name = it }, "item_name", Modifier.fillMaxWidth())
        Field(stringResource(R.string.menu_col_price), price, { price = it.filter(Char::isDigit).take(6) }, "item_price", number = true)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Body(stringResource(R.string.menu_category))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.forEach { c ->
                    FilterChip(categoryId == c.id, { categoryId = c.id }, { Text(c.name) }, Modifier.testTag("item_category_${c.name}"))
                }
            }
        }
        CheckRow(stringResource(R.string.menu_earns_points), earns, "item_earns") { earns = it }
        CheckRow(stringResource(R.string.menu_track_stock), track, "item_track") { track = it }
        Field(stringResource(R.string.menu_sort), sort, { sort = it.filter(Char::isDigit) }, "item_sort", number = true)
        ImageEditor(vm, item, imageStamp, name, image) { image = it }
    }
}

/** 品項圖片：用系統的相片挑選器選圖，縮小後存在這台平板的資料庫，不經過網路 */
@Composable
private fun ImageEditor(vm: AppViewModel, item: Item?, stamp: Long?, name: String, image: ImageUpdate, onChange: (ImageUpdate) -> Unit) {
    val hasImage = image is ImageUpdate.Set || (image == ImageUpdate.Keep && stamp != null)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Body(stringResource(R.string.item_image))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val preview = Modifier.size(88.dp).clip(MaterialTheme.shapes.small).testTag("item_image_preview")
            when {
                image is ImageUpdate.Set -> {
                    val bitmap = remember(image) { BitmapFactory.decodeByteArray(image.bytes, 0, image.bytes.size)?.asImageBitmap() }
                    ImageOrLetter(bitmap, name.ifBlank { "?" }, preview)
                }
                image == ImageUpdate.Keep && item != null && stamp != null -> ItemImage(vm, item.id, stamp, name, preview)
                else -> ImageOrLetter(null, name.ifBlank { "?" }, preview)
            }
            SecondaryButton(stringResource(if (hasImage) R.string.item_image_change else R.string.item_image_pick), "item_image_pick") { vm.requestImage?.invoke() }
            if (hasImage) SmallAction(stringResource(R.string.item_image_remove), "item_image_remove", danger = true) { onChange(ImageUpdate.Remove) }
        }
        Muted(stringResource(R.string.item_image_hint))
    }
}
