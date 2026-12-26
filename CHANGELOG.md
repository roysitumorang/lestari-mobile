# Changelog

Notable changes to this project. Versions follow [Semantic Versioning](https://semver.org/).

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
