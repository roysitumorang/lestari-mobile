# Changelog

Notable changes to this project. Versions follow [Semantic Versioning](https://semver.org/).

## Unreleased

A new app, written in Kotlin with Jetpack Compose: a cash register that works offline, and the back office for the owner.

### Added

- **Selling without internet.** Products are kept on the phone; shifts, sales and returns are sent with the **Sync** button
- **Full-text search** in SQLite by name, variant, SKU or barcode
- **Shifts** with counted notes and coins, expenses, expected cash, and a reason when the count differs
- **Variants** with their own price and stock
- **Barcode scanning** with the camera or a keyboard scanner
- **Bluetooth receipt printing** on 58 or 80 mm paper, by hand or after every sale; receipts can also be shared as text
- Returns with a cash refund
- **The owner manages the shop on the phone:** products with photos and variants, stock, stock opname, cash in and out, discounts, taxes, fees, cashiers, all reports and all settings. This needs the internet
- **Deleting asks for a reason**, and the activity log shows it, and the old and new values of every change

### Changed

- A new logo, a cross with a snake around a staff, on the app icon and the sign-in screen, there with the name
- Buttons, menus and charts use the logo's green
- The backend's address is set in `config.properties` when the app is built, no longer typed on the sign-in screen
- **It needs the `lestari-backend` version released with it**, with `/sync` and the activity log. It does not work with 1.0.0
- The release APK is shrunk with R8 and its code is compressed

### Removed

- Reset Data: too dangerous for a shop that is open
- Branch screens: they stay in the web client
- What the backend no longer has, such as customers, suppliers, purchases, promotions, billing and online selling

## 1.0.0 - 2026-12-26

First release of the Lestari back office for Android.

### Highlights

- **The whole back office on a phone:** the same pages as the web client, including products, stock, customers, sales, purchases, reports, branches, staff, online orders and billing
- **Small and self-contained:** plain Java on Android platform APIs, with no third-party libraries
- **Two languages:** English and Bahasa Indonesia, shared with the account's setting on the web
- **Branch switching** for owners and administrators
- **Files:** receipts, invoices, reports and barcode sheets are saved to *Downloads*; images are uploaded through the system photo picker, with no storage permission

### Security

- Password and PIN fields are masked by default, with a show/hide button
- Sign-in supports two-step verification
- Only HTTPS servers are accepted, except `localhost`, `127.0.0.1` and the emulator's `10.0.2.2`

### Requirements

- Android 15 (API 35) or later
- `lestari-backend` v1.0.0
- To build: JDK 21 or later and Android SDK 36

### Getting started

1. Build and install with `./gradlew installDebug`, or open the project in Android Studio.
2. On the sign-in screen set **Server** to your API address, for example `https://backoffice.example.com/api/v1`. The default only works in the Android emulator.

### Known limitations

- No release signing is configured. Add your own signing key before distributing a release APK or publishing to Google Play.
- This is the back office, not a cashier app: sales are viewed here but recorded through the API.
- An internet connection is required; there is no offline mode.

### Works with

`lestari-backend` v1.0.0 (required) and `lestari-client` v1.0.0
