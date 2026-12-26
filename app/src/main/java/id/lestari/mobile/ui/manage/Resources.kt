package id.lestari.mobile.ui.manage

import id.lestari.mobile.R

/** The lists the owner manages, and the reports. The same as the pages of the web back office, with the most used fields first. */
object Resources {
    val PRODUCTS = Resource(
        id = "products", title = R.string.m_products_services, singular = R.string.m_product, endpoint = "/products",
        help = R.string.m_items_you_sell_with_prices_stock_units,
        titleKey = "name", amountKey = "selling_price", lineKeys = listOf("stock", "category.name", "sku"),
        imageKey = "image_url",
        can = setOf(Can.CREATE, Can.READ, Can.UPDATE, Can.DELETE, Can.IMPORT, Can.EXPORT),
        searchHint = R.string.m_search_name_sku_or_barcode,
        sort = "sort=name&order=asc",
        filters = listOf(
            Field("category_id", R.string.m_category, Kind.SELECT, lookup = Lookups.categories),
            Field("item_type", R.string.m_type, Kind.SELECT, choices = listOf(Choice("product", R.string.m_product), Choice("service", R.string.m_service))),
            Field("stock_status", R.string.m_stock, Kind.SELECT, choices = listOf(Choice("in_stock", R.string.m_in_stock), Choice("low", R.string.m_low_stock), Choice("out", R.string.m_out_of_stock))),
        ),
        columns = listOf(
            Field("name", R.string.m_name),
            Field("sku", R.string.m_sku),
            Field("category.name", R.string.m_category),
            Field("selling_price", R.string.m_selling_price, Kind.MONEY),
            Field("purchase_price", R.string.m_cost, Kind.MONEY),
            Field("stock", R.string.m_stock, Kind.NUMBER),
            Field("updated_at", R.string.m_updated, Kind.DATE_TIME),
        ),
        fields = listOf(
            heading(R.string.m_basic_information),
            Field("image_url", R.string.m_photo, Kind.IMAGE),
            Field("name", R.string.m_name, isRequired = true),
            Field("category_id", R.string.m_category, Kind.SELECT, lookup = Lookups.categories),
            Field("barcode", R.string.m_barcode, help = R.string.m_scan_the_barcode_on_the_goods_leave_blank, canScan = true),
            Field("sku", R.string.m_sku_code, help = R.string.m_leave_blank_to_generate_one_automatically),
            Field("unit", R.string.m_unit),
            heading(R.string.m_prices_and_stock),
            Field("selling_price", R.string.m_selling_price, Kind.MONEY, isRequired = true, requiredUnless = "variants", hideWith = "variants"),
            Field("purchase_price", R.string.m_purchase_price_cost, Kind.MONEY, hideWith = "variants"),
            Field("stock", R.string.m_current_stock, Kind.NUMBER, help = R.string.m_bought_goods_type_the_new_stock_and, hideWith = "variants", sendsShown = true),
            Field("minimum_stock", R.string.m_low_stock_alert_at, Kind.NUMBER, hideWith = "variants"),
            Field("variants", R.string.m_variants, Kind.ITEMS, help = R.string.m_e_g_sizes_or_colours_each_has_its_own, keepsId = true, fields = listOf(
                Field("name", R.string.m_variant),
                Field("selling_price", R.string.m_price, Kind.MONEY),
                Field("purchase_price", R.string.m_cost, Kind.MONEY),
                Field("stock", R.string.m_stock, Kind.NUMBER, sendsShown = true),
                Field("minimum_stock", R.string.m_alert_at, Kind.NUMBER),
                Field("barcode", R.string.m_barcode, canScan = true),
                Field("sku", R.string.m_sku),
                Field("is_available", R.string.m_for_sale, Kind.SWITCH, default = true),
            )),
            heading(R.string.m_more_options, isClosed = true),
            Field("item_type", R.string.m_type, Kind.SELECT, choices = listOf(Choice("product", R.string.m_product), Choice("service", R.string.m_service)), isRequired = true, default = "product"),
            Field("track_stock", R.string.m_track_stock, Kind.SWITCH, default = true),
            Field("price_type", R.string.m_price_type, Kind.SELECT, choices = listOf(Choice("single", R.string.m_single_price), Choice("wholesale", R.string.m_wholesale_tiers)), default = "single"),
            Field("wholesale_prices", R.string.m_wholesale_tiers, Kind.ITEMS, showIf = "price_type" to setOf("wholesale"), fields = listOf(
                Field("min_quantity", R.string.m_min_qty, Kind.NUMBER),
                Field("price", R.string.m_price, Kind.MONEY),
            )),
            Field("tax_id", R.string.m_tax, Kind.SELECT, lookup = Lookup("/taxes")),
            Field("discount_type", R.string.m_discount_type, Kind.SELECT, choices = listOf(Choice("percent", R.string.m_percent), Choice("amount", R.string.m_amount_rp))),
            Field("discount_value", R.string.m_discount_value, Kind.NUMBER),
            Field("units", R.string.m_multiple_units, Kind.ITEMS, help = R.string.m_e_g_sell_by_box_of_12_and_by_piece, fields = listOf(
                Field("name", R.string.m_unit),
                Field("conversion", R.string.m_qty_of_base_unit, Kind.NUMBER),
                Field("selling_price", R.string.m_price, Kind.MONEY),
                Field("barcode", R.string.m_barcode, canScan = true),
            )),
            Field("ingredients", R.string.m_recipe_raw_materials, Kind.ITEMS, help = R.string.m_stock_of_these_products_is_reduced_when, fields = listOf(
                Field("product_id", R.string.m_raw_material, Kind.SELECT, lookup = Lookups.products),
                Field("quantity", R.string.m_qty, Kind.NUMBER),
                Field("unit", R.string.m_unit, Kind.SELECT, choices = listOf(Choice("kg", R.string.m_kilogram_kg), Choice("ons", R.string.m_ons), Choice("g", R.string.m_gram_g), Choice("l", R.string.m_liter_l), Choice("ml", R.string.m_milliliter_ml), Choice("pcs", R.string.m_piece_pcs))),
            )),
            Field("shelf_location", R.string.m_shelf_location),
            Field("weight_grams", R.string.m_weight_grams, Kind.NUMBER),
            Field("track_imei", R.string.m_track_imei_serial_numbers, Kind.SWITCH),
            Field("description", R.string.m_notes, Kind.MULTILINE),
        ),
        importModes = listOf(Choice("create", R.string.m_add_new_products), Choice("update", R.string.m_update_existing_products_matched_by_sku)),
        actions = listOf(
            Action("barcodes", R.string.m_export_barcodes, method = "GET", path = "/products/barcodes", fileName = "barcodes.pdf", form = listOf(
                Field("product_ids", R.string.m_products_empty_all, Kind.MULTI_SELECT, lookup = Lookups.products),
                Field("symbology", R.string.m_barcode_type, Kind.SELECT, choices = listOf(Choice("auto", R.string.m_retail_ean_13_where_possible), Choice("code128", R.string.m_code_128), Choice("qr", R.string.m_qr_code)), default = "auto"),
                Field("copies", R.string.m_copies_per_product, Kind.NUMBER, default = 1, min = 1.0),
                Field("paper_size", R.string.m_paper, Kind.SELECT, choices = listOf(Choice("a4", R.string.m_a4), Choice("label_33x15", R.string.m_label_33x15), Choice("label_50x25", R.string.m_label_50x25)), default = "a4"),
                Field("show_price", R.string.m_print_price, Kind.SWITCH, default = true),
            )),
            Action("labels", R.string.m_export_label_maker, method = "GET", path = "/products/labels", fileName = "labels.xlsx", form = listOf(
                Field("product_ids", R.string.m_products_empty_all, Kind.MULTI_SELECT, lookup = Lookups.products),
            )),
        ),
        rowActions = listOf(
            Action("duplicate", R.string.m_duplicate, path = "/products/{id}/duplicate", success = R.string.m_product_duplicated),
            Action("history", R.string.m_stock_history, path = "{id}", opens = "stock-history"),
        ),
    )

    val STOCK = Resource(
        id = "stock", title = R.string.m_stock_management, singular = R.string.m_stock, endpoint = "/inventory/stocks",
        idKey = "product_id",
        help = R.string.m_current_stock_of_every_tracked_product,
        titleKey = "name", amountKey = "stock", lineKeys = listOf("sku", "category_name"),
        imageKey = "image_url",
        can = setOf(Can.IMPORT, Can.EXPORT),
        searchHint = R.string.m_search_product,
        filters = listOf(
            Field("category_id", R.string.m_category, Kind.SELECT, lookup = Lookups.categories),
            Field("stock_status", R.string.m_stock, Kind.SELECT, choices = listOf(Choice("low", R.string.m_low_stock), Choice("out", R.string.m_out_of_stock))),
        ),
        columns = listOf(
            Field("name", R.string.m_product),
            Field("sku", R.string.m_sku),
            Field("category_name", R.string.m_category),
            Field("stock", R.string.m_stock, Kind.NUMBER),
            Field("unit", R.string.m_unit),
            Field("minimum_stock", R.string.m_min, Kind.NUMBER),
            Field("stock_value", R.string.m_stock_value, Kind.MONEY),
        ),
        actions = listOf(
            Action("recalculate", R.string.m_recalculate_stock, path = "/inventory/stocks/recalculate", confirm = R.string.m_rebuild_stock_levels_from_the_transaction, success = R.string.m_stock_recalculation_started),
        ),
        rowActions = listOf(
            Action("adjust", R.string.m_adjust_stock, path = "/inventory/stocks/{product_id}/adjustments", success = R.string.m_stock_updated, values = mapOf("quantity" to "stock"), form = listOf(
                Field("mode", R.string.m_adjustment, Kind.SELECT, choices = listOf(Choice("set", R.string.m_set_to_exact_amount), Choice("add", R.string.m_add), Choice("subtract", R.string.m_subtract)), isRequired = true, default = "set"),
                Field("quantity", R.string.m_quantity, Kind.NUMBER, isRequired = true),
                Field("unit_cost", R.string.m_unit_cost_for_added_stock, Kind.MONEY, showIf = "mode" to setOf("add")),
                Field("reason", R.string.m_reason, Kind.SELECT, choices = listOf(Choice("correction", R.string.m_correction), Choice("damaged", R.string.m_damaged), Choice("expired", R.string.m_expired), Choice("lost", R.string.m_lost), Choice("received", R.string.m_received), Choice("other", R.string.m_other))),
                Field("note", R.string.m_note, Kind.MULTILINE),
            )),
            Action("history", R.string.m_movement_history, path = "{product_id}", opens = "stock-history"),
        ),
    )

    val CATEGORIES = Resource(
        id = "categories", title = R.string.m_categories, singular = R.string.m_category, endpoint = "/categories",
        titleKey = "name", lineKeys = listOf("product_count"),
        can = setOf(Can.CREATE, Can.READ, Can.UPDATE, Can.DELETE),
        searchHint = R.string.m_search_category,
        columns = listOf(
            Field("name", R.string.m_name),
            Field("color", R.string.m_color, Kind.COLOR),
            Field("sort_order", R.string.m_sort_order, Kind.NUMBER),
            Field("product_count", R.string.m_products, Kind.NUMBER),
            Field("description", R.string.m_description),
        ),
        fields = listOf(
            Field("name", R.string.m_name, isRequired = true),
            Field("color", R.string.m_color, Kind.COLOR, default = "#0f9d76"),
            Field("sort_order", R.string.m_sort_order, Kind.NUMBER),
            Field("product_count", R.string.m_products, Kind.NUMBER, isInForm = false),
            Field("description", R.string.m_description, Kind.MULTILINE),
        ),
    )

    val STOCK_OPNAMES = Resource(
        id = "stock-opnames", title = R.string.m_stock_opname, singular = R.string.m_stock_opname_2, endpoint = "/stock-opnames",
        help = R.string.m_physical_stock_counts_approving_an_opname,
        titleKey = "code", amountKey = "difference_value", lineKeys = listOf("opname_date", "status", "performed_by_name"),
        can = setOf(Can.CREATE, Can.READ, Can.DELETE, Can.IMPORT),
        columns = listOf(
            Field("code", R.string.m_number),
            Field("opname_date", R.string.m_date, Kind.DATE),
            Field("performed_by_name", R.string.m_counted_by),
            Field("item_count", R.string.m_items, Kind.NUMBER),
            Field("difference_value", R.string.m_difference_value, Kind.MONEY),
            Field("status", R.string.m_status, Kind.CODE),
        ),
        fields = listOf(
            Field("opname_date", R.string.m_date, Kind.DATE, isRequired = true),
            Field("performed_by_name", R.string.m_counted_by, isRequired = true),
            Field("performed_by_role", R.string.m_role, Kind.SELECT, choices = listOf(Choice("owner", R.string.m_owner), Choice("cashier", R.string.m_cashier)), isRequired = true),
            Field("items", R.string.m_counted_items, Kind.ITEMS, fields = listOf(
                Field("product_id", R.string.m_product, Kind.SELECT, lookup = Lookups.products),
                Field("physical_stock", R.string.m_counted_qty, Kind.NUMBER),
                Field("note", R.string.m_note),
            )),
            Field("note", R.string.m_note, Kind.MULTILINE),
        ),
        details = listOf(
            Field("code", R.string.m_number),
            Field("opname_date", R.string.m_date, Kind.DATE),
            Field("performed_by_name", R.string.m_counted_by),
            Field("status", R.string.m_status, Kind.CODE),
            Field("items", R.string.m_items, Kind.ITEMS, fields = listOf(
                Field("product_name", R.string.m_product),
                Field("system_stock", R.string.m_system, Kind.NUMBER),
                Field("physical_stock", R.string.m_counted, Kind.NUMBER),
                Field("difference", R.string.m_difference, Kind.NUMBER),
                Field("note", R.string.m_note),
            )),
            Field("note", R.string.m_note),
        ),
        rowActions = listOf(
            Action("approve", R.string.m_approve_apply, path = "/stock-opnames/{id}/approve", confirm = R.string.m_apply_counted_quantities_to_stock, success = R.string.m_stock_opname_applied, onlyIf = "status" to "pending"),
            Action("reject", R.string.m_reject, path = "/stock-opnames/{id}/reject", success = R.string.m_stock_opname_rejected, onlyIf = "status" to "pending", isDangerous = true, form = listOf(
                Field("reason", R.string.m_reason, Kind.MULTILINE),
            )),
            Action("download", R.string.m_download, method = "GET", path = "/stock-opnames/{id}/export", fileName = "stock-opname.xlsx"),
        ),
    )

    val SALES = Resource(
        id = "sales", title = R.string.m_sales, singular = R.string.m_sale, endpoint = "/sales",
        help = R.string.m_sales_recorded_by_the_cashier_app_open_a,
        titleKey = "receipt_number", amountKey = "grand_total", lineKeys = listOf("created_at", "cashier_name", "payment_method"),
        can = setOf(Can.READ, Can.DELETE, Can.EXPORT),
        searchHint = R.string.m_search_receipt_number_or_label,
        sort = "sort=created_at&order=desc",
        period = Period.ALL,
        filters = listOf(
            Field("payment_method", R.string.m_payment_method, Kind.SELECT, choices = listOf(Choice("cash", R.string.m_cash), Choice("debit", R.string.m_debit_card), Choice("credit_card", R.string.m_credit_card), Choice("qris", text = "QRIS"), Choice("e_wallet", R.string.m_e_wallet), Choice("bank_transfer", R.string.m_bank_transfer), Choice("other", R.string.m_other))),
            Field("cashier_id", R.string.m_cashier, Kind.SELECT, lookup = Lookups.staff),
        ),
        columns = listOf(
            Field("created_at", R.string.m_date, Kind.DATE_TIME),
            Field("receipt_number", R.string.m_receipt),
            Field("cashier_name", R.string.m_cashier),
            Field("payment_method", R.string.m_method, Kind.CODE),
            Field("grand_total", R.string.m_total, Kind.MONEY),
        ),
        details = listOf(
            Field("receipt_number", R.string.m_receipt_number),
            Field("created_at", R.string.m_date, Kind.DATE_TIME),
            Field("cashier_name", R.string.m_cashier),
            Field("payment_method", R.string.m_payment_method, Kind.CODE),
            Field("items", R.string.m_items, Kind.ITEMS, fields = listOf(
                Field("product_name", R.string.m_item),
                Field("variant_name", R.string.m_variant),
                Field("quantity", R.string.m_qty, Kind.NUMBER),
                Field("unit_price", R.string.m_price, Kind.MONEY),
                Field("discount_amount", R.string.m_discount, Kind.MONEY),
                Field("subtotal", R.string.m_subtotal, Kind.MONEY),
            )),
            Field("subtotal", R.string.m_subtotal, Kind.MONEY),
            Field("discount_total", R.string.m_discount, Kind.MONEY),
            Field("tax_total", R.string.m_tax, Kind.MONEY),
            Field("service_charge", R.string.m_service_charge, Kind.MONEY),
            Field("fee_total", R.string.m_fees, Kind.MONEY),
            Field("rounding", R.string.m_rounding, Kind.MONEY),
            Field("grand_total", R.string.m_total, Kind.MONEY),
            Field("paid_amount", R.string.m_paid, Kind.MONEY),
            Field("change_amount", R.string.m_change, Kind.MONEY),
            Field("profit", R.string.m_profit, Kind.MONEY),
            Field("label", R.string.m_label_table),
            Field("note", R.string.m_note),
        ),
        rowActions = listOf(
            Action("receipt", R.string.m_download_receipt, method = "GET", path = "/sales/{id}/receipt", fileName = "receipt.pdf"),
            Action("delivery_note", R.string.m_delivery_note, method = "GET", path = "/sales/{id}/delivery-note", fileName = "delivery-note.pdf"),
        ),
    )

    val SALES_RETURNS = Resource(
        id = "sales-returns", title = R.string.m_sales_returns, singular = R.string.m_sales_return, endpoint = "/sales-returns",
        titleKey = "return_number", amountKey = "refund_amount", lineKeys = listOf("created_at", "receipt_number"),
        can = setOf(Can.READ, Can.EXPORT),
        searchHint = R.string.m_search_receipt_number,
        sort = "sort=created_at&order=desc",
        period = Period.ALL,
        columns = listOf(
            Field("created_at", R.string.m_date, Kind.DATE_TIME),
            Field("return_number", R.string.m_return_no),
            Field("receipt_number", R.string.m_original_receipt),
            Field("item_count", R.string.m_items, Kind.NUMBER),
            Field("refund_amount", R.string.m_refund, Kind.MONEY),
            Field("cashier_name", R.string.m_by),
        ),
        details = listOf(
            Field("return_number", R.string.m_return_number),
            Field("receipt_number", R.string.m_original_receipt),
            Field("created_at", R.string.m_date, Kind.DATE_TIME),
            Field("refund_method", R.string.m_refund_method, Kind.CODE),
            Field("refund_amount", R.string.m_refund, Kind.MONEY),
            Field("reason", R.string.m_reason),
            Field("items", R.string.m_items, Kind.ITEMS, fields = listOf(
                Field("product_name", R.string.m_item),
                Field("quantity", R.string.m_qty, Kind.NUMBER),
                Field("unit_price", R.string.m_price, Kind.MONEY),
                Field("subtotal", R.string.m_subtotal, Kind.MONEY),
            )),
        ),
    )

    val FINANCE = Resource(
        id = "finance", title = R.string.m_cash_in_out, singular = R.string.m_entry, endpoint = "/finance-entries",
        help = R.string.m_income_and_expenses_outside_sales_rent,
        titleKey = "category", amountKey = "amount", lineKeys = listOf("entry_date", "type", "description"),
        can = setOf(Can.CREATE, Can.READ, Can.UPDATE, Can.DELETE, Can.EXPORT),
        sort = "sort=entry_date&order=desc",
        period = Period.ALL,
        filters = listOf(
            Field("type", R.string.m_type, Kind.SELECT, choices = listOf(Choice("income", R.string.m_income), Choice("expense", R.string.m_expense))),
        ),
        columns = listOf(
            Field("entry_date", R.string.m_date, Kind.DATE),
            Field("type", R.string.m_type, Kind.CODE),
            Field("category", R.string.m_category),
            Field("description", R.string.m_description),
            Field("amount", R.string.m_amount, Kind.MONEY),
            Field("payment_method", R.string.m_paid_with, Kind.CODE),
        ),
        fields = listOf(
            Field("entry_date", R.string.m_date, Kind.DATE, isRequired = true),
            Field("type", R.string.m_type, Kind.SELECT, choices = listOf(Choice("income", R.string.m_income), Choice("expense", R.string.m_expense)), isRequired = true),
            Field("category", R.string.m_category, isRequired = true),
            Field("amount", R.string.m_amount, Kind.MONEY, isRequired = true),
            Field("payment_method", R.string.m_paid_with, Kind.SELECT, choices = listOf(Choice("cash", R.string.m_cash), Choice("debit", R.string.m_debit_card), Choice("credit_card", R.string.m_credit_card), Choice("qris", text = "QRIS"), Choice("e_wallet", R.string.m_e_wallet), Choice("bank_transfer", R.string.m_bank_transfer), Choice("other", R.string.m_other))),
            Field("cash_drawer_id", R.string.m_cash_drawer, Kind.SELECT, lookup = Lookups.cashDrawers),
            Field("description", R.string.m_description, Kind.MULTILINE),
            Field("attachment_url", R.string.m_receipt_photo, Kind.IMAGE),
        ),
        lockedBy = "shift_id",
    )

    val REPORT_PROFIT_LOSS = Resource(
        id = "report-profit-loss", title = R.string.m_profit_loss, endpoint = "/reports/profit-loss",
        titleKey = "date", amountKey = "net_profit", lineKeys = listOf("gross_sales"),
        can = setOf(Can.EXPORT),
        period = Period.THIS_MONTH,
        summary = listOf(
            Field("gross_sales", R.string.m_sales, Kind.MONEY),
            Field("cost_of_goods_sold", R.string.m_cost_of_goods_sold, Kind.MONEY),
            Field("other_income", R.string.m_other_income, Kind.MONEY),
            Field("net_profit", R.string.m_net_profit, Kind.MONEY),
        ),
        columns = listOf(
            Field("date", R.string.m_date, Kind.DATE),
            Field("gross_sales", R.string.m_sales, Kind.MONEY),
            Field("discounts", R.string.m_discounts, Kind.MONEY),
            Field("cost_of_goods_sold", R.string.m_cogs, Kind.MONEY),
            Field("gross_profit", R.string.m_gross_profit, Kind.MONEY),
            Field("other_income", R.string.m_other_income, Kind.MONEY),
            Field("mdr_fees", R.string.m_mdr_fees, Kind.MONEY),
            Field("other_expenses", R.string.m_expenses, Kind.MONEY),
            Field("net_profit", R.string.m_net_profit, Kind.MONEY),
        ),
        chart = "date" to "net_profit",
    )

    val REPORT_CASH_FLOW = Resource(
        id = "report-cash-flow", title = R.string.m_cash_flow, endpoint = "/reports/cash-flow",
        titleKey = "description", amountKey = "amount", lineKeys = listOf("date", "type", "source"),
        can = setOf(Can.EXPORT),
        period = Period.THIS_MONTH,
        filters = listOf(
            Field("type", R.string.m_type, Kind.SELECT, choices = listOf(Choice("income", R.string.m_income), Choice("expense", R.string.m_expense))),
        ),
        summary = listOf(
            Field("total_income", R.string.m_income, Kind.MONEY),
            Field("total_expense", R.string.m_expense, Kind.MONEY),
            Field("net_cash_flow", R.string.m_net, Kind.MONEY),
        ),
        columns = listOf(
            Field("date", R.string.m_date, Kind.DATE_TIME),
            Field("type", R.string.m_type, Kind.CODE),
            Field("source", R.string.m_source, Kind.CODE),
            Field("category", R.string.m_category),
            Field("description", R.string.m_description),
            Field("amount", R.string.m_amount, Kind.MONEY),
        ),
    )

    val REPORT_CAPITAL = Resource(
        id = "report-capital", title = R.string.m_inventory_capital, endpoint = "/reports/capital",
        help = R.string.m_value_of_stock_on_hand_at_cost,
        titleKey = "product_name", amountKey = "capital_value", lineKeys = listOf("stock", "sku"),
        can = setOf(Can.EXPORT),
        searchHint = R.string.m_search_product,
        filters = listOf(
            Field("category_id", R.string.m_category, Kind.SELECT, lookup = Lookups.categories),
        ),
        summary = listOf(
            Field("total_capital", R.string.m_total_capital_in_stock, Kind.MONEY),
            Field("total_stock", R.string.m_units_in_stock, Kind.NUMBER),
        ),
        columns = listOf(
            Field("product_name", R.string.m_product),
            Field("sku", R.string.m_sku),
            Field("category_name", R.string.m_category),
            Field("stock", R.string.m_stock, Kind.NUMBER),
            Field("unit_cost", R.string.m_unit_cost, Kind.MONEY),
            Field("capital_value", R.string.m_capital, Kind.MONEY),
        ),
    )

    val REPORT_DAILY_SALES = Resource(
        id = "report-daily-sales", title = R.string.m_daily_sales, endpoint = "/reports/daily-sales",
        help = R.string.m_one_row_per_day_open_a_day_to_see_its,
        titleKey = "date", amountKey = "net_sales", lineKeys = listOf("transaction_count"),
        can = setOf(Can.EXPORT),
        period = Period.THIS_MONTH,
        summary = listOf(
            Field("transaction_count", R.string.m_transactions, Kind.NUMBER),
            Field("net_sales", R.string.m_net_sales, Kind.MONEY),
            Field("profit", R.string.m_profit, Kind.MONEY),
        ),
        columns = listOf(
            Field("date", R.string.m_date, Kind.DATE),
            Field("transaction_count", R.string.m_transactions, Kind.NUMBER),
            Field("gross_sales", R.string.m_gross, Kind.MONEY),
            Field("discounts", R.string.m_discounts, Kind.MONEY),
            Field("taxes", R.string.m_tax, Kind.MONEY),
            Field("net_sales", R.string.m_net, Kind.MONEY),
            Field("profit", R.string.m_profit, Kind.MONEY),
        ),
        details = listOf(
            Field("date", R.string.m_date, Kind.DATE),
            Field("sales", R.string.m_receipts_of_the_day, Kind.ITEMS, fields = listOf(
                Field("created_at", R.string.m_time, Kind.DATE_TIME),
                Field("receipt_number", R.string.m_receipt),
                Field("cashier_name", R.string.m_cashier),
                Field("payment_method", R.string.m_method, Kind.CODE),
                Field("grand_total", R.string.m_total, Kind.MONEY),
            )),
        ),
        detailPath = "/reports/daily-sales/{date}",
        actions = listOf(
            Action("resync", R.string.m_rebuild_report, path = "/reports/daily-sales/rebuild", confirm = R.string.m_rebuild_daily_totals_for_the_selected, success = R.string.m_rebuild_started, sendsPeriod = true),
        ),
    )

    val REPORT_SALES_TRANSACTIONS = Resource(
        id = "report-sales-transactions", title = R.string.m_sales_transactions, endpoint = "/reports/sales-transactions",
        titleKey = "receipt_number", amountKey = "grand_total", lineKeys = listOf("created_at", "cashier_name", "payment_method"),
        can = setOf(Can.EXPORT),
        searchHint = R.string.m_search_receipt_number,
        period = Period.TODAY,
        filters = listOf(
            Field("payment_method", R.string.m_payment_method, Kind.SELECT, choices = listOf(Choice("cash", R.string.m_cash), Choice("debit", R.string.m_debit_card), Choice("credit_card", R.string.m_credit_card), Choice("qris", text = "QRIS"), Choice("e_wallet", R.string.m_e_wallet), Choice("bank_transfer", R.string.m_bank_transfer), Choice("other", R.string.m_other))),
            Field("cashier_id", R.string.m_cashier, Kind.SELECT, lookup = Lookups.staff),
        ),
        summary = listOf(
            Field("transaction_count", R.string.m_transactions, Kind.NUMBER),
            Field("grand_total", R.string.m_total_billed, Kind.MONEY),
            Field("profit", R.string.m_profit, Kind.MONEY),
        ),
        columns = listOf(
            Field("created_at", R.string.m_date, Kind.DATE_TIME),
            Field("receipt_number", R.string.m_receipt),
            Field("cashier_name", R.string.m_cashier),
            Field("payment_method", R.string.m_method, Kind.CODE),
            Field("profit", R.string.m_profit, Kind.MONEY),
            Field("grand_total", R.string.m_total, Kind.MONEY),
            Field("paid_amount", R.string.m_paid, Kind.MONEY),
            Field("service_charge", R.string.m_service, Kind.MONEY),
            Field("rounding", R.string.m_rounding, Kind.MONEY),
            Field("label", R.string.m_label),
        ),
        details = listOf(
            Field("receipt_number", R.string.m_receipt_number),
            Field("created_at", R.string.m_date, Kind.DATE_TIME),
            Field("cashier_name", R.string.m_cashier),
            Field("payment_method", R.string.m_payment_method, Kind.CODE),
            Field("items", R.string.m_items, Kind.ITEMS, fields = listOf(
                Field("product_name", R.string.m_item),
                Field("variant_name", R.string.m_variant),
                Field("quantity", R.string.m_qty, Kind.NUMBER),
                Field("unit_price", R.string.m_price, Kind.MONEY),
                Field("discount_amount", R.string.m_discount, Kind.MONEY),
                Field("subtotal", R.string.m_subtotal, Kind.MONEY),
            )),
            Field("subtotal", R.string.m_subtotal, Kind.MONEY),
            Field("discount_total", R.string.m_discount, Kind.MONEY),
            Field("tax_total", R.string.m_tax, Kind.MONEY),
            Field("service_charge", R.string.m_service_charge, Kind.MONEY),
            Field("fee_total", R.string.m_fees, Kind.MONEY),
            Field("rounding", R.string.m_rounding, Kind.MONEY),
            Field("grand_total", R.string.m_total, Kind.MONEY),
            Field("paid_amount", R.string.m_paid, Kind.MONEY),
            Field("change_amount", R.string.m_change, Kind.MONEY),
            Field("profit", R.string.m_profit, Kind.MONEY),
            Field("label", R.string.m_label_table),
            Field("note", R.string.m_note),
        ),
        detailPath = "/sales/{id}",
    )

    val REPORT_SALES_BY_PRODUCT = Resource(
        id = "report-sales-by-product", title = R.string.m_sales_by_product, endpoint = "/reports/sales-by-product",
        titleKey = "product_name", amountKey = "net_sales", lineKeys = listOf("quantity_sold", "sku"),
        can = setOf(Can.EXPORT),
        searchHint = R.string.m_search_product,
        period = Period.TODAY,
        filters = listOf(
            Field("category_id", R.string.m_category, Kind.SELECT, lookup = Lookups.categories),
            Field("group_by", R.string.m_variants, Kind.SELECT, choices = listOf(Choice("product", R.string.m_added_up_per_product))),
        ),
        summary = listOf(
            Field("quantity_sold", R.string.m_units_sold, Kind.NUMBER),
            Field("net_sales", R.string.m_net_sales, Kind.MONEY),
            Field("profit", R.string.m_profit, Kind.MONEY),
        ),
        columns = listOf(
            Field("product_name", R.string.m_product),
            Field("sku", R.string.m_sku),
            Field("category_name", R.string.m_category),
            Field("quantity_sold", R.string.m_qty, Kind.NUMBER),
            Field("gross_sales", R.string.m_gross, Kind.MONEY),
            Field("discounts", R.string.m_discounts, Kind.MONEY),
            Field("net_sales", R.string.m_net, Kind.MONEY),
            Field("cost_of_goods_sold", R.string.m_cogs, Kind.MONEY),
            Field("profit", R.string.m_profit, Kind.MONEY),
        ),
        details = listOf(
            Field("product_name", R.string.m_product),
            Field("sales", R.string.m_sales, Kind.ITEMS, fields = listOf(
                Field("created_at", R.string.m_time, Kind.DATE_TIME),
                Field("receipt_number", R.string.m_receipt),
                Field("cashier_name", R.string.m_cashier),
                Field("payment_method", R.string.m_method, Kind.CODE),
                Field("grand_total", R.string.m_total, Kind.MONEY),
            )),
        ),
        detailPath = "/reports/sales-by-product/{product_id}",
    )

    val REPORT_SALES_BY_CATEGORY = Resource(
        id = "report-sales-by-category", title = R.string.m_sales_by_category, endpoint = "/reports/sales-by-category",
        titleKey = "category_name", amountKey = "net_sales", lineKeys = listOf("quantity_sold"),
        can = setOf(Can.EXPORT),
        searchHint = R.string.m_search_category,
        period = Period.TODAY,
        summary = listOf(
            Field("quantity_sold", R.string.m_units_sold, Kind.NUMBER),
            Field("net_sales", R.string.m_net_sales, Kind.MONEY),
            Field("profit", R.string.m_profit, Kind.MONEY),
        ),
        columns = listOf(
            Field("category_name", R.string.m_category),
            Field("product_count", R.string.m_products, Kind.NUMBER),
            Field("quantity_sold", R.string.m_qty, Kind.NUMBER),
            Field("gross_sales", R.string.m_gross, Kind.MONEY),
            Field("net_sales", R.string.m_net, Kind.MONEY),
            Field("profit", R.string.m_profit, Kind.MONEY),
        ),
        chart = "category_name" to "net_sales",
    )

    val REPORT_SHIFTS = Resource(
        id = "report-shifts", title = R.string.m_shifts, endpoint = "/reports/shifts",
        titleKey = "opened_at", amountKey = "difference", lineKeys = listOf("cashier_name", "cash_drawer_name", "closed_at"),
        can = setOf(Can.EXPORT),
        period = Period.TODAY,
        filters = listOf(
            Field("cash_drawer_id", R.string.m_cash_drawer, Kind.SELECT, lookup = Lookups.cashDrawers),
            Field("cashier_id", R.string.m_cashier, Kind.SELECT, lookup = Lookups.staff),
        ),
        columns = listOf(
            Field("opened_at", R.string.m_opened, Kind.DATE_TIME),
            Field("closed_at", R.string.m_closed, Kind.DATE_TIME),
            Field("cash_drawer_name", R.string.m_drawer),
            Field("cashier_name", R.string.m_cashier),
            Field("opening_cash", R.string.m_opening, Kind.MONEY),
            Field("expected_cash", R.string.m_expected, Kind.MONEY),
            Field("actual_cash", R.string.m_counted, Kind.MONEY),
            Field("difference", R.string.m_difference, Kind.MONEY),
            Field("difference_reason", R.string.m_reason),
        ),
        details = listOf(
            Field("cash_drawer_name", R.string.m_cash_drawer),
            Field("cashier_name", R.string.m_cashier),
            Field("opened_at", R.string.m_opened, Kind.DATE_TIME),
            Field("closed_at", R.string.m_closed, Kind.DATE_TIME),
            Field("opening_cash", R.string.m_opening_cash, Kind.MONEY),
            Field("cash_sales", R.string.m_cash_sales, Kind.MONEY),
            Field("cash_refunds", R.string.m_cash_refunds, Kind.MONEY),
            Field("expense_total", R.string.m_expenses, Kind.MONEY),
            Field("expected_cash", R.string.m_expected_cash, Kind.MONEY),
            Field("actual_cash", R.string.m_counted_cash, Kind.MONEY),
            Field("difference", R.string.m_difference, Kind.MONEY),
            Field("difference_reason", R.string.m_reason),
            Field("expenses", R.string.m_expenses, Kind.ITEMS, fields = listOf(
                Field("created_at", R.string.m_time, Kind.DATE_TIME),
                Field("description", R.string.m_description),
                Field("amount", R.string.m_amount, Kind.MONEY),
            )),
            Field("opening_denominations", R.string.m_notes_and_coins_at_opening, Kind.ITEMS, fields = listOf(
                Field("value", R.string.m_note_or_coin, Kind.MONEY),
                Field("quantity", R.string.m_quantity, Kind.NUMBER),
            )),
            Field("closing_denominations", R.string.m_notes_and_coins_at_closing, Kind.ITEMS, fields = listOf(
                Field("value", R.string.m_note_or_coin, Kind.MONEY),
                Field("quantity", R.string.m_quantity, Kind.NUMBER),
            )),
            Field("payments", R.string.m_sales_by_payment_method, Kind.ITEMS, fields = listOf(
                Field("payment_method", R.string.m_method, Kind.CODE),
                Field("transaction_count", R.string.m_transactions, Kind.NUMBER),
                Field("amount", R.string.m_amount, Kind.MONEY),
            )),
        ),
        detailPath = "/reports/shifts/{id}",
        rowActions = listOf(
            Action("shift_pdf", R.string.m_download_shift_report, method = "GET", path = "/reports/shifts/{id}/export", fileName = "shift.pdf"),
        ),
    )

    val REPORT_TAXES = Resource(
        id = "report-taxes", title = R.string.m_taxes, endpoint = "/reports/taxes",
        titleKey = "tax_name", amountKey = "tax_amount", lineKeys = listOf("date", "taxable_amount"),
        can = setOf(Can.EXPORT),
        period = Period.TODAY,
        summary = listOf(
            Field("taxable_amount", R.string.m_taxable_sales, Kind.MONEY),
            Field("tax_amount", R.string.m_tax_collected, Kind.MONEY),
        ),
        columns = listOf(
            Field("date", R.string.m_date, Kind.DATE),
            Field("tax_name", R.string.m_tax),
            Field("rate", R.string.m_rate, Kind.PERCENT),
            Field("transaction_count", R.string.m_transactions, Kind.NUMBER),
            Field("taxable_amount", R.string.m_taxable, Kind.MONEY),
            Field("tax_amount", R.string.m_tax, Kind.MONEY),
        ),
    )

    val REPORT_FEES_SALES = Resource(
        id = "report-fees-sales", title = R.string.m_fees_on_sales, endpoint = "/reports/fees/sales",
        titleKey = "receipt_number", amountKey = "amount", lineKeys = listOf("created_at", "fee_name"),
        can = setOf(Can.EXPORT),
        searchHint = R.string.m_search_receipt,
        period = Period.TODAY,
        filters = listOf(
            Field("cashier_id", R.string.m_cashier, Kind.SELECT, lookup = Lookups.staff),
            Field("payment_method", R.string.m_payment_method, Kind.SELECT, choices = listOf(Choice("cash", R.string.m_cash), Choice("debit", R.string.m_debit_card), Choice("credit_card", R.string.m_credit_card), Choice("qris", text = "QRIS"), Choice("e_wallet", R.string.m_e_wallet), Choice("bank_transfer", R.string.m_bank_transfer), Choice("other", R.string.m_other))),
        ),
        summary = listOf(
            Field("total_amount", R.string.m_total_fees, Kind.MONEY),
            Field("transaction_count", R.string.m_transactions, Kind.NUMBER),
        ),
        columns = listOf(
            Field("created_at", R.string.m_date, Kind.DATE_TIME),
            Field("receipt_number", R.string.m_receipt),
            Field("cashier_name", R.string.m_cashier),
            Field("fee_name", R.string.m_fee),
            Field("amount", R.string.m_amount, Kind.MONEY),
        ),
    )

    val STAFF = Resource(
        id = "staff", title = R.string.m_cashiers, singular = R.string.m_cashier, endpoint = "/staff",
        help = R.string.m_accounts_for_the_people_who_sell_a,
        titleKey = "name", lineKeys = listOf("email", "status"),
        can = setOf(Can.CREATE, Can.READ, Can.UPDATE, Can.DELETE),
        columns = listOf(
            Field("name", R.string.m_name),
            Field("email", R.string.m_email),
            Field("phone", R.string.m_phone),
            Field("status", R.string.m_status, Kind.CODE),
            Field("last_login_at", R.string.m_last_sign_in, Kind.DATE_TIME),
        ),
        fields = listOf(
            Field("name", R.string.m_full_name, isRequired = true),
            Field("email", R.string.m_email, Kind.EMAIL, isRequired = true),
            Field("password", R.string.m_password, Kind.PASSWORD, help = R.string.m_leave_blank_when_editing_to_keep_the),
            Field("phone", R.string.m_phone, Kind.PHONE),
            Field("address", R.string.m_address, Kind.MULTILINE),
        ),
        rowActions = listOf(
            Action("resend", R.string.m_resend_invitation_email, path = "/staff/{id}/resend-invitation", confirm = R.string.m_send_the_confirmation_email_again, success = R.string.m_invitation_sent, onlyIf = "status" to "invited"),
            Action("log", R.string.m_activity_log, path = "{id}", opens = "staff-activity"),
        ),
    )

    val PAYMENT_METHODS = Resource(
        id = "payment-methods", title = R.string.m_payment_methods, singular = R.string.m_payment_method, endpoint = "/payment-methods",
        help = R.string.m_methods_shown_to_the_cashier_with,
        titleKey = "name", lineKeys = listOf("type", "is_active"),
        can = setOf(Can.CREATE, Can.READ, Can.UPDATE, Can.DELETE),
        columns = listOf(
            Field("name", R.string.m_name),
            Field("type", R.string.m_type, Kind.CODE),
            Field("mdr_type", R.string.m_mdr_type, Kind.CODE),
            Field("mdr_value", R.string.m_mdr, Kind.NUMBER),
            Field("is_active", R.string.m_active, Kind.SWITCH),
        ),
        fields = listOf(
            Field("name", R.string.m_name, isRequired = true),
            Field("type", R.string.m_type, Kind.SELECT, choices = listOf(Choice("cash", R.string.m_cash), Choice("debit", R.string.m_debit_card), Choice("credit_card", R.string.m_credit_card), Choice("qris", text = "QRIS"), Choice("e_wallet", R.string.m_e_wallet), Choice("bank_transfer", R.string.m_bank_transfer), Choice("other", R.string.m_other)), isRequired = true),
            Field("code", R.string.m_code, help = R.string.m_optional_short_code_used_in_exports),
            Field("mdr_type", R.string.m_mdr_fee_type, Kind.SELECT, choices = listOf(Choice("percent", R.string.m_percent), Choice("amount", R.string.m_amount_rp))),
            Field("mdr_value", R.string.m_mdr_fee, Kind.NUMBER),
            Field("charge_fee_to_customer", R.string.m_add_the_fee_to_the_customer_s_bill, Kind.SWITCH),
            Field("edc_card_rates", R.string.m_edc_card_rates, Kind.ITEMS, help = R.string.m_different_mdr_per_card_brand_on_the_same, showIf = "type" to setOf("debit", "credit_card"), fields = listOf(
                Field("card_brand", R.string.m_card, Kind.SELECT, choices = listOf(Choice("visa", R.string.m_visa), Choice("mastercard", R.string.m_mastercard), Choice("amex", R.string.m_amex), Choice("jcb", R.string.m_jcb), Choice("unionpay", R.string.m_unionpay), Choice("debit", R.string.m_debit), Choice("flazz", R.string.m_flazz), Choice("other", R.string.m_other))),
                Field("mdr_percent", R.string.m_mdr_2, Kind.PERCENT),
            )),
            Field("is_active", R.string.m_active, Kind.SWITCH, default = true),
        ),
    )

    val CASH_DRAWERS = Resource(
        id = "cash-drawers", title = R.string.m_cash_drawers, singular = R.string.m_cash_drawer, endpoint = "/cash-drawers",
        titleKey = "name", lineKeys = listOf("current_shift_status", "is_active"),
        can = setOf(Can.CREATE, Can.READ, Can.UPDATE, Can.DELETE),
        columns = listOf(
            Field("name", R.string.m_name),
            Field("is_active", R.string.m_active, Kind.SWITCH),
            Field("current_shift_status", R.string.m_shift, Kind.CODE),
        ),
        fields = listOf(
            Field("name", R.string.m_name, isRequired = true),
            Field("is_active", R.string.m_active, Kind.SWITCH, default = true),
            Field("current_shift_status", R.string.m_shift, Kind.CODE, isInForm = false),
        ),
    )

    val DISCOUNTS = Resource(
        id = "discounts", title = R.string.m_discounts, singular = R.string.m_discount, endpoint = "/discounts",
        titleKey = "name", amountKey = "value", lineKeys = listOf("type", "is_active"),
        can = setOf(Can.CREATE, Can.READ, Can.UPDATE, Can.DELETE),
        columns = listOf(
            Field("name", R.string.m_name),
            Field("type", R.string.m_discount_type, Kind.CODE),
            Field("value", R.string.m_value, Kind.NUMBER),
            Field("is_active", R.string.m_active, Kind.SWITCH),
        ),
        fields = listOf(
            Field("name", R.string.m_name, isRequired = true),
            Field("type", R.string.m_discount_type, Kind.CODE, isRequired = true, default = "percent"),
            Field("value", R.string.m_value, Kind.NUMBER, isRequired = true),
            Field("is_active", R.string.m_active, Kind.SWITCH, default = true),
        ),
    )

    val TAXES = Resource(
        id = "taxes", title = R.string.m_taxes, singular = R.string.m_tax, endpoint = "/taxes",
        titleKey = "name", amountKey = "rate", lineKeys = listOf("is_inclusive", "is_active"),
        can = setOf(Can.CREATE, Can.READ, Can.UPDATE, Can.DELETE),
        columns = listOf(
            Field("name", R.string.m_name),
            Field("rate", R.string.m_rate, Kind.PERCENT),
            Field("is_inclusive", R.string.m_price_already_includes_this_tax, Kind.SWITCH),
            Field("is_active", R.string.m_active, Kind.SWITCH),
        ),
        fields = listOf(
            Field("name", R.string.m_name, isRequired = true),
            Field("rate", R.string.m_rate, Kind.PERCENT, isRequired = true, max = 100.0),
            Field("is_inclusive", R.string.m_price_already_includes_this_tax, Kind.SWITCH),
            Field("is_active", R.string.m_active, Kind.SWITCH, default = true),
        ),
    )

    val FEES = Resource(
        id = "fees", title = R.string.m_fee_module, singular = R.string.m_fee, endpoint = "/fees",
        help = R.string.m_extra_charges_the_cashier_can_add_to_a,
        titleKey = "name", amountKey = "amount", lineKeys = listOf("amount_type"),
        can = setOf(Can.CREATE, Can.READ, Can.UPDATE, Can.DELETE),
        columns = listOf(
            Field("name", R.string.m_name),
            Field("amount_type", R.string.m_type, Kind.CODE),
            Field("amount", R.string.m_amount, Kind.NUMBER),
        ),
        fields = listOf(
            Field("name", R.string.m_name, isRequired = true),
            Field("amount_type", R.string.m_type, Kind.CODE, isRequired = true, default = "amount"),
            Field("amount", R.string.m_amount, Kind.NUMBER, isRequired = true),
        ),
    )

    val NOTIFICATIONS = Resource(
        id = "notifications", title = R.string.m_notifications, singular = R.string.m_notification, endpoint = "/notifications",
        titleKey = "title", lineKeys = listOf("message", "created_at"),
        can = setOf(Can.READ),
        sort = "sort=created_at&order=desc",
        period = Period.ALL,
        columns = listOf(
            Field("created_at", R.string.m_time, Kind.DATE_TIME),
            Field("title", R.string.m_title),
            Field("message", R.string.m_message),
            Field("read_at", R.string.m_read),
        ),
        details = listOf(
            Field("title", R.string.m_title),
            Field("message", R.string.m_message),
            Field("created_at", R.string.m_time, Kind.DATE_TIME),
            Field("source", R.string.m_source, Kind.CODE),
            Field("link_route", R.string.m_related_page),
            Field("attachment_url", R.string.m_attachment, Kind.IMAGE),
        ),
        actions = listOf(
            Action("read_all", R.string.m_mark_all_as_read, path = "/notifications/read-all", success = R.string.m_all_marked_as_read),
        ),
        rowActions = listOf(
            Action("read", R.string.m_mark_as_read, path = "/notifications/{id}/read", success = R.string.m_marked_as_read, onlyIf = "read_at" to null),
        ),
    )

    val STOCK_HISTORY = Resource(
        id = "stock-history", title = R.string.m_stock_history, endpoint = "/inventory/stocks/{parent}/movements",
        titleKey = "reference", amountKey = "quantity_change", lineKeys = listOf("created_at", "type", "actor_name", "note"),
        can = setOf(),
        columns = listOf(
            Field("reference", R.string.m_reference),
            Field("quantity_change", R.string.m_qty_change, Kind.NUMBER),
            Field("created_at", R.string.m_date, Kind.DATE_TIME),
            Field("type", R.string.m_type, Kind.CODE),
            Field("stock_after", R.string.m_stock_after, Kind.NUMBER),
            Field("actor_name", R.string.m_by),
            Field("note", R.string.m_note),
        ),
    )

    val OWNER_ACTIVITY = Resource(
        id = "owner-activity", title = R.string.m_owner_activity_log, endpoint = "/account/activity-logs",
        titleKey = "description", lineKeys = listOf("created_at", "ip_address"),
        can = setOf(),
        columns = listOf(
            Field("description", R.string.m_detail),
            Field("created_at", R.string.m_time, Kind.DATE_TIME),
            Field("action", R.string.m_action, Kind.CODE),
            Field("ip_address", R.string.m_ip),
        ),
    )

    val STAFF_ACTIVITY = Resource(
        id = "staff-activity", title = R.string.m_activity_log, endpoint = "/staff/{parent}/activity-logs",
        titleKey = "description", lineKeys = listOf("created_at", "ip_address"),
        can = setOf(),
        columns = listOf(
            Field("description", R.string.m_detail),
            Field("created_at", R.string.m_time, Kind.DATE_TIME),
            Field("action", R.string.m_action, Kind.CODE),
            Field("ip_address", R.string.m_ip),
        ),
    )

    val all: Map<String, Resource> = listOf(
        PRODUCTS,
        STOCK,
        CATEGORIES,
        STOCK_OPNAMES,
        SALES,
        SALES_RETURNS,
        FINANCE,
        REPORT_PROFIT_LOSS,
        REPORT_CASH_FLOW,
        REPORT_CAPITAL,
        REPORT_DAILY_SALES,
        REPORT_SALES_TRANSACTIONS,
        REPORT_SALES_BY_PRODUCT,
        REPORT_SALES_BY_CATEGORY,
        REPORT_SHIFTS,
        REPORT_TAXES,
        REPORT_FEES_SALES,
        STAFF,
        PAYMENT_METHODS,
        CASH_DRAWERS,
        DISCOUNTS,
        TAXES,
        FEES,
        NOTIFICATIONS,
        STOCK_HISTORY,
        OWNER_ACTIVITY,
        STAFF_ACTIVITY,
    ).associateBy(Resource::id)
}
