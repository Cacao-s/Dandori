package com.ruru.dandori.data

import com.ruru.dandori.db.Category
import com.ruru.dandori.db.DandoriDatabase
import com.ruru.dandori.db.Item
import com.ruru.dandori.db.MovesForItem
import java.time.Clock

/** 編輯品項時圖片怎麼處理 */
sealed interface ImageUpdate {
    data object Keep : ImageUpdate
    data object Remove : ImageUpdate
    class Set(val bytes: ByteArray) : ImageUpdate
}

/** 菜單（F4，全員）與庫存（F7：賣完全員；補貨、盤點限老闆） */
class MenuRepository(private val db: DandoriDatabase, private val clock: Clock = Clock.systemDefaultZone()) {
    private val q get() = db.menuQueries

    fun categories(): List<Category> = q.categories().executeAsList()

    fun items(): List<Item> = q.items().executeAsList()

    fun saveCategory(id: String?, name: String, sortOrder: Long) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) fail(Problem.NAME_REQUIRED)
        val now = clock.millis()
        if (id == null) q.insertCategory(newId(), trimmed, sortOrder, now, now) else q.updateCategory(trimmed, sortOrder, now, id)
    }

    fun deleteCategory(id: String) {
        if (q.itemCountInCategory(id).executeAsOne() > 0) fail(Problem.CATEGORY_NOT_EMPTY)
        val now = clock.millis()
        q.deleteCategory(now, now, id)
    }

    fun saveItem(
        id: String?,
        categoryId: String?,
        name: String,
        price: Long?,
        earnsPoints: Boolean,
        trackStock: Boolean,
        sortOrder: Long,
        image: ImageUpdate = ImageUpdate.Keep,
    ): String {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) fail(Problem.NAME_REQUIRED)
        if (categoryId == null || categories().none { it.id == categoryId }) fail(Problem.CATEGORY_REQUIRED)
        if (price == null || price < 0) fail(Problem.PRICE_INVALID)
        if (image is ImageUpdate.Set && (image.bytes.isEmpty() || image.bytes.size > MAX_IMAGE_BYTES)) fail(Problem.IMAGE_INVALID)
        val now = clock.millis()
        val itemId = id ?: newId()
        db.transaction {
            if (id == null) {
                q.insertItem(itemId, categoryId, trimmed, price, earnsPoints.toDb(), trackStock.toDb(), sortOrder, now, now)
            } else {
                q.updateItem(categoryId, trimmed, price, earnsPoints.toDb(), trackStock.toDb(), sortOrder, now, itemId)
            }
            when (image) {
                ImageUpdate.Keep -> Unit
                ImageUpdate.Remove -> q.deleteImage(itemId)
                is ImageUpdate.Set -> q.setImage(itemId, image.bytes, now)
            }
        }
        return itemId
    }

    /** 刪除是下架；過去的訂單照樣顯示原本的品名與價格。圖片不再需要，一起刪掉 */
    fun deleteItem(id: String) {
        val now = clock.millis()
        db.transaction {
            q.deleteItem(now, now, id)
            q.deleteImage(id)
        }
    }

    /** 有圖片的品項 → 圖片最後更新時間（畫面用來判斷快取是否過期） */
    fun imageStamps(): Map<String, Long> = q.imageStamps().executeAsList().associate { it.item_id to it.updated_at }

    fun image(itemId: String): ByteArray? = q.imageOf(itemId).executeAsOneOrNull()

    fun setSoldOut(id: String, soldOut: Boolean) = q.setSoldOut(soldOut.toDb(), clock.millis(), id)

    fun stockLevels(): Map<String, Long> = q.stockLevels().executeAsList().associate { it.item_id to (it.qty ?: 0) }

    fun stockOf(itemId: String): Long = q.stockOf(itemId).executeAsOne()

    fun moves(itemId: String): List<MovesForItem> = q.movesForItem(itemId).executeAsList()

    fun restock(actor: Actor, itemId: String, qty: Long?, note: String?) {
        requireOwner(actor)
        if (qty == null || qty <= 0) fail(Problem.QTY_INVALID)
        val item = q.itemById(itemId).executeAsOneOrNull()
        if (item == null || item.deleted_at != null || !item.track_stock.fromDb()) fail(Problem.ITEM_GONE)
        q.insertStockMove(newId(), itemId, qty, "restock", null, actor.id, note.blankToNull(), clock.millis())
    }

    /** 盤點：只處理有填的品項，差額寫成調整紀錄；回傳寫了幾筆 */
    fun submitCount(actor: Actor, actual: Map<String, Long>): Int {
        requireOwner(actor)
        if (actual.values.any { it < 0 }) fail(Problem.QTY_INVALID)
        var written = 0
        db.transaction {
            val now = clock.millis()
            actual.forEach { (itemId, counted) ->
                val item = q.itemById(itemId).executeAsOneOrNull()
                if (item == null || !item.track_stock.fromDb()) fail(Problem.ITEM_GONE)
                val diff = counted - q.stockOf(itemId).executeAsOne()
                if (diff != 0L) {
                    q.insertStockMove(newId(), itemId, diff, "count", null, actor.id, null, now)
                    written++
                }
            }
        }
        return written
    }

    companion object {
        /** 縮過的圖通常 10～30 KB；超過這個大小表示沒經過縮圖，拒絕 */
        const val MAX_IMAGE_BYTES = 512 * 1024
    }
}
