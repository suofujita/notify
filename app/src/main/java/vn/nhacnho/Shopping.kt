package vn.nhacnho

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Một món trong danh sách cần mua. [price] = giá dự kiến/thực tế (₫), 0 = chưa nhập. */
data class ShopItem(
    val id: Long,
    val name: String,
    val qty: String = "",
    val price: Long = 0L,
    val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val doneAt: Long = 0L,
    val expenseId: Int = 0, // khoản chi đã ghi khi mua (0 = chưa ghi)
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("qty", qty).put("price", price).put("done", done)
        .put("createdAt", createdAt).put("doneAt", doneAt).put("expenseId", expenseId)

    companion object {
        fun fromJson(o: JSONObject) = ShopItem(
            o.optLong("id"), o.optString("name"), o.optString("qty"), o.optLong("price"),
            o.optBoolean("done"), o.optLong("createdAt"), o.optLong("doneAt"), o.optInt("expenseId"),
        )
    }
}

/** Danh sách cần mua, lưu trong SharedPreferences "shopping". */
object ShoppingStore {
    private val _items = MutableStateFlow<List<ShopItem>>(emptyList())
    val items: StateFlow<List<ShopItem>> = _items
    private var loaded = false

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("shopping", Context.MODE_PRIVATE)

    @Synchronized
    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        val arr = runCatching { JSONArray(prefs(ctx).getString("items", "[]")) }.getOrElse { JSONArray() }
        _items.value = (0 until arr.length()).map { ShopItem.fromJson(arr.getJSONObject(it)) }
    }

    @Synchronized
    private fun save(ctx: Context, list: List<ShopItem>) {
        _items.value = list
        prefs(ctx).edit().putString("items", JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()).apply()
    }

    fun upsert(ctx: Context, item: ShopItem) {
        load(ctx)
        val list = _items.value
        val idx = list.indexOfFirst { it.id == item.id }
        save(ctx, if (idx >= 0) list.toMutableList().also { it[idx] = item } else list + item)
    }

    fun add(ctx: Context, name: String, qty: String = "", price: Long = 0L) =
        upsert(ctx, ShopItem(System.currentTimeMillis(), name, qty, price))

    fun delete(ctx: Context, id: Long) = save(ctx, _items.value.filter { it.id != id })

    fun deleteDone(ctx: Context) = save(ctx, _items.value.filter { !it.done })

    /** Ghi món đã mua vào Chi tiêu hôm nay (loại "Mua sắm"). */
    fun logExpense(ctx: Context, item: ShopItem): ShopItem {
        if (item.price <= 0 || item.expenseId != 0) return item
        val repo = Repo.get(ctx)
        val id = repo.newId()
        val note = item.name + (if (item.qty.isNotBlank()) " (${item.qty})" else "")
        repo.upsertExpense(Expense(id, dayKey(System.currentTimeMillis()), item.price, "🛒 Mua sắm", note))
        return item.copy(expenseId = id).also { upsert(ctx, it) }
    }
}
