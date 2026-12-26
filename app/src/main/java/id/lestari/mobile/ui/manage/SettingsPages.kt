package id.lestari.mobile.ui.manage

import id.lestari.mobile.R

/** The settings pages: one record each, read and saved as a whole. */
object SettingsPages {
    val STORE = SettingsPage(
        id = "store", title = R.string.m_physical_store, endpoint = "/settings/store",
        fields = listOf(
            Field("logo_url", R.string.m_store_logo, Kind.IMAGE),
            Field("cover_url", R.string.m_cover_photo, Kind.IMAGE),
            Field("name", R.string.m_store_name, isRequired = true),
            Field("owner_name", R.string.m_owner_name),
            Field("phone", R.string.m_store_phone, Kind.PHONE),
            Field("motto", R.string.m_tagline),
            Field("business_type", R.string.m_business_type, Kind.SELECT, choices = listOf(Choice("Pharmacy & beauty", R.string.m_pharmacy_beauty), Choice("Workshop & car wash", R.string.m_workshop_car_wash), Choice("Phone & credit counter", R.string.m_phone_credit_counter), Choice("Laundry", R.string.m_laundry), Choice("Food & beverage", R.string.m_food_beverage), Choice("Grocery / minimarket", R.string.m_grocery_minimarket), Choice("Fashion", R.string.m_fashion), Choice("Building materials", R.string.m_building_materials), Choice("Services", R.string.m_services), Choice("Other", R.string.m_other))),
            Field("business_type_other", R.string.m_describe_your_business, showIf = "business_type" to setOf("Other")),
            Field("address", R.string.m_address, Kind.MULTILINE),
            Field("country_code", R.string.m_country, Kind.SELECT, choices = listOf(Choice("ID", R.string.m_indonesia), Choice("MY", R.string.m_malaysia), Choice("SG", R.string.m_singapore), Choice("TL", R.string.m_timor_leste)), default = "ID"),
            Field("province_id", R.string.m_province, Kind.SELECT, lookup = Lookup("/regions/provinces")),
            Field("city_id", R.string.m_city_regency, Kind.SELECT, lookup = Lookup("/regions/cities")),
            Field("postal_code", R.string.m_postal_code),
            Field("latitude", R.string.m_latitude, Kind.PLAIN_NUMBER),
            Field("longitude", R.string.m_longitude, Kind.PLAIN_NUMBER),
            heading(R.string.m_accounting),
            Field("currency", R.string.m_currency, Kind.SELECT, choices = listOf(Choice("IDR", text = "IDR"), Choice("MYR", text = "MYR"), Choice("SGD", text = "SGD"), Choice("USD", text = "USD"), Choice("AUD", text = "AUD"), Choice("EUR", text = "EUR")), default = "IDR"),
            Field("timezone", R.string.m_time_zone, Kind.SELECT, choices = listOf(Choice("Asia/Jakarta", text = "Asia/Jakarta"), Choice("Asia/Makassar", text = "Asia/Makassar"), Choice("Asia/Jayapura", text = "Asia/Jayapura")), default = "Asia/Jakarta"),
        ),
    )

    val RECEIPT = SettingsPage(
        id = "receipt", title = R.string.m_receipt, endpoint = "/settings/receipt",
        fields = listOf(
            Field("logo_url", R.string.m_receipt_logo, Kind.IMAGE),
            Field("header_note", R.string.m_header_text, Kind.MULTILINE),
            Field("footer_note", R.string.m_footer_text, Kind.MULTILINE),
            heading(R.string.m_show_on_receipt),
            Field("show_logo", R.string.m_store_logo, Kind.SWITCH),
            Field("auto_print", R.string.m_print_automatically_after_payment, Kind.SWITCH),
            Field("show_receipt_number", R.string.m_receipt_number, Kind.SWITCH),
            Field("show_receipt_code", R.string.m_receipt_barcode, Kind.SWITCH),
            Field("show_sequence_number", R.string.m_daily_sequence_number, Kind.SWITCH),
            Field("show_unit", R.string.m_unit_next_to_quantity, Kind.SWITCH),
            Field("show_total_quantity", R.string.m_total_quantity, Kind.SWITCH),
            Field("show_signature", R.string.m_signature_column, Kind.SWITCH),
            Field("show_price_type", R.string.m_price_type, Kind.SWITCH),
            Field("separate_admin_fee", R.string.m_show_admin_fee_separately, Kind.SWITCH),
            Field("hide_tax_percentage", R.string.m_hide_tax_percentage, Kind.SWITCH),
            Field("show_qr_code", R.string.m_store_qr_code, Kind.SWITCH),
        ),
    )

    val DEFAULT_TAX = SettingsPage(
        id = "default-tax", title = R.string.m_default_tax, endpoint = "/settings/default-tax",
        fields = listOf(
            Field("is_enabled", R.string.m_apply_a_default_tax_to_every_sale, Kind.SWITCH),
            Field("rate", R.string.m_default_tax_rate, Kind.PERCENT, max = 100.0),
            Field("is_inclusive", R.string.m_prices_already_include_tax, Kind.SWITCH),
        ),
    )

    val SERVICE_CHARGE = SettingsPage(
        id = "service-charge", title = R.string.m_service_charge_2, endpoint = "/settings/service-charge",
        fields = listOf(
            Field("is_enabled", R.string.m_add_a_service_charge, Kind.SWITCH),
            Field("name", R.string.m_label_on_receipt, default = "Service charge"),
            Field("rate", R.string.m_rate, Kind.PERCENT, max = 100.0),
            Field("apply_before_tax", R.string.m_calculate_before_tax, Kind.SWITCH),
        ),
    )

    val ROUNDING = SettingsPage(
        id = "rounding", title = R.string.m_rounding, endpoint = "/settings/rounding",
        fields = listOf(
            Field("is_enabled", R.string.m_round_the_total, Kind.SWITCH),
            Field("mode", R.string.m_direction, Kind.SELECT, choices = listOf(Choice("nearest", R.string.m_nearest), Choice("up", R.string.m_up), Choice("down", R.string.m_down)), default = "nearest"),
            Field("multiple", R.string.m_round_to_multiples_of, Kind.SELECT, choices = listOf(Choice(50, text = "Rp 50"), Choice(100, text = "Rp 100"), Choice(500, text = "Rp 500"), Choice(1000, text = "Rp 1000")), default = 100),
        ),
    )

    val PROFILE = SettingsPage(
        id = "profile", title = R.string.m_profile, endpoint = "/account/profile",
        fields = listOf(
            Field("avatar_url", R.string.m_photo, Kind.IMAGE),
            Field("name", R.string.m_full_name, isRequired = true),
            Field("username", R.string.m_username),
            Field("email", R.string.m_email, Kind.EMAIL, help = R.string.m_contact_support_to_change_the_login_email, isReadOnly = true),
            Field("phone", R.string.m_phone_e_g_628, Kind.PHONE),
            Field("birth_year", R.string.m_birth_year, Kind.PLAIN_NUMBER, min = 1900.0, max = 2100.0),
            Field("gender", R.string.m_gender, Kind.SELECT, choices = listOf(Choice("male", R.string.m_male), Choice("female", R.string.m_female))),
            Field("address", R.string.m_address, Kind.MULTILINE),
        ),
        actions = listOf(
            Action("password", R.string.m_change_password, method = "PUT", path = "/auth/password", success = R.string.m_password_changed, form = listOf(
                Field("current_password", R.string.m_current_password, Kind.PASSWORD, isRequired = true),
                Field("new_password", R.string.m_new_password, Kind.PASSWORD, isRequired = true),
                Field("new_password_confirmation", R.string.m_repeat_new_password, Kind.PASSWORD, isRequired = true),
            )),
            Action("two_factor", R.string.m_two_step_verification, opens = "two-factor"),
            Action("activity", R.string.m_owner_activity_log, opens = "owner-activity"),
            Action("deactivate", R.string.m_deactivate_account, path = "/account/deactivation-requests", confirm = R.string.m_request_deactivation_of_this_account_your, typeToConfirm = "DEACTIVATE", success = R.string.m_deactivation_requested, isDangerous = true),
        ),
    )

    val DISPLAY = SettingsPage(
        id = "display", title = R.string.m_back_office_on_the_web_appearance, endpoint = "/settings/display",
        fields = listOf(
            Field("color_theme", R.string.m_color_theme, Kind.SELECT, choices = listOf(Choice("emerald", R.string.m_emerald), Choice("ivory", R.string.m_white_ivory), Choice("charcoal", R.string.m_black_charcoal)), default = "emerald"),
            Field("show_breadcrumbs", R.string.m_show_breadcrumbs, Kind.SWITCH, default = true),
            Field("language", R.string.m_language, Kind.SELECT, choices = listOf(Choice("en", R.string.m_english), Choice("id", R.string.m_bahasa_indonesia)), default = "en"),
        ),
    )

    val RESET_DATA = SettingsPage(
        id = "reset-data", title = R.string.m_reset_data, endpoint = "/settings/reset-data",
        fields = listOf(
            Field("data_types", R.string.m_what_to_delete, Kind.MULTI_SELECT, choices = listOf(Choice("products", R.string.m_products), Choice("images", R.string.m_product_images), Choice("sales", R.string.m_sales_reports), Choice("shifts", R.string.m_cashier_shifts), Choice("staff", R.string.m_cashier_accounts), Choice("categories", R.string.m_categories), Choice("discounts", R.string.m_discounts), Choice("taxes", R.string.m_taxes), Choice("fees", R.string.m_fee_module_2)), isRequired = true),
            Field("scope", R.string.m_period, Kind.SELECT, choices = listOf(Choice("all", R.string.m_all_time), Choice("year", R.string.m_one_year), Choice("month", R.string.m_one_month)), isRequired = true, default = "all"),
            Field("year", R.string.m_year, Kind.PLAIN_NUMBER, showIf = "scope" to setOf("year", "month")),
            Field("month", R.string.m_month, Kind.SELECT, choices = listOf(Choice(1, R.string.m_january), Choice(2, R.string.m_february), Choice(3, R.string.m_march), Choice(4, R.string.m_april), Choice(5, R.string.m_may), Choice(6, R.string.m_june), Choice(7, R.string.m_july), Choice(8, R.string.m_august), Choice(9, R.string.m_september), Choice(10, R.string.m_october), Choice(11, R.string.m_november), Choice(12, R.string.m_december)), showIf = "scope" to setOf("month")),
            Field("otp", R.string.m_verification_code, isRequired = true, help = R.string.m_press_send_code_to_receive_it),
        ),
        actions = listOf(
            Action("send_code", R.string.m_send_code, path = "/settings/reset-data/otp", success = R.string.m_code_sent_to_your_email),
        ),
    )

    val all: Map<String, SettingsPage> = listOf(STORE, RECEIPT, DEFAULT_TAX, SERVICE_CHARGE, ROUNDING, PROFILE, DISPLAY, RESET_DATA).associateBy(SettingsPage::id)
}
