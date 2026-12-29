package id.lestari.mobile.data.local

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import id.lestari.mobile.data.model.Product
import id.lestari.mobile.data.model.WholesalePrice
import org.json.JSONArray
import org.json.JSONObject

/** The order of a product list, by the columns of its query. Products whose stock isn't tracked come last by stock. */
enum class ProductSort(internal val order: String) { NAME(""), PRICE("selling_price, "), STOCK("track_stock DESC, stock, ") }

/** The products of the branch, as of the last download and minus what was sold since. */
class ProductStore(private val database: Database) {

    /**
     * What the cashier sees: products without variants, and parents once for all their variants.
     *
     * [text] is a full-text search: every word has to start a word of the name, the variant, the SKU or the barcode, in any
     * order. "kaos l" finds the parent of "Kaos polos / L".
     */
    fun find(text: String = "", categoryId: String? = null, limit: Int = 300, sort: ProductSort = ProductSort.NAME): List<Product> {
        val match = matchOf(text)
        val conditions = mutableListOf("p.parent_id IS NULL")
        val args = mutableListOf<Any?>()
        if (match != null) {
            conditions += "p.id IN (SELECT COALESCE(f.parent_id, f.id) FROM products_fts JOIN products f ON f.row = products_fts.docid WHERE products_fts MATCH ?)"
            args += match
        } else if (text.isNotBlank()) {
            return emptyList() // only signs: no word to look for
        }
        if (categoryId != null) {
            conditions += "p.category_id = ?"
            args += categoryId
        }
        args += limit
        return database.readableDatabase.list(
            "SELECT $COLUMNS FROM products p WHERE ${conditions.joinToString(" AND ")} ORDER BY ${sort.order}p.name COLLATE NOCASE, p.row LIMIT ?",
            *args.toTypedArray(),
        ) { product() }
    }

    fun byId(id: String): Product? = database.readableDatabase.first("SELECT $COLUMNS FROM products p WHERE p.id = ?", id) { product() }

    /** The product with a scanned code: its barcode, or its SKU when it has none on its label. */
    fun byCode(code: String): Product? = database.readableDatabase.first(
        "SELECT $COLUMNS FROM products p WHERE p.barcode = ?1 OR p.sku = ?1 COLLATE NOCASE ORDER BY p.barcode IS NOT ?1 LIMIT 1", code.trim(),
    ) { product() }

    fun variantsOf(parentId: String): List<Product> =
        database.readableDatabase.list("SELECT $COLUMNS FROM products p WHERE p.parent_id = ? ORDER BY p.id", parentId) { product() }

    fun count(): Int = database.readableDatabase.first("SELECT COUNT(*) FROM products WHERE NOT has_variants") { getInt(0) } ?: 0

    companion object {
        private const val VARIANTS = "FROM products v WHERE v.parent_id = p.id AND v.is_available"

        private const val COLUMNS = """p.id, p.parent_id, p.variant_name, p.has_variants, p.name, p.item_type, p.sku, p.barcode, p.category_id, p.unit
            , CASE WHEN p.has_variants THEN (SELECT COALESCE(MIN(v.selling_price), 0) $VARIANTS) ELSE p.selling_price END AS selling_price
            , p.price_type, p.discount_type, p.discount_value, p.wholesale_prices, p.track_stock
            , CASE WHEN p.has_variants THEN (SELECT COALESCE(SUM(v.stock), 0) $VARIANTS) ELSE p.stock END AS stock
            , p.minimum_stock
            , CASE WHEN p.has_variants THEN EXISTS(SELECT 1 $VARIANTS) ELSE p.is_available END AS is_available"""

        private val NOT_WORD = Regex("[^\\p{L}\\p{N}]+")

        /** The FTS query of a search text: `"kaos*" "l*"`, or null without a word. Quotes keep words like OR plain words. */
        internal fun matchOf(text: String): String? =
            text.lowercase().split(NOT_WORD).filter { it.isNotEmpty() }.joinToString(" ") { "\"$it*\"" }.ifEmpty { null }

        private fun Cursor.product() = Product(
            id = text("id"),
            name = text("name"),
            sellingPrice = double("selling_price"),
            parentId = textOrNull("parent_id"),
            variantName = textOrNull("variant_name"),
            hasVariants = flag("has_variants"),
            itemType = text("item_type"),
            sku = text("sku"),
            barcode = textOrNull("barcode"),
            categoryId = textOrNull("category_id"),
            unit = textOrNull("unit"),
            priceType = text("price_type"),
            discountType = textOrNull("discount_type"),
            discountValue = doubleOrNull("discount_value"),
            wholesalePrices = wholesalePrices(text("wholesale_prices")),
            trackStock = flag("track_stock"),
            stock = double("stock"),
            minimumStock = doubleOrNull("minimum_stock"),
            isAvailable = flag("is_available"),
        )

        private fun wholesalePrices(json: String): List<WholesalePrice> =
            if (json == "[]") emptyList() else JSONArray(json).map { WholesalePrice(it.optDouble("min_quantity", 0.0), it.optDouble("price", 0.0)) }
    }
}

/** Stores a downloaded product. Its stock doesn't have the sales yet that the phone still has to send: they come off. */
internal fun SQLiteDatabase.saveProduct(json: JSONObject) {
    val id = json.getString("id")
    val unsent = first(
        """SELECT (SELECT COALESCE(SUM(i.quantity), 0) FROM sale_items i JOIN sales s ON s.id = i.sale_id WHERE s.sync_state <> 1 AND i.product_id = ?1)
            - (SELECT COALESCE(SUM(i.quantity), 0) FROM return_items i JOIN returns r ON r.id = i.return_id WHERE r.sync_state <> 1 AND i.product_id = ?1)""", id,
    ) { getDouble(0) } ?: 0.0
    val row = values(
        "id" to id,
        "parent_id" to json.textOrNull("parent_id"),
        "variant_name" to json.textOrNull("variant_name"),
        "has_variants" to json.optBoolean("has_variants"),
        "name" to json.text("name"),
        "item_type" to json.text("item_type"),
        "sku" to json.text("sku"),
        "barcode" to json.textOrNull("barcode"),
        "category_id" to json.textOrNull("category_id"),
        "unit" to json.textOrNull("unit"),
        "selling_price" to json.getDouble("selling_price"),
        "price_type" to json.text("price_type"),
        "discount_type" to json.textOrNull("discount_type"),
        "discount_value" to json.doubleOrNull("discount_value"),
        "wholesale_prices" to (json.optJSONArray("wholesale_prices") ?: JSONArray()).toString(),
        "track_stock" to json.optBoolean("track_stock"),
        "stock" to json.optDouble("stock", 0.0) - unsent,
        "minimum_stock" to json.doubleOrNull("minimum_stock"),
        "is_available" to json.optBoolean("is_available", true),
    )
    if (update("products", row, "id = ?", arrayOf(id)) == 0) {
        insertOrThrow("products", null, row)
    }
}

internal fun SQLiteDatabase.changeStock(productId: String, change: Double) {
    execSQL("UPDATE products SET stock = stock + ? WHERE id = ? AND track_stock", arrayOf<Any>(change, productId))
}
