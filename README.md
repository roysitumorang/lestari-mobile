# lestari-mobile

The app of **Lestari** for Android phones and tablets. Cashiers and the owner sell with it, also without an internet
connection; the owner manages the whole shop in it as well. It works with
[lestari-backend](https://github.com/roysitumorang/lestari-backend); [lestari-client](https://github.com/roysitumorang/lestari-client)
is the same back office in a browser.

| | |
|---|---|
| Language | Kotlin 2.4, Jetpack Compose (Material 3) |
| Android | 15 (API 35) or later |
| Data | SQLite on the phone, with full-text search (FTS4) |
| Libraries | Compose, AndroidX Activity and Lifecycle, the barcode scanner of Google Play services. HTTP, JSON and SQLite are Android's own |
| Build | Gradle 9.9.4 wrapper, Android Gradle Plugin 9.5.3, JDK 21 or later, Android SDK 37.2 |

## What it does

- **Shift:** opens with counted notes and coins, records expenses, and closes with a count. A count that isn't the expected
  cash needs a reason. Selling needs an open shift.
- **Sell:** full-text search, categories, variants, wholesale prices, discounts, fees, service charge, tax and rounding.
- **Barcodes:** the camera, or a scanner that works as a keyboard (USB or Bluetooth): it types into the search box.
- **Payment:** cash with change, and the payment methods of the shop. There are no credit sales.
- **Receipt:** print on a Bluetooth receipt printer, by hand or after every sale, or share as text.
- **Transactions:** the sales of this phone per day, and returns of goods with a cash refund.
- **Products:** prices, stock and barcodes to look up.

For the owner, online only:

- **Management:** products with photos and variants, categories, stock, stock opname, sales, returns, cash in and out,
  discounts, taxes and fees. Goods bought are typed over the stock, with their cost and price.
- **Reports:** the day at a glance, profit and loss, cash flow, sales by day, product and category, inventory, shifts, taxes and
  fees; every list can be exported to Excel or PDF in *Downloads*.
- **Settings:** the store, cashiers, payment methods, cash drawers, receipt, two-step verification, and an activity log of every change. Deleting asks for a reason.

What the owner saves is downloaded to that phone at once; other phones get it with their next sync.

Everywhere:

- **English and Bahasa Indonesia**, light and dark.

## Receipt printer

It prints directly on ESC/POS receipt printers with classic Bluetooth, on 58 mm (32 characters) or 80 mm paper (48, with a cut).

1. Switch the printer on and pair it in Android's Bluetooth settings. The PIN is often `0000` or `1234`.
2. In the app: **Settings**, **Receipt printer**, allow nearby devices, choose the printer, then **Test print**. If the row of digits
   breaks into two lines, choose 58 mm.

Printers with only Bluetooth Low Energy, Wi-Fi or USB don't work. Letters with accents are printed without them, because
printers disagree on every character outside ASCII.

## Build and run

```bash
cp config.properties.sample config.properties   # set API_BASE_URL to your backend
./gradlew installDebug        # on a connected device or running emulator
./gradlew assembleRelease     # app/build/outputs/apk/release/
```

`config.properties` (git-ignored) holds the address of the backend, which is built into the app:

```properties
API_BASE_URL=https://lestari.example.com/api/v1
```

People only type their email and password; **Settings** shows the address. After a change, build and install again. Send all records
with **Sync** before installing an app with another server.

- A release build stops without an `https://` address.
- A debug build without the file uses `http://10.0.2.2:8080/api/v1`: the computer that runs the emulator. Plain HTTP only works for
  `10.0.2.2`, `localhost` and `127.0.0.1` (`res/xml/network_security_config.xml`).

For a signed release APK, create `key.properties` (git-ignored) with `storeFile`, `storePassword`, `keyAlias` and
`keyPassword`.

Demo accounts after `lestari seed`: `kasir@lestari.id` / `kasir12345` and `demo@lestari.id` / `demo12345` (owner).

## Offline

Everything is stored on the phone first, with ids made there (UUID v7). **Sync** sends shifts, sales and returns to
`POST /sync`, then downloads what changed with `GET /sync?since=…`.

- Sending twice is safe: the server stores a record once.
- A record the server refuses stays on the phone, is shown in the side menu with the reason, and is sent again next time.
- Receipt numbers contain a code of the phone, `S/20261226/K7QX-0001`, so two phones never make the same one.
- Stock on the phone is that of the last sync minus what this phone sold since. Whether a sale may exceed it follows the
  store setting `allow_negative_stock`.
- Signing out keeps unsent records. Until they are sent, only the same account can sign in on that phone.
- Sent sales are removed from the phone after 90 days.

## How it is organised

```
app/src/main/java/id/lestari/mobile/
  data/local/        Database (schema, full-text index and its triggers) and the stores that read and write it
  data/printer/      EscPos (the printer language) and ReceiptPrinter (Bluetooth)
  data/remote/       Api: requests, token renewal
  data/repository/   signing in, syncing
  domain/            sale amounts, worked out like the server does; numbers and ids
  di/                AppContainer: the app's singletons
  ui/manage/         the owner's pages: Resources and SettingsPages describe them, a few screens draw them all
  ui/                a folder per feature: XxxRoute reads data and wires actions, XxxScreen draws
```

Screens read with `query { … }`, which reads again after every write to the database.

**Search:** each word of the search must start a word of a product's name, variant, SKU or barcode, in any order and without
accents: `kaos l` finds *Kaos polos / L*. Triggers keep the index `products_fts` in step with `products`.

**APK size:** R8 removes unused code and resources, only two languages are kept, dex files are compressed, and the camera
scanner stays outside the APK in Google Play services.

## Tests

```bash
./gradlew testDebugUnitTest
LESTARI_SERVER=http://127.0.0.1:8080/api/v1 ./gradlew testDebugUnitTest      # also syncs with a running demo server
LESTARI_SCREENSHOTS=/tmp/shots ./gradlew testDebugUnitTest --tests '*ScreensTest'   # saves every screen
```

`ManageLiveTest` opens every page of the owner against that server and restocks a product. `ScreensTest` goes through a cashier's day on the JVM (Robolectric), without an emulator.
