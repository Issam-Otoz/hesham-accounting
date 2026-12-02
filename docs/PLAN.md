# Hesham — Sales / Inventory / Receipts app (Android tablet)

Source of truth for design: Figma file `gTL00Ru3uqN6LSbt3CVEhs` ("Hesham", Page 1).
Target device: **Samsung Galaxy Tab A11** (Android tablet, landscape-heavy), phones secondary.
Language: **Arabic (default) + English**, switchable in Settings; layout direction follows the language (RTL for Arabic). Market: Syria — dual currency **USD / SYP** with a per-document conversion rate.
Connectivity: **offline-first, fully local**. No server, no cloud. Backup / "sync" = export & import of the local data file.

---

## 1. What the app is (derived from the Figma + designer notes)

A point-of-sale + light accounting app for a parts shop (auto filters etc.).

| Module | Screens in Figma | Key rules from designer notes |
|---|---|---|
| **Home** `الشاشة الرئيسية` | 8 big buttons | Purchases, Inventory, Customers, Reports, Settings are **PIN-protected** (PIN set in Settings). Low-stock notification when an item drops below its `تعقب المخزون` threshold. |
| **Customers** `العملاء` | list (table), customer card, new/edit, customer statement `حركة العميل` | Code auto-sequential `0C0001`. Search by name / code / address. 3 price levels per customer. Statement = invoices + receipts with running balance. |
| **Inventory** `المخزون` | items table, item card, new/edit item, item movement `حركة القطعة`, categories, new category | Code auto `0W0001`. Item has part number, category, avg cost, **3 price levels**, qty, low-stock threshold, opening qty, image. Movement = sales + purchase lines for the item. |
| **Sales invoices** `فواتير المبيعات` | new-invoice flow: pick customer → confirm card → items grid (by category, images) → cart → payment → success; invoices table; invoice detail | Number `INV{YY}-{MM}{NNNN}`. Price auto from customer level, editable by tap. Qty via +/− or tap-to-type. **Payment auto-fill rules**: USD cash / SYP cash / debt; SYP field locked until conversion rate entered; pressing a method fills the full amount into it; manual entry fills remainder into debt. Print as invoice *or* receipt format (per Settings); send always as invoice format via **WhatsApp**. |
| **Receipts** `سندات القبض` | new receipt, receipts table, receipt detail | Number `RI{YY}-{MM}{NNNN}`. Amount in USD + conversion rate → SYP. Balance after receipt. Print / send / edit / delete. |
| **Purchase invoices** `فواتير المشتريات` | table, new purchase | Number `B{YY}-{MM}{NNNN}`. Item code → name auto-filled from inventory (must exist). Search by invoice #, item name, item code. |
| **Reports** `التقارير` | hub, overview (date range, default = all time), sales / profit / inventory / debt — each: table + new report (filters) + detail | Number `RE{YY}-{MM}{NNNN}`. Empty filter = "all" (`غير محدد`). Debt report = all debts as of now. |
| **Settings** `الإعدادات` | single screen | Printer on/off, **wired or Bluetooth**, pick printer, print format invoice/receipt. Admin PIN (old/new). Export backup, import backup (this *is* the "sync"), clear all data (PIN), **language AR/EN**. |

Cross-cutting: dual currency + conversion rate, running customer balances (debt), per-month sequential document numbers, printing, WhatsApp share, PIN gate, low-stock notifications, backup/restore.

---

## 2. Tech stack (decided)

| Concern | Choice | Why |
|---|---|---|
| Language / UI | **Kotlin + Jetpack Compose (Material 3)** | Android-only forever; best tablet + RTL + hardware support. |
| Architecture | **MVVM + unidirectional data flow** (ViewModel → `StateFlow<UiState>` → Composable; events up) | Google's recommended architecture; easy for AI to generate consistently. |
| DI | **Hilt** | Most-documented Android DI. |
| Local DB | **Room** (SQLite) | Offline-first, relational data, migrations, testable. |
| Settings / secrets | **DataStore** (prefs) + **EncryptedSharedPreferences** for PIN hash | Simple, async, secure for the PIN. |
| Localization | `strings.xml` (ar = default) + `values-en/`; in-app switch via `AppCompatDelegate.setApplicationLocales` (per-app language) | Default Arabic regardless of system language; user can switch to English in Settings. |
| Navigation | **Navigation Compose, type-safe routes** (kotlinx.serialization) | Compile-time safe args. |
| Adaptive layout | **Material 3 adaptive** (`WindowSizeClass`, list–detail) | Tablet landscape = table + detail pane; phone = stacked. |
| Design tokens | Extracted from Figma: primary blue buttons (exact hex from the Figma SVGs), white surfaces, 20sp semibold labels; bundled Arabic font (Cairo, OFL) since the Figma's "Inter" has no Arabic glyphs | Pixel fidelity to the design. |
| Money | **`BigDecimal`** in domain, stored as TEXT in Room | Exact; USD needs 3 decimals (design shows `0.000`), SYP is large integers. |
| Dates | `java.time` (LocalDate / Instant), stored as epoch/ISO text | |
| Printing | `ReceiptPrinter` interface → **ESC/POS** driver (Bluetooth + USB, via DantSu ESCPOS-ThermalPrinter) **and** Android **PrintManager** (system dialog, for regular printers) | Design says wired or Bluetooth printer; covers thermal receipt printers and office printers. |
| PDF + share | Android `PdfDocument` → `Intent.ACTION_SEND` to WhatsApp | No API needed. |
| Backup | Export all tables → JSON inside a `.zip`, via Storage Access Framework; import = validate + replace in one transaction | Portable, inspectable. |
| Notifications | Local notification after each sales commit (`NotificationManager`); no background job needed | |
| Images | Coil | Item photos. |
| Build | Gradle Kotlin DSL, version catalog (`libs.versions.toml`), AGP 9.x (built-in Kotlin support), **JDK 17**, minSdk 26, targetSdk 37 | |
| Tests | JUnit + Turbine (domain/ViewModel), Room in-memory tests, Compose UI tests for the sales flow | |

Not using: multi-module Gradle (overkill for a solo dev — feature *packages* instead, can split later), any backend, Flutter/RN.

---

## 3. Project structure

Single Gradle module `:app`, organized **by feature**, with shared `core` packages.

```
app/src/main/java/com/hesham/pos/
├── HeshamApp.kt                      @HiltAndroidApp
├── MainActivity.kt                   AppCompatActivity (per-app locale), hosts AppNavHost
│
├── core/
│   ├── designsystem/
│   │   ├── theme/        Color.kt, Type.kt (Arabic font), Shape.kt, Theme.kt   ← extracted from Figma
│   │   └── components/   AppButton, AppTextField, SearchField, DataTable, Pager("1 - 100"),
│   │                     DatePickerField, CurrencyField, PinDialog, ConfirmDialog, EmptyState, ...
│   ├── ui/               WindowSizeClass helpers, UiState/UiEvent patterns, formatters (money, dates)
│   ├── database/         AppDatabase, entities/, dao/, converters/, migrations/
│   ├── domain/           Money, DocumentNumbering, PaymentSplitter (auto-fill rules), BalanceCalculator
│   ├── printing/         ReceiptPrinter (interface), EscPosPrinter, SystemPrinter, templates/
│   ├── sharing/          PdfRenderer, WhatsAppShare
│   ├── security/         PinManager (hash + verify), PinGate composable
│   ├── backup/           BackupExporter, BackupImporter, BackupSchema (versioned)  ← this is the "sync"
│   ├── locale/           AppLocale (ar default / en), LocaleManager
│   └── notifications/    LowStockNotifier
│
├── feature/
│   ├── home/             HomeScreen, HomeViewModel
│   ├── customers/        CustomersRepository, CustomerListScreen, CustomerCardScreen,
│   │                     CustomerEditScreen, CustomerStatementScreen (+ ViewModels, UiStates)
│   ├── inventory/        InventoryRepository, ItemListScreen, ItemCardScreen, ItemEditScreen,
│   │                     ItemMovementScreen, CategoriesScreen, CategoryEditScreen
│   ├── sales/            SalesRepository, NewInvoice/ (PickCustomer, PickItems, Cart, Payment, Success),
│   │                     InvoiceListScreen, InvoiceDetailScreen
│   ├── receipts/         ReceiptsRepository, NewReceiptScreen, ReceiptListScreen, ReceiptDetailScreen
│   ├── purchases/        PurchasesRepository, PurchaseListScreen, NewPurchaseScreen
│   ├── reports/          ReportsRepository, ReportsHubScreen, OverviewScreen,
│   │                     {Sales,Profit,Inventory,Debt}Report{List,New,Detail}Screen
│   └── settings/         SettingsRepository, SettingsScreen (printer, PIN, backup, sync, wipe)
│
└── navigation/           AppNavHost.kt, Routes.kt (sealed/serializable), PinProtected routes
```

Convention per screen: `XxxScreen.kt` (stateless composable + a `XxxRoute` that wires the ViewModel), `XxxViewModel.kt`, `XxxUiState.kt`. Repositories expose `Flow`s; ViewModels map to `UiState`.

### Data model (Room)

```
Customer        id, code "0C0001", name, phone, address, priceLevel(1|2|3), balance(cached), lastVisit, createdAt
Category        id, name
Item            id, code "0W0001", partNumber, name, categoryId, avgCost, price1, price2, price3,
                qtyOnHand, lowStockThreshold, openingQty, imagePath, lastMovementAt
SalesInvoice    id, number "INV26-110001", customerId, date, conversionRate, totalUsd,
                paidUsdCash, paidSypCash, debtUsd, balanceAfter
SalesInvoiceLine invoiceId, itemId, qty, unitPriceUsd, lineTotalUsd
Receipt         id, number "RI26-110001", customerId, date, amountUsd, conversionRate, amountSyp, balanceAfter
PurchaseInvoice id, number "B26-110001", date, totalCost
PurchaseLine    purchaseId, itemId, qty, unitCost
Report          id, number "RE26-110001", type(SALES|PROFIT|INVENTORY|DEBT), filtersJson, createdAt
DocumentSequence docType, yearMonth, lastSeq         ← drives "{PREFIX}{YY}-{MM}{NNNN}"
```

Rules enforced in one Room transaction per document: assign number → write doc + lines → update item qty / avg cost → update customer balance → emit low-stock events. Balance is derived from documents (source of truth) and cached on `Customer` for fast lists.

---

## 4. Delivery plan (phases)

Each phase ends in a **buildable, runnable app** on the emulator/Tab A11 and a commit.

| # | Phase | Deliverables | Depends on |
|---|---|---|---|
| **0** | **Toolchain + scaffold** — ✅ *done, see §7* | JDK 17, Gradle wrapper, project with Hilt/Nav/DataStore wired, theme + Cairo font + assets from Figma, AR default + EN, tablet AVD, **Home screen** (8 buttons) + placeholder destinations + language switch. Builds & runs on the tablet emulator. | — |
| **1** | **Core domain + DB** — ✅ *done, see §7* | All Room entities/DAOs, `DocumentNumbering`, `Money`, `PaymentSplitter`, `BalanceCalculator`, `PinManager`. Unit tests for numbering + payment rules + balance; instrumented Room/PinManager tests run on the emulator. No migrations yet (nothing to migrate from at schema v1). Settings DataStore deliberately deferred — see §7. | 0 |
| **2** | **Customers + Inventory** — ✅ *done, see §7b* | Customers: table (tablet) / list (phone), search, card, new/edit, delete. Inventory: items table, card, new/edit (with image), delete; category create (inline, from the item form's "+"). Shared `DataTable` + `SearchField` + `Pager` + `LabeledField`/`AppTextField`/`ImagePicker` components. | 1 |
| **3** | **Sales flow** (the core) — ✅ *done, see §7c* | New invoice: pick customer → card confirm → items by category with +/− → cart → payment screen with auto-fill rules → success. Invoices table + detail (delete, with reversal). Customer statement + item movement screens. Low-stock notification. | 2 |
| **4** | **Receipts + Purchases** — ✅ *done, see §7d* | New receipt (USD + rate → SYP), table, detail, edit. New purchase (code → item autofill, qty, cost → updates stock + avg cost), table. | 2 |
| **5** | **Reports** — ✅ *done, see §7e* | Hub, overview (date range), sales / profit / inventory / debt: new (filters), saved list, detail. | 3, 4 |
| **6** | **Printing + sharing** — ✅ *done, see §7f* | Invoice & receipt print templates, ESC/POS (Bluetooth + USB) + system print, PDF render, WhatsApp share. Print/send buttons live on all detail + success screens. | 3, 4 |
| **7** | **Settings + release** — ✅ *done, see §7g* | Printer config UI, PIN change, language switch, backup export/import, clear-all (PIN), app icon, signing config, tablet QA pass on Tab A11, release APK. | 6 |

Suggested order: 0 → 1 → 2 → 3 → 4 → 5 → 6 → 7. Phases 4 and 5 can run while 3 is being polished.

---

## 5. Decisions still needed (don't block Phase 0)

1. **App id / package**: proposal `com.hesham.pos`, app name "Hesham" — confirm or give the real brand.
2. ~~Printer hardware~~ — decided (Phase 7): keep supporting both generically, no specific hardware to target yet. Settings lets the user enable/disable raw printing and pick a paired Bluetooth or attached USB device by name; when disabled (or no printer selected), طباعة falls back to Android's system print dialog (works with either printer kind). The raw ESC/POS path is still only reasoned-through/unit-tested, not hardware-verified — see §7f and §7g.
3. ~~Release signing~~ — decided (Phase 7): debug signing for now, no dedicated release keystore yet. `release` build type has `signingConfig = signingConfigs.getByName("debug")`.
4. ~~Sync~~ — decided: "sync" = export/import of the local data file. No external program.
5. ~~Arabic only~~ — decided: Arabic + English, default Arabic, switchable in Settings.
6. **Single user** (one device, one PIN) — assumed yes.

---

## 6. Environment notes

- Homebrew present. The `temurin@17` cask needs `sudo` (fails non-interactively) → install JDK with the **`openjdk@17` formula** instead (no sudo) and point `JAVA_HOME` / Gradle `org.gradle.java.home` at `/opt/homebrew/opt/openjdk@17`.
- **Full Android SDK lives at `~/.local/android-sdk`** (platforms 31/34/36, build-tools 35/36, emulator 37.x, system images android-36 arm64, cmdline-tools). `~/Library/Android/sdk` only has platform-tools — ignore it. Set `ANDROID_HOME=~/.local/android-sdk` (and `local.properties` → `sdk.dir`).
- No Android Studio installed (optional — Gradle CLI + emulator via adb is enough).
- Existing AVDs are phones (`Pixel_8_*`); Phase 0 adds a tablet AVD (`Tab_A11_API_36`, Pixel Tablet profile, android-36 google_apis arm64) for testing.
- **`adb` device serials (`emulator-5554`/`-5556`) are not stably bound to a given AVD across sessions** — check with `adb -s <serial> emu avd name` before assuming which is the tablet vs. phone. Emulator data also doesn't persist across the conductor workspace's sessions in practice — expect to reseed a test customer/item at the start of on-device verification.
- **If the Figma MCP rate limit is hit mid-phase, ask the user for the file's `.fig` export instead of falling back to pure inference.** It's a zip containing `canvas.fig`: 8-byte magic `"fig-kiwi"` + a 4-byte length-prefixed Kiwi schema blob + a second length-prefixed **zstd**-compressed blob (the `zstd` CLI is already on this machine via Homebrew) holding the real document. Decompressing that and scanning for printable ASCII/UTF-8 (Arabic) runs surfaces every layer's exact text — field labels, button sets, table columns, designer notes — without needing a Kiwi schema parser for node geometry. See §7d for a worked example.


---

## 7. HANDOFF — current state (as of 2026-11-14)

**Phase 0 builds, installs, and has been visually verified on both a phone AVD and the tablet AVD** (Arabic RTL on first launch, language switch to English/LTR, Home screen matches Figma node `1:370` modulo the known tablet-width gap below). Not yet committed — on branch `issamotoz-viwell/general-chat`.

**Toolchain had drifted since this plan was first written** — by the time of the first real build, the AndroidX/Compose ecosystem required AGP 9.1+/compileSdk 37, which cascaded into several version bumps (see "Pinned versions" below). None of this changes Phase 1+ architecture decisions in §2–§3.

- Full Phase 0 scaffold under `app/` + Gradle files (see tree below), now compiling and running cleanly.
- Assets already pulled from Figma: `app/src/main/res/drawable-nodpi/logo.png` (home logo), `drawable/ic_bell_ringing.xml` (bell, converted from the Figma SVG paths), `font/cairo.ttf` (Cairo variable font, OFL — licence in `docs/CAIRO_FONT_LICENSE.txt`). Raw downloads also in `.context/figma-assets/` (gitignored).
- `local.properties` → `sdk.dir=/Users/issamotoz/.local/android-sdk` (gitignored, machine-local).
- `~/.gradle/gradle.properties` has `org.gradle.java.home=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home` (user-level, not in repo).
- Tablet AVD **`Tab_A11_API_36`** created (Pixel Tablet profile patched to 1920×1200 @ 240dpi = 1280×800dp, landscape, API 36 google_apis arm64) and confirmed working; SDK platform 37.2 + build-tools 37.0.0 installed alongside the existing 31/34/36.

**Bugs found and fixed while bringing Phase 0 up:**

- **AppCompatDelegate per-app locale is a no-op from `Application.onCreate()`.** On API 33+, `AppCompatDelegate.setApplicationLocales()`/`getApplicationLocales()` silently do nothing without an attached Activity (confirmed empirically: identical call succeeds immediately when made from `MainActivity.onCreate()`, after `super.onCreate()`, but leaves the platform-level per-app locale unset when made from `HeshamApp.onCreate()`). Fixed by moving the "Arabic by default" call (`LocaleManager.ensureDefault()`) into `MainActivity.onCreate()`, after `super.onCreate()`; `HeshamApp` no longer does anything locale-related. This causes one Activity recreation on first launch only (acceptable — it only fires once, since afterwards the per-app locale is no longer empty).
- **Missing `material-icons-core` dependency** — `androidx.compose.material3` does not transitively pull in `androidx.compose.material:material-icons-core`, so any screen using `Icons.AutoMirrored.Filled.ArrowBack` (or any other icon) failed to compile. Added explicitly in `gradle/libs.versions.toml` + `app/build.gradle.kts`.
- **`PrimaryButton` clipped Arabic text** — fixed `56.dp` height + `maxLines = 1` silently truncated two-word Arabic labels (e.g. "فواتير المبيعات" rendered as just "فواتير") because Arabic/Cairo renders wider than the English labels the Figma widths were sized for. Changed to `heightIn(min = 56.dp)` + `maxLines = 2`, matching how `PrimaryTile` already handles wrapping. Verified this isn't needed on the tablet (wide enough for one line) but matters on phone widths.

```
settings.gradle.kts · build.gradle.kts · gradle.properties · gradle/libs.versions.toml · gradlew + gradle/wrapper/
app/build.gradle.kts · app/proguard-rules.pro
app/src/main/AndroidManifest.xml            (AppCompat locale service, localeConfig, supportsRtl, POST_NOTIFICATIONS)
app/src/main/java/com/hesham/pos/
  HeshamApp.kt                              @HiltAndroidApp; LocaleManager.ensureDefault() -> Arabic on first run
  MainActivity.kt                           AppCompatActivity + enableEdgeToEdge + HeshamTheme { AppNavHost() }
  core/locale/LocaleManager.kt              AppLanguage(ar|en), current()/set()/ensureDefault() via AppCompatDelegate
  core/designsystem/theme/{Color,Type,Shape,Theme}.kt   BrandBlue #243FA2, Cairo typography, r=10/15 shapes, light-only
  core/designsystem/components/Buttons.kt   PrimaryButton (338x56 r10), PrimaryTile (159x111 r15)
  feature/home/HomeScreen.kt                Figma 1:370 — logo, bell, 2 tiles + 6 wide buttons, max width 440dp centered
  feature/placeholder/PlaceholderScreen.kt  "Coming soon" with back arrow
  feature/settings/SettingsScreen.kt        language chips only (Phase 7 adds the rest)
  navigation/{Routes,AppNavHost}.kt         type-safe routes (kotlinx.serialization), Home -> 8 destinations
app/src/main/res/
  values/strings.xml (ARABIC = default) · values-en/strings.xml · values/{colors,themes}.xml
  xml/locales_config.xml · drawable/ic_bell_ringing.xml · drawable/ic_launcher_foreground.xml
  drawable-nodpi/logo.png · font/cairo.ttf · mipmap-anydpi-v26/ic_launcher{,_round}.xml
```

**Pinned versions** (`gradle/libs.versions.toml`), **updated 2026-11-14** off AGP 9/Gradle 9: AGP **9.5.1** · Gradle **9.9.1** · Kotlin 2.3.21 (built-in AGP Kotlin support — no more `kotlin-android` plugin, see note below) · KSP 2.3.14 · Compose BOM 2026.09.00 · Hilt **2.60.1** (needs AGP 9+) · Navigation 2.10.2 · Room 2.8.5 (declared, not yet applied) · DataStore 1.3.0 · AppCompat 1.8.0 · compileSdk/targetSdk **37** · minSdk 26 · JDK 17.

**AGP 9 built-in Kotlin**: the separate `org.jetbrains.kotlin.android` plugin is gone from both `build.gradle.kts` files and from `gradle/libs.versions.toml` — AGP now compiles Kotlin itself. The `kotlin.compose` and `kotlin.serialization` plugins are still required and unchanged. If you ever need to re-pin to an older AGP 8.x (not recommended — current AndroidX/Compose releases require AGP 9.1+/SDK 37 as of this date), you'd need to reverse this and go back to Hilt ≤2.57.2.

**Known gaps in the scaffold** (deliberate, Phase 0 scope): no PIN gate wired into navigation yet (the `PinManager` class itself exists as of Phase 1); `HomeScreen` is phone-proportioned and centered on tablets (consider a 2-column grid for the 6 wide buttons on `Expanded` width — decide with the owner after seeing it on the AVD; on the actual Tab A11 width the current centered column already looks acceptable, so this is a polish item, not a blocker); bell button does nothing; Coil is in the catalog but not yet added to `app/build.gradle.kts` (needed once Inventory item images land in Phase 2).

## 7a. HANDOFF — Phase 1 (core domain + DB), as of 2026-11-14

Delivered: all Room entities/DAOs for the §3 data model (`core/database/entities`, `core/database/dao`), `AppDatabase` + Hilt `DatabaseModule`, `Money` (`core/domain/Money.kt`), `DocumentType`/`DocumentNumberFormatter` (`core/domain/DocumentNumbering.kt`), `PaymentSplitter`, `BalanceCalculator`, `PinManager` (`core/security/PinManager.kt`).

**Payment auto-fill rules were pulled from the actual Figma designer notes**, not re-derived from the §1 summary — read via Figma MCP `get_metadata`/`get_design_context` on nodes `33:1532` (payment), `33:1534`/`33:1355`/`33:1538`/`33:1546` (numbering per doc type), `33:1359` (sales item grid), `33:1544`/`33:1548` (reports), `33:1566`/`11:1230` (settings), `33:1351` (home/PIN), `36:28` (low-stock notification). All of these matched the plan's existing §1/§3/§4 decisions — no re-litigation needed — except `PaymentSplitter`, which the notes pin down exactly: pressing "cash USD" or "debt" fills that field with the full total and zeroes the other two; cash SYP stays locked until a conversion rate is entered; manual entry into cash USD and/or cash SYP always leaves the *remainder* of the total in debt (never negative). See `PaymentSplitter.kt` kdoc and `PaymentSplitterTest.kt`.

**PinManager uses plain `SharedPreferences`, not `EncryptedSharedPreferences`.** `androidx.security.crypto`'s `EncryptedSharedPreferences`/`MasterKey` were deprecated in security-crypto 1.1.0 with no direct replacement (official Android docs literally say "use `SharedPreferences` instead"). Since only a salted SHA-256 hash of the PIN is ever stored — never the PIN itself — plain `SharedPreferences` gives the same real-world protection without pulling in a deprecated API. The `securityCrypto` version/dependency was removed from the catalog entirely.

**No migrations yet** — schema v1, `exportSchema = true`, schema JSON checked in at `app/schemas/`. Don't add a `Migration` until there's an actual v1→v2 to migrate.

**Settings DataStore was explicitly skipped**, despite being named in the original Phase 1 row. Nothing concrete consumes it yet: language is handled by `LocaleManager`/`AppCompatDelegate` (not DataStore), PIN hash by `PinManager`, and printer/export-import settings aren't needed until Phase 6/7. Stand it up then, with real fields, not as an empty shell now.

**Repository-level transaction orchestration is intentionally NOT in Phase 1.** The DAOs expose atomic primitives (`DocumentSequenceDao.nextNumber`, `SalesInvoiceDao.insertWithLines`, `ItemDao.adjustQty`, `CustomerDao.updateBalance`, etc.) but the full "assign number → write doc + lines → update item qty/avg cost → update customer balance → emit low-stock events" composition from §3 belongs to the Phase 3 Sales flow repository, which will wrap multiple DAO calls in one transaction (e.g. `AppDatabase.withTransaction { ... }`).

Tests: 27 JVM unit tests (`Money`, `DocumentNumberFormatter`, `PaymentSplitter`, `BalanceCalculator` — `./gradlew :app:testDebugUnitTest`) + 12 instrumented tests (`DocumentSequenceDao`, `CustomerDao`, `PinManager` — `./gradlew :app:connectedDebugAndroidTest`, needs a running emulator/device). All pass, verified on both `Pixel_8_Play_API_36` and `Tab_A11_API_36`.

## 7b. HANDOFF — Phase 2 (Customers + Inventory), as of 2026-11-14

Delivered: `feature/customers` (`CustomersRepository`, `CustomerListViewModel`/`Screen`, `CustomerCardViewModel`/`Screen`, `CustomerEditViewModel`/`Screen`) and `feature/inventory` (`ItemsRepository`, `CategoriesRepository`, `ItemListViewModel`/`Screen`, `ItemCardViewModel`/`Screen`, `ItemEditViewModel`/`Screen`, `CategoryEditViewModel`/`Screen`). New shared `core/designsystem/components`: `DataTable`/`TableColumn`, `SearchField`, `Pager`, `LabeledField`/`LabelPill`/`AppTextField`/`ReadOnlyValuePill`, `ConfirmDialog`, `ImagePicker`. New `core/ui`: `formatUsd()`/`formatDate()`, `rememberIsExpandedWidth()` (wraps `calculateWindowSizeClass`). Wired into `AppNavHost`/`Routes` with `CustomerCard(id)`, `CustomerEdit(id?)`, `ItemCard(id)`, `ItemEdit(id?)`, `CategoryEdit`.

**Brand color bug found and fixed**: Phase 0 picked `#243FA2` for `BrandBlue`, extracted from the Home screen's baked button graphics. Every other screen fetched this phase (Settings, Customers ×3, Items ×3, Category) consistently uses `#3867ae` instead — so that one-off Home asset was the outlier, not the rest of the file. `BrandBlue` is now `#3867ae`; see `core/designsystem/theme/Color.kt` for the other named colors pulled from these screens (`Danger`, `SaveNavy`, `FieldBorder`, `LabelPillBackground`, `BalanceDebt`/`BalanceCredit`).

**Figma → RTL layout mapping, derived and verified empirically**: within a horizontal `Row`, declaring children in *descending raw-x order* (the rightmost element in Figma's unmirrored canvas declared first) reproduces the correct final RTL layout, because Compose auto-mirrors `Row` placement under `LayoutDirection.Rtl` — first-declared child lands at "start," which is the right edge in RTL. Verified against the already-shipped Home screen (New Invoice/New Receipt tile order) before relying on it for every new/edit form's label-pill/input-box pairing (label at lower x, input at higher x in Figma → input declared first in code). Confirmed correct again visually on-device for all Phase 2 screens.

**Scrollability bug found and fixed, same class as the Phase 0 Home screen bug**: `ItemEditScreen`'s `Column` (12 fields + image picker + save button) had no `verticalScroll`, so the Save button and image picker were unreachable below the fold — only surfaced by actually testing the full create flow on-device, not by reading the code. Added `.verticalScroll(rememberScrollState())` to all five form/detail screens (`CustomerEditScreen`, `CustomerCardScreen`, `ItemEditScreen`, `ItemCardScreen`, `CategoryEditScreen`) defensively, even where current content happens to fit.

**Entity-code generation reuses the Phase 1 sequence pattern but isn't the same table**: customer codes ("0C0001") and item codes ("0W0001") are flat, never-reset counters — unlike `DocumentSequenceDao`, which resets per month. New `EntityCodeSequenceDao`/`EntityCodeSequenceEntity` (schema still v1, no migration needed) handles this; `CustomersRepository.previewNextCode()`/`ItemsRepository.previewNextCode()` peek the next code for the new-entity form without consuming it, matching the Figma preview ("0C0001" shown before save) — the real code is only reserved via `nextCode()` at actual save time.

**`CategoryEntity` gained an `imagePath: String?` column** not in the original §3 data model — the Figma "new category" screen (node `33:1484`) has an image picker, matching how categories will likely show an icon in the Phase 3 sales item grid. Added directly to schema v1 since nothing has shipped yet.

**Scope trims vs. the original Phase 2 row**: no standalone categories list/edit/delete UI — Figma only has a "new category" screen, reachable via the "+" next to the category dropdown on the item form; there's no designed entry point for listing, editing, or deleting existing categories, so none was invented. Customer/Item statement and movement screens ("حركة العميل"/"حركة القطعة" buttons exist on the Card screens but navigate nowhere yet) are Phase 3 per the original plan, not added here.

Visually verified on-device (not just compiled) on both emulators: full create → list → card → edit → delete round-trip for Customers; full create → list → card round-trip for Items, including the inline "add category" shortcut; adaptive table (tablet/Expanded) vs. list (phone/Compact) layout switch for both. All 27 unit + 12 instrumented tests still pass after these changes.

## 7c. HANDOFF — Phase 3 (Sales flow), as of 2026-11-14

Delivered: `feature/sales` — `SalesRepository` (the one-transaction composition Phase 1 deliberately deferred: assign number, write invoice + lines, decrement stock, update customer balance/`lastVisit`, notify low stock; `deleteInvoice` reverses all of that), `CartLine`, `NewInvoiceViewModel` (shared across the wizard via nested-graph `hiltViewModel(parentEntry)`) with screens `PickCustomerScreen` → `ItemsScreen` (+ `CategoryPickerDialog`) → `CartScreen` → `PaymentScreen` → `InvoiceSuccessScreen`, plus `SalesInvoiceListViewModel`/`Screen` and `InvoiceDetailViewModel`/`Screen`. Also: `CustomerStatementViewModel`/`Screen` (merges invoices + receipts via `CustomersRepository.observeStatement()`), `ItemMovementViewModel`/`Screen` (merges sale/purchase lines via `ItemsRepository.observeMovement()`), and `core/notifications/LowStockNotifier` (posts a system notification when a sale drops an item to/below its threshold, designer note 36:28).

**Payment-screen auto-fill rules, implemented exactly per designer note 33:1532**: tapping the cash-USD or debt button fills that field with the full invoice total and zeroes the other two; the cash-SYP field stays disabled until a conversion rate is entered; manual edits to cash-USD and/or cash-SYP always leave the remainder in debt, and debt itself is never directly editable. All four interaction paths (cash-USD button, debt button, conversion-rate unlocking SYP, manual entry recomputing debt) were exercised live on-device, not just unit-tested.

**Bug found and fixed — item `lastMovementAt` never updated.** `ItemDao.adjustQty(id, delta)` only touched `qtyOnHand`; nothing ever wrote `lastMovementAt`, so the inventory table's "تاريخ آخر حركة" column stayed blank forever even after sales. Only surfaced by checking the inventory list after completing a real sale on-device, not by reading the code. Fixed by changing the query to `UPDATE items SET qtyOnHand = qtyOnHand + :delta, lastMovementAt = :movementAt WHERE id = :id` and passing `Instant.now()` from both `SalesRepository.createInvoice` and `.deleteInvoice` (a stock reversal is itself a movement). Verified by re-selling after reinstalling: the column populated correctly and kept updating across a second sale.

**Stale reactive Card screens (`CustomerCardViewModel`/`ItemCardViewModel`) were already fixed earlier in this phase**, before the DB had any sales data to exercise — see the `observeById()`-based `combine(...).stateIn(...)` pattern now used by both, replacing a one-shot `init{}` fetch that went stale after navigating away and back.

**Scope trims**: no Invoice Edit button on the detail screen — reversing and reapplying stock/balance deltas for an edited historical document was judged too complex to invent without a designed flow; delete (with a confirmation dialog) covers the correction path instead. The Item Movement screen's layout (node `1:959`) was inferred from designer note 33:1542 + the analogous Customer Statement screen rather than fetched directly from Figma, because the Starter-plan MCP rate limit was hit mid-phase; it matches on-device but hasn't been cross-checked against the actual Figma frame.

**Known gaps, not blocking**: low-stock notification code path exists and follows the same logic as everything else here, but wasn't exercised on-device — the seeded test item's stock (100, threshold 10) never crossed that line in this session's test invoices. No new automated (unit/instrumented) tests were added for the Phase 3 transaction logic (`SalesRepository`, `NewInvoiceViewModel`) — verification here was entirely on-device, consistent with this project's practice, but means regressions in `createInvoice`/`deleteInvoice` wouldn't be caught by `./gradlew :app:testDebugUnitTest`. Only the tablet (Expanded-width) layout was exercised for the new Phase 3 screens; phone/Compact adaptive rendering wasn't checked for this phase the way it was for Phase 2.

Visually verified on-device, full round-trip: pick customer → add items → cart → payment (cash-USD button, conversion-rate unlocking SYP, manual entry recomputing debt, debt button) → confirm → success screen with correctly-sequenced invoice numbers (`INV26-110001`, `...002`, `...003`) → Sales Invoices list → Invoice Detail → Customer Statement → Item Movement, with stock decrement and customer balance/`lastVisit` all correct at each step; then invoice deletion verified to fully reverse both stock and balance. All 27 unit + 12 instrumented tests still pass after these changes.

## 7d. HANDOFF — Phase 4 (Receipts + Purchases), as of 2026-11-16

**This phase was implemented with the actual Figma source file available locally** (`.fig`, user-attached) rather than through the rate-limited MCP server. The `.fig` container format turned out to be reverse-engineerable without any library: 8-byte magic `"fig-kiwi"`, a 4-byte length + raw Kiwi-encoded schema blob, a second 4-byte length, then a zstd-compressed blob (`zstd` CLI, already on this machine via Homebrew) holding the actual document. Decompressing that and scanning for UTF-8 text runs (ASCII + Arabic multi-byte sequences) surfaced every layer's real text content — exact field labels, button sets, table columns, and designer notes — without needing a full Kiwi schema parser to reconstruct node geometry. This is a far higher-fidelity source than a single `get_design_context` call per node, and is worth repeating next time the MCP rate limit blocks a phase: ask for the `.fig` export and grep it the same way, rather than inferring from node-map descriptions alone.

Delivered: `feature/receipts` — `ReceiptsRepository` (`createReceipt`/`updateReceipt`/`deleteReceipt`, all balance-transactional like Phase 3's sales flow), `NewReceiptViewModel`/`Screen` (customer search → confirm card → نقد دولار / تحويل العملة / نقد سوري, SYP locked until a rate is entered, exactly mirroring the Payment screen's rules per the designer note found in the file), `ReceiptSuccessScreen`, `ReceiptListViewModel`/`Screen` (searchable + paginated, like Customers/Items), `ReceiptDetailViewModel`/`Screen`, and `ReceiptEditViewModel`/`Screen` — **receipts get a real Edit screen, unlike sales invoices**: the `.fig` text dump confirmed a تعديل (edit) button on the receipt detail screen that doesn't exist on the invoice detail screen, and editing a receipt (amount/rate only, no stock/multi-line complexity) is safe to reverse-and-reapply, unlike editing an invoice.

Delivered: `feature/purchases` — `PurchasesRepository` (`createPurchase`: single-line receiving flow, assigns a `B{YY}-{MM}{NNNN}` number, grows `qtyOnHand`, and reweights `avgCost` via `(oldQty*oldAvgCost + newQty*unitCost) / (oldQty+newQty)`), `PurchaseLineRow` (the Purchases table is **per-line, not per-invoice** grain — confirmed by the `.fig` dump showing item/code/qty/price columns directly in the table, and by there being no separate "Purchase Detail" node anywhere in the file; the table itself is the detail view), `PurchaseListViewModel`/`Screen`, `NewPurchaseViewModel`/`Screen` (single item-code field that autofills the item name via an exact-match `ItemDao.getByCode`, then qty/cost/date — no multi-line cart, matching the single designed node).

New shared component: `core/designsystem/components/DatePickerField.kt` (Material3 `DatePickerDialog`), used by the New Purchase date field — the `.fig` note "عند الضغط على زر التاريخ بيطلع كلاندر" ("pressing the date button shows a calendar") confirmed this needed to be a real date picker, not a static now().

**Bug found and fixed — `DatePickerField` selected the wrong day near local midnight.** Compose's `DatePickerState` works in UTC-midnight milliseconds for a calendar date, not an absolute instant; passing `Instant.now().toEpochMilli()` directly is only correct when the local and UTC calendar dates happen to match. Damascus is UTC+3, so anytime between local midnight and ~03:00 the UTC date is still "yesterday" — the picker showed and would have saved the wrong date for roughly 3 hours every night. Caught by chance because this session's on-device testing happened to run just past local midnight. Fixed by converting through `Instant.atZone(ZoneId.systemDefault()).toLocalDate()` before computing the UTC-midnight millis the picker expects, and converting the picker's result back the same way.

**Found but not fixed — `PrimaryButton`'s short confirm-verb labels ("تم", "حفظ") sometimes wrap mid-word on the phone emulator (`Pixel_8_Play_API_36`, 420dpi) only; never reproduces on the tablet (`Tab_A11_API_36`, 240dpi), which is the designer-confirmed primary target ("البرنامج سيعمل على TAB A11" per the `.fig` notes).** Confirmed pre-existing (reproduces on the Phase 2 `ItemEditScreen` save button too, not something Phase 4 introduced) and confirmed NOT a simple available-width issue (the button spans near-full screen width when it happens). Tried setting the shared `Text`'s `maxLines` from 2 to 1: that stopped the wrap but silently *clipped* several Home-screen button labels that legitimately need 2 lines at phone width (e.g. "فواتير المبيعات" → "فواتير"), so it was reverted. Root cause is still unknown (suspect something in how Compose's line-breaker treats a short unbreakable string when `maxLines > 1` is set, specific to this font/density combination) and needs an actual Compose-rendering investigation, not a one-line component tweak. Left as a known, non-blocking, phone-only cosmetic gap.

**Small retrofit found via the `.fig` text dump and fixed in this phase**: the Sales Invoices list (Phase 3) was missing the search field its own designer note calls for ("البحث هون بيكون باسم العميل او رقم الفاتورة"). Added `SalesInvoiceDao.search()` (same customer-name-or-document-number join pattern as the new `ReceiptDao.search()`) and wired a `SearchField` into `SalesInvoiceListScreen`, matching the new Receipts/Purchases lists.

**Navigation decisions made without a direct designer citation**: the Receipts list (`1:588`) has no Home-screen button of its own — confirmed by Home's fixed 8-tile layout (`home_new_receipt` is the only receipt-related tile, matching `home_new_invoice`'s "create directly" pattern, not a "browse list" pattern) — so it's reached via a small list icon in `NewReceiptScreen`'s top bar instead, a judgment call rather than a reproduced design. `CustomerStatementScreen` rows (both invoice and receipt entries) now navigate to their respective detail screens, which they didn't in Phase 3.

Visually verified on-device, full round-trip: New Receipt (search → confirm card → amount/rate, SYP lock→unlock→auto-compute) → success screen (4 buttons: طباعة/حفظ/إرسال/تم, one more than invoices) → Receipts list (search, pagination) → Receipt Detail → Edit (amount change reverses and reapplies the balance correctly) → Delete (balance reversed back to 0); and New Purchase (code → autofill → qty/cost → date-picker, with the UTC-midnight bug fixed and reverified) → Purchases list showing the correct per-line row → Inventory confirming both `qtyOnHand` and the reweighted `avgCost` (100 @ 5.000 + 50 @ 6.000 → 150 @ 5.333) updated correctly. Compact (phone) adaptive layout spot-checked for the Purchases list and New Purchase form (both correct, modulo the known button-wrap gap above). All 27 unit + 12 instrumented tests still pass.

## 7e. HANDOFF — Phase 5 (Reports), as of 2026-11-28

**Same `.fig`-extraction technique as Phase 4** (zstd-decompress the locally-attached `.fig` export, scan the document blob for printable ASCII/Arabic byte runs) was reused to read every Reports node's real text — filter-form labels, table columns, and two designer notes that shaped the implementation: a result-count column with ambiguous sample values ("11"/"12") and nothing else useful on the otherwise-empty Overview screen besides two date fields and a title.

Delivered: `feature/reports` — `ReportsRepository` (`observeSalesLineRows`/`observeInventoryRows`/`observeDebtRows`, `createReport`, `countResults`, all reactive `combine()` joins mirroring Phase 3/4's statement/movement pattern), one shared `ReportType`-parameterized `NewReportScreen`/`ReportListScreen`/`ReportDetailScreen` instead of four near-duplicate feature packages (justified: the `.fig` dump confirmed Sales/Profit/Inventory share an identical filter-form and near-identical table shape, differing only in which columns show; Debt has no filter form and no customer/item/category columns), `ReportsHubScreen` (5 buttons matching the file exactly), `OverviewScreen`/`ViewModel` (a session-scoped `ReportDateRangeDefaults` singleton that pre-fills a subsequently-created report's date fields — the Overview screen's only content besides a title is two date fields with no other purpose stated anywhere in the file, so "this sets the default range for new reports" is this phase's reading of it, not a reproduced design), and `ReportFilterComponents.kt` (`PickerValueField`, `SearchPickerDialog<T>`, `OptionalDatePickerField` — the last one inlines rather than wraps Phase 4's UTC-midnight-safe `DatePickerField`, since that component is non-nullable and already shipped/tested).

**Judgment calls made where the `.fig` extraction was ambiguous, documented in code comments**: the Inventory report's date range filters by `item.lastMovementAt` (items with no movement yet are excluded once a range is set), since items have no inherent date of their own; the reports-list result-count column is a one-shot `countResults()` query labeled generically "عدد النتائج" rather than guessing the sample values' original meaning; the Profit report computes `(unitPriceUsd - item.avgCost_at_view_time) * qty` using the item's *current* `avgCost`, since `SalesInvoiceLineEntity` has no historical cost snapshot — an approximation, not exact historical profit.

**Bug found and fixed — Sales and Inventory report date-range filters silently excluded the entire end date.** `OptionalDatePickerField` stores a selected date as local midnight (same convention as Phase 4's `DatePickerField`), so a report with "today" picked as the end date compared every record's timestamp against *today at 00:00:00* rather than through the end of the day — any invoice or item movement timestamped even a second after midnight on the selected end date was silently dropped. Caught by on-device testing: a freshly-created Inventory report with today as both start and end date showed zero matching rows, even though an item created and sold that same morning should have matched. Fixed in `ReportsRepository` by comparing against the start of the *next* local day (`endDateEpochMilli + MILLIS_PER_DAY`) instead of the exact stored instant, in both `observeSalesLineRows` and `observeInventoryRows`; reverified live (reports recompute from stored filters, not frozen snapshots, so the existing test report corrected itself after the fix without needing to be recreated).

**Bug found and fixed — `Money.of` crashed the whole app on any whitespace in a numeric field.** `ItemEditViewModel.onSave` (and the Items-list inline price editor in `AppNavHost`) both fed raw `TextField` input straight into `Money.of(text)`, which called `BigDecimal(value)` directly with no sanitization. A stray space — the same on-screen-numeric-keypad quirk already documented in Phase 4's handoff (a space key sits on that keypad, and a slider-drag gesture starting on an already-focused numeric field can also append stray digits) — threw `NumberFormatException` and crashed the app with no recovery, discarding whatever form was open. Fixed by trimming and blank-coalescing inside `Money.of` itself (`Money.kt:28`), the single choke point both call sites already route through, rather than patching each call site separately.

**Found, not a Phase 5 regression** — the on-screen numeric keypad used for price/qty fields has a thin horizontal "slider" track that appears under an already-confirmed field; a swipe-to-scroll gesture that starts on top of a still-focused numeric field is interpreted as a drag-adjust rather than a page scroll, silently appending a digit to that field's value. Worked around during testing by always collapsing the keypad (its own chevron, not a scroll) before scrolling the form, and reconfirmed every numeric field's value via screenshot before saving. Not something this phase's code owns (it's the shared numeric-IME behavior used since Phase 2), so left as a known testing-workflow hazard rather than something to fix here.

**Found, not fixed, pre-existing** — `PrimaryButton`'s short labels (`إرسال`, `طباعة`, `حذف`, `المخزون`, `العملاء`) sometimes wrap mid-word on the phone emulator (`Pixel_8_Play_API_36`) only, never on the tablet. This is the exact gap already recorded as known-and-not-fixed in §7d; Phase 5 reproduces it on the Debt Report Detail screen's own action buttons but does not introduce it or make it worse, so it's left as-is per that section's reasoning.

Visually verified on-device, full round-trip on the tablet (`Tab_A11_API_36`, the designer-confirmed primary target): Reports Hub (5 buttons) → New Sales Report (customer picker via `SearchPickerDialog`, confirm with filters left otherwise unset) → Report Detail (correct matching invoice line, report numbered in the same `RE{YY}-{MM}{NNNN}` sequence as Phase 1's `DocumentNumbering`) → Reports list (result-count column, row click → Detail) → delete confirm dialog (cancelled, to keep the report for further testing) → New Profit Report (profit computed correctly as `(15 − 5) × 5 = 50.000`) → Overview (date range set, confirmed it pre-filled a subsequently-created New Inventory Report's date fields) → New Inventory Report (date-range bug above found and fixed here, then reverified) → Debt Report's direct-creation flow (skips the filter form entirely, navigates straight to Detail showing the one customer with balance > 0). Compact (phone) layout spot-checked for the Reports Hub, Debt reports list, and Debt Report Detail (all correct, modulo the known pre-existing button-wrap gap above). All 27 unit + 12 instrumented tests still pass on both devices.

## 7f. HANDOFF — Phase 6 (Printing + sharing), as of 2026-11-28

**Read the actual print layout from the Figma file before writing any renderer code.** Node `8:3` (§9's "Invoice print layout") turned out to be the *only* print-template node anywhere in the file — there is no separate receipt print layout, no reports print layout. Pulled it via `get_design_context` (not the `.fig`-extraction shortcut this time, since it was one targeted node rather than a full-file text dump) and read its absolute positions as a sequential, flowing layout (title → 3 header lines → N item rows, each a 3-line block of "index + name" / "amount" / "unit price × qty" / → a divider → 6 alternating-background footer rows, the last one red) rather than copying literal x/y coordinates, since a real document has an arbitrary number of lines where the mock only showed three.

**One renderer, three consumers.** `core/printing/ReceiptPrintRenderer` renders a `ReceiptPrintDocument` to a plain `android.graphics.Bitmap` at a fixed 576px width (80mm/203dpi, the standard thermal-printer raster width) with the page height computed from content (a single `layout()` function runs twice — once to measure with `canvas = null`, once to actually draw — rather than keeping two copies of the layout math in sync). That one Bitmap is then: (1) wrapped in a single-page `PdfDocument` sized to the bitmap's own dimensions (not A4) for sharing/saving, (2) handed to `android.print.PrintManager` via a custom `PrintDocumentAdapter` for the system Print dialog (with a receipt-shaped `PrintAttributes.MediaSize` as the suggested — not forced — page size), and (3) convertible to raw ESC/POS raster-image bytes (`GS v 0`) for direct thermal-printer output. `core/printing/TablePrintRenderer` is a second, separate renderer for Reports (plain bordered table, no Figma reference exists for this — see judgment call below), feeding the same PDF/print/share plumbing.

**Judgment call — Reports get a generic table, not the receipt-width template.** The deliverable says "print/send buttons live on all detail + success screens," which includes `ReportDetailScreen`, but no report print layout exists in Figma at all. Forcing Sales report rows (7 columns: date/invoice/customer/item/qty/price/total) or Debt rows (3 columns) into the receipt-width "name + amount + price×qty" shape would have been arbitrary, not a reproduced design. Built `TablePrintRenderer` instead: title, the same filter-summary lines already shown on screen, then a plain bordered table mirroring `ReportDetailScreen`'s on-screen columns exactly (one small column-definition duplication between the Composable's `TableColumn<T>` lambdas and `ReportPrinting.kt`'s plain-string mapper — unavoidable since print needs strings, not `@Composable` cell renderers).

**Judgment call — receipts reuse the invoice's receipt-width template.** No dedicated "receipt print layout" node exists either. `ReceiptPrintDocument` already degrades correctly when `items` is empty (skips the item-rows section and the divider before the footer), so `feature/receipts/ReceiptPrinting.kt` just supplies the receipt-detail screen's own labels (رقم السند / العميل / التاريخ header, المبلغ دولار / معامل تحويل العملة / المبلغ سوري / الرصيد بعد السند footer) into the same renderer rather than inventing a second template.

**Bug found and fixed — the "unit price × qty" line rendered in the wrong order (bidi).** `item.priceQty` was built as `"${unitPrice} x ${qty}"` using a literal Latin "x". Inside an RTL `StaticLayout` paragraph with no Arabic anchor on that line, Unicode's bidi algorithm treats a Latin letter as strong-LTR and reorders the whole run around it, so "15.000 x 5" rendered as "x 5 15.000" in the actual system Print preview — caught by generating a real invoice and opening the system print dialog, not by reading the code. Fixed by using the multiplication sign "×" (U+00D7, Bidi class "Other Neutral") instead of the letter "x" — neutral characters take the surrounding paragraph direction instead of forcing an embedded LTR run. Every other field on the page (dates, plain totals) has an Arabic label earlier in the same string, which anchors the paragraph's base direction correctly, so this was the one spot that needed it.

**Success screens needed real data, not just a display string.** `InvoiceSuccessScreen`/`ReceiptSuccessScreen` were built in Phase 3/4 as stateless composables receiving only the formatted invoice/receipt *number* — enough to show "تم بنجاح", not enough to print. Rather than change what `createInvoice`/`createReceipt` return (both already used elsewhere), added `SalesInvoiceDao.getByNumber`/`ReceiptDao.getByNumber` (the document number is already a unique-indexed column) and a small `InvoiceSuccessViewModel`/`ReceiptSuccessViewModel` that look the full entity back up by that number on screen entry; `AppNavHost` now wires `InvoiceSuccessRoute`/`ReceiptSuccessRoute` (new, ViewModel-backed) instead of calling the stateless screens directly, which keep their existing signatures plus `onPrint`/`onSend`/`onSave` callback parameters.

**System Print, PDF export, and Share are all real and were verified end-to-end on-device — not just compiled.** Printing an invoice opens Android's actual system Print dialog; selecting "Save as PDF" produces a real file, which was pulled off the device and visually inspected (matches the Figma layout exactly, including the alternating footer-row backgrounds and the red balance line, Cairo font embedded correctly). Sharing an invoice opens the real Android share sheet with the correct filename (`{number}.pdf`) and a single attached file; WhatsApp isn't installed on this emulator, so `ShareSender`'s `setPackage("com.whatsapp")` attempt correctly falls through to a generic chooser rather than silently failing — confirms the designed fallback path, not just the happy path. The Receipt Success screen's extra "حفظ" (Save, distinct from إرسال/Share) button was also verified: it writes the PDF straight to the public Downloads folder via `MediaStore` (API 29+ path; this device didn't exercise the pre-29 legacy-`File` fallback in `SaveToDownloads`, left as written-but-unverified-by-device like other API-gated branches in this codebase) and the resulting file was pulled and confirmed correct.

**Scope note, stated transparently rather than silently skipped — ESC/POS raw Bluetooth/USB printing is code-complete but not hardware-verified.** `EscPosCommands` (init/feed/cut byte sequences, plus the monochrome-raster conversion of the exact same `ReceiptPrintRenderer` bitmap) is covered by unit tests (pure byte builders) and an instrumented test (raster header/bit-packing correctness against a real `Bitmap`). `EscPosBluetoothPrinter`/`EscPosUsbPrinter` wrap `BluetoothSocket`/`UsbDeviceConnection` writes and compile and are reasoned-through correct, but there is no physical thermal printer available in this environment to pair with and print to, so the actual end-to-end "bytes arrive at a real printer and produce correct output" path has not been exercised. This isn't a gap this phase can close without hardware: the designer note ("اختيار الطابعة سلكي او بلوتوث") describes *choosing* a printer, and that device-pairing/selection UI is explicitly Phase 7's "Printer config UI" — these two classes are what that screen will call once it exists.

New permissions: `BLUETOOTH_CONNECT` (API 31+) and legacy `BLUETOOTH`/`BLUETOOTH_ADMIN` (≤30) for the ESC/POS Bluetooth path (unused until Phase 7 adds pairing UI, but declared now since adding a manifest permission later is a bigger diff than declaring it alongside the code that will use it). New `FileProvider` (authority `com.hesham.pos.fileprovider`) exposing only a `cache/print/` subdirectory, for the generated PDFs handed to the system Print dialog and the Share sheet.

All 30 unit (27 + 3 new `EscPosCommandsTest`) + 16 instrumented (12 + 4 new: `EscPosRasterTest`, `ReceiptPrintRendererTest`) tests pass on both devices.

## 7g. HANDOFF — Phase 7 (Settings + release), as of 2026-11-30

**Figma gave only the default state.** Node `1:1561` (§9's Settings screen) renders one static state; three sibling nodes supply the variants that actually determine behavior: `11:826` (printer-picker dropdown expanded), `11:949` (printer toggle OFF), `11:1230` (format toggle showing "ايصال"/OFF instead of "فاتورة"/ON). All three were pulled via `get_design_context` before writing any Settings code, since the default-state screenshot alone doesn't show what toggling does.

**Judgment call — فاتورة/ايصال is one toggle whose label and icon flip, not two separate toggles.** Figma has a `1:1570`/`11:1319` label node and a `11:1205`/`11:1301` toggle-asset node that could have been read as two independent controls. The `11:1230` screenshot variant settles it: when the toggle is OFF, the *same* label slot shows "ايصال" with a receipt icon instead of "فاتورة" with an invoice icon — one boolean (`printAsInvoiceFormat`) driving both. Read as: ON = full invoice print with item line details, OFF = an abbreviated receipt-style summary. This reuses Phase 6's `ReceiptPrintDocument`/`buildInvoicePrintDocument` unchanged — it already renders correctly with an empty `items` list, so no new print template was needed; `includeItems: Boolean = true` was added to `buildInvoicePrintDocument` and wired to this flag.

**That same toggle does not apply to إرسال (Send).** docs/PLAN.md's own §1 table already says "print as invoice *or* receipt format (per Settings); send always as invoice format via WhatsApp" — طباعة respects `printAsInvoiceFormat`, إرسال always sends the full/invoice format regardless of the Settings toggle. This was briefly implemented wrong (toggle applied to both send and print) and self-corrected before committing; `InvoiceDetailScreen.kt`'s send handler has a comment calling this out since it's the one place the two buttons' behavior deliberately diverges.

**Judgment call — backup is a raw SQLite file copy, not a JSON dump.** The plan's original wording implied serializing every table to JSON. Built `BackupManager` instead: export does `PRAGMA wal_checkpoint(FULL)` then copies `hesham.db` straight to a SAF-picked `Uri`; import closes the live Room connection, overwrites the file, deletes stale `-wal`/`-shm` siblings, then forces a full process restart (relaunch intent + `Runtime.getRuntime().exit(0)`) so a fresh Room connection opens the just-imported file cleanly. This is simpler and fully lossless — Room's `Money`/`Instant`/enum `TypeConverters` are already handled transparently, and there's no parallel DTO layer to keep in sync with future schema changes. "Sync" in the designer notes was already decided (§5) to mean export/import of this one file with no external program, so this backup file *is* that mechanism — no separate "مزامنة" button is shown, since one would have nothing to do.

**Bug found and fixed — the WAL checkpoint silently never ran.** `export()`'s first cut called `database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)", emptyArray()).close()`. Android's `Cursor` is lazily executed — the underlying statement only actually runs once the cursor is read (`moveToFirst()`/iterated), and `.close()` alone never triggers that. Caught on-device, not by reading the code: exported a real backup, pulled it, and `file`/`sqlite3` showed a 4096-byte, zero-table database (`schema 0`) while the live app's `-wal` file held 144 KB of real data untouched. Fixed by changing the call to `.use { it.moveToFirst() }`, forcing the checkpoint to actually execute before the file copy; re-verified by exporting again and confirming the pulled file was 131 KB with all expected tables (`sqlite3`/Python `sqlite_master` listing matched Room's schema) before import/restart was tested.

**PIN gate wired for the first time — `PinManager` existed since Phase 1 but nothing called it until now.** `AppNavHost`'s Home composable's `onNavigate` now shows a `PinGateDialog` before navigating to any of {PurchaseInvoices, Inventory, Customers, Reports, Settings}, but only `if (pinManager.isPinSet())` — this resolves the chicken-and-egg problem where Settings (where the PIN is first created) would otherwise be unreachable before any PIN exists. Verified on-device end-to-end: Settings reachable with no PIN set → set a PIN → Settings and Customers both now show the gate → wrong PIN shows "كلمة المرور غير صحيحة" and stays on the dialog → correct PIN navigates through. The same PIN also correctly re-gates after a full `clearAllTables()` (see below), since `PinManager` stores only a salted SHA-256 hash in a separate `SharedPreferences` file, not a Room table.

**"Clear all data" wipes business tables only, not the PIN or app Settings.** `SettingsViewModel.confirmClearAll()` calls `AppDatabase.clearAllTables()` after a PIN check (same wrong/correct-password UX as the PIN-change form); the PIN hash and DataStore-backed printer/format settings are treated as account-level config, not "data," and are deliberately left untouched — confirmed on-device: after clearing, the Customers table is empty but Settings still requires the same PIN to re-enter.

**Shared print-routing layer, reused by all 5 existing print/send call sites.** `PrintSettingsViewModel` exposes a small `PrintSettingsUiState` (`printerEnabled`, `selectedPrinter`, `printAsInvoiceFormat`, plus a derived `useRawPrinter`); `PrintDispatch.dispatchPrint()` routes to `EscPosPrintDispatcher` (Phase 6's Bluetooth/USB engines) when a printer is enabled and selected, otherwise falls through to Phase 6's unchanged `SystemPrinter.print`. A raw-printer failure (`IOException`) shows a toast (`print_raw_failed`) with **no automatic fallback to system print** — a deliberate choice: the user explicitly picked a specific printer, so a failure should be visible and reported, not silently masked by printing somewhere else. `InvoiceDetailScreen`, `ReceiptDetailScreen`, `ReportDetailScreen`, `InvoiceSuccessScreen`, `ReceiptSuccessScreen` were all updated to go through this one function instead of calling `SystemPrinter` directly.

**Printer picker: permission-gated, verified against the emulator's real empty state, not a mock.** `PrinterDiscovery.listCandidates()` combines bonded Bluetooth devices + attached USB devices (catches `SecurityException` gracefully). On API 31+, opening the picker first requests `BLUETOOTH_CONNECT` via `rememberLauncherForActivityResult` if not already granted — verified on-device: tapping the picker field with the permission ungranted shows the real system "Allow Hesham to find, connect to, and determine the relative position of nearby devices?" dialog; tapping Allow then opens the picker, which correctly shows "لا توجد طابعات متاحة (بلوتوث مقترن أو USB متصل)" since the emulator has no paired/attached devices — the empty state renders without crashing rather than being left as an unverified branch.

**Scope note — ESC/POS raw printing itself is still not hardware-verified, same limitation as §7f.** Phase 7 only added the *selection* UI (`PrinterDiscovery`, the picker dialog, `EscPosPrintDispatcher` wiring Phase 6's existing Bluetooth/USB classes to it); there is still no physical thermal printer in this environment, so the end-to-end "bytes reach a real printer" path remains reasoned-through/unit-tested but unexercised, as explicitly scoped by the user's decision to keep supporting both printer kinds generically without a specific device to target yet.

**Release build: debug signing, per explicit user decision — no new keystore.** `app/build.gradle.kts`'s `release` build type now has `signingConfig = signingConfigs.getByName("debug")`. `./gradlew :app:assembleRelease` succeeds and the resulting APK was installed and launched on the tablet emulator directly (not just built) to confirm a release — not just debug — build actually runs.

**Tablet QA pass:** re-verified on the tablet emulator across this phase's own surface (PIN gate set/wrong/correct on multiple destinations, printer toggle + format toggle persistence across navigation, printer-picker permission + empty state, export with the WAL-checkpoint fix, import + forced restart, clear-all-data wrong/correct password, language switch section unchanged from Phase 0). **Phone spot-check was inconclusive** — the phone emulator (`Pixel_8_*`) hit repeated host-level ANRs (`Process system`, `Digital Wellbeing`) unrelated to `com.hesham.pos` itself, almost certainly from running two emulators simultaneously on this machine; the Home screen was confirmed rendering correctly underneath those dialogs in phone-adaptive layout before the check was abandoned rather than fighting emulator resource contention further.

Language switch section (AR/EN `FilterChip`s via `LocaleManager`) is the exact Phase 0 implementation carried forward verbatim into the new comprehensive Settings screen — docs/PLAN.md's Settings module spec lists it as part of this one screen, and no Figma node pulled this session showed a language section to reconcile against, so the working Phase 0 behavior was preserved as-is rather than redesigned.

`./gradlew :app:compileDebugKotlin` and the full unit test suite (`:app:testDebugUnitTest`) both pass clean.

## 7h. HANDOFF — Client feedback round 1 (post-launch fixes), as of 2026-11-30

A large batch of real-usage feedback from the client, covering nearly every screen, arrived after Phase 7 shipped. Not a numbered plan phase, but big enough to need the same transparent write-up. Explicitly **skipped by the client's own instruction**: automatic background multi-device sync ("maybe later with Firebase") — this reverses §5's "sync = export/import only" decision, but building it needs a real design conversation (topology, conflict resolution) the client deferred, not a Settings toggle. Also held back: Reports Overview (client said they'd send the correct spec separately — nothing to build against yet).

**Investigated first, fixed with evidence — not guessed.** Six parallel research passes read the actual current code before any edit, since several of the client's reports turned out to already work correctly and the real bug was adjacent to what they described:
- **"فاتورة/ايصال toggle doesn't work" — no code bug found.** Traced `SettingsRepository` → `PrintSettingsViewModel` → `buildInvoicePrintDocument(includeItems = ...)` end to end; it's correctly wired for طباعة. By design (per the plan's own text) إرسال always sends the full format regardless of the toggle, and receipts have no format toggle at all — most likely the client tested one of those two by-design exceptions and read it as the toggle itself being broken.
- **Printer Bluetooth picker showing nothing — can't be verified without real hardware.** `PrinterDiscovery`/permission flow were re-read and look correct; this needs confirmation on an actual Tab A11 with a printer already paired in Android's own Bluetooth settings, not something fixable blind on the emulator.
- **Item/Customer "tap row does nothing" — not a missing feature.** `ItemCardScreen`/`CustomerCardScreen` (movement, edit, delete) already existed and were already wired into `AppNavHost`. The actual bug was narrower: the **phone-layout fallback list** (`ItemList`/`CustomerList` in `ItemListScreen.kt`/`CustomerListScreen.kt`) took an `onRowClick` param and never attached it to the `ListItem`'s `Modifier` — tablet's `DataTable` path was fine all along. One-line fix each.

**Bug found and fixed — debt field showed a 6-decimal raw number ("٤.٣٣٣٣٣٣").** `PaymentScreen.kt`'s debt field rendered `debtUsd.amount.toPlainString()` directly. `Money.div`'s `DIVISION_SCALE = 6` is intentional for internal precision (its own doc comment says "callers round further for display") but this one display site never did. Fixed by using the existing `formatUsd()` helper, matching every other money display in the app.

**Judgment call — purchase invoice edit/delete only allowed on the single most-recently-dated purchase per item.** `ItemEntity.avgCost` is overwritten in place by each purchase with no historical snapshot, so exact reversal is only mathematically possible for the last purchase in the chain (`reversedAvgCost()` inverts `createPurchase()`'s own weighted-average formula). Attempting to edit/delete an older purchase is rejected with an on-screen explanation rather than silently producing a wrong average cost. Pinned down with a dedicated instrumented test suite (`PurchasesRepositoryTest`, 5 cases, hand-verified arithmetic) since this is pure money-math with real correctness risk — not covered by UI tapping.

**Schema change — customer phone split into country code + number.** Added `CustomerEntity.phoneCountryCode`, bumped `AppDatabase` to version 2. No hand-written `Migration` — `DatabaseModule` now uses `.fallbackToDestructiveMigration(true)`, matching this project's pre-release stage (no shipped user data to preserve yet, same reasoning Phase 1 used for "no migrations yet"). Verified on-device: installing the new build directly over the old schema-v1 install does not crash, and SharedPreferences-backed state (PIN) correctly survives the wipe since it lives outside Room entirely.

**WhatsApp "send straight to this customer's chat" — implemented as documented best-effort, not a guaranteed fix.** There is no public, officially-supported Android API that both targets a specific WhatsApp contact *and* attaches a file in one intent. `ShareSender.shareToContact()` adds an unofficial `"jid"` extra (`"<number>@s.whatsapp.net"`) to the existing `ACTION_SEND` intent — several WhatsApp versions honor it and pre-select the chat, but it's not documented and could stop working on a WhatsApp update. On versions that ignore it, behavior degrades gracefully to exactly the prior behavior (WhatsApp opens with the file attached, user picks the chat). Scoped only to the two screens the client named (`InvoiceSuccessScreen`/`ReceiptSuccessScreen`'s إرسال) — `InvoiceDetailScreen`'s existing إرسال (for a previously-created invoice, not right after creating one) was left on the generic `share()` path since the client's wording specifically scoped this to the two success screens.

**Judgment call — "clear all data" now also deletes the PIN.** Reverses Phase 7's original design (§7g: "PIN and app Settings are account-level config, left alone"). The client explicitly asked for this override, treating "clear all data" as a full factory-reset rather than a business-data-only wipe.

**New: persistent low-stock notifications + bell badge.** `ItemDao.observeLowStock()` already existed (built in Phase 3, never wired to anything). New `NotificationsScreen` lists live low-stock items via that same query — it's a reactive Room `Flow`, so an alert naturally disappears the moment the item is restocked or its threshold is raised, with no separate "dismiss" state to manage. Home's bell icon now shows a live count badge (`BadgedBox`) fed by the same query.

**New: Inventory category + stock-status filters**, client-side `List.filter` composed with the existing search query (category dropdown; بوحدة/متوفر/نفذ من المخزون/وشيك النفاذ chips) — small enough catalogs that an extra SQL query wasn't needed.

**New: purchase-invoice item-code autocomplete.** `ItemDao.search()` (LIKE-based, already used elsewhere) now backs a live suggestions dropdown under the code field in `NewPurchaseScreen`, replacing the old "type the exact code or nothing happens" behavior; exact-match still auto-fills immediately as before.

**New: receipt نقد سوري field is now genuinely bidirectional**, mirroring the pattern `PaymentScreen`/`PaymentSplitter` already used for the invoice flow's cash-SYP field — type in either USD or SYP and the other recalculates, instead of SYP being permanently derived-and-locked.

**Everything in this round that touched money math or a schema change has either a passing instrumented test or an on-device verification note above — nothing here was "probably fine."** `./gradlew :app:testDebugUnitTest`, `:app:compileDebugKotlin`, and `:app:connectedDebugAndroidTest` (21 instrumented tests across the whole suite, 5 new) all pass clean as of this write-up.

## 7i. HANDOFF — Firebase manual push/pull sync, as of 2026-12-01

After §7h shipped, the client reconsidered §5's "skip auto-sync, maybe Firebase later" — decided to do it now, but explicitly **not** the automatic/real-time design first discussed. Final spec from the client: stays fully offline by default; Settings gets exactly two buttons, "رفع" (push) and "تنزيل" (pull); push is a **hard** overwrite of the server copy with this device's data, pull is a **hard** overwrite of this device's data with whatever was last pushed; no automatic background sync, no conflict detection — "user will be responsible for actions."

**Architecture — reused the existing local-backup mechanism almost entirely, just swapped the destination.** `FirebaseSyncManager` (new, `core/sync/`) does the exact same WAL-checkpoint-then-copy-the-file approach as `BackupManager` (§7g), except it uploads to/downloads from one fixed Realtime Database path (`backups/hesham`) instead of a SAF `Uri`. `pull()` reuses `BackupManager.import()` directly (download, then the same close-Room → overwrite → delete stale `-wal`/`-shm` → caller restarts the app).

**Pivoted from Cloud Storage to Realtime Database mid-implementation — Storage is no longer free.** The original design used Firebase Storage (the natural fit for a whole-file blob). On attempting to enable it, the client hit Google's policy (changed late 2024): provisioning a new Cloud Storage bucket now requires the Blaze (billing-enabled) plan even if actual usage stays within the free quota — there is no way to get a new Storage bucket on the free Spark plan anymore. Client explicitly asked for free-only, so switched to **Realtime Database** instead, which is still available on Spark with no billing account required. The whole-file semantics stay identical — the database file is base64-encoded into one JSON string value at a fixed path instead of a Storage blob — this is **not** Firestore (which is for structured per-document data with a ~1MiB per-document limit that would force chunking a database file); RTDB's single-large-string-value model matches a whole-file push/pull much more directly.

**Auth: anonymous, no login UI.** `FirebaseSyncManager.ensureSignedIn()` calls `FirebaseAuth.signInAnonymously()` once per session before any push/pull, so RTDB rules can require `auth != null` without a real login screen nobody asked for. The client had already enabled Anonymous sign-in and created the RTDB instance before handing off `google-services.json` — confirmed working by the first real on-device push succeeding.

**Verified for real, not just "should work."** With the client's actual `google-services.json` and a live `hesham-pos-default-rtdb.firebaseio.com` instance: pushed from the tablet emulator, confirmed via a direct REST read that the live RTDB node held the real base64-encoded SQLite file (`SQLite format 3...` header visible after decoding); then pulled, which downloaded it back, imported cleanly, and the app auto-restarted to Home with no crash. The **one remaining manual step** is publishing restrictive RTDB rules in the console (the instance currently has default/test-mode rules — confirmed by reading `backups/hesham/data` over plain unauthenticated REST successfully) — this requires Firebase console access this environment doesn't have:
```json
{
  "rules": {
    "backups": { "hesham": { ".read": "auth != null", ".write": "auth != null" } },
    ".read": false,
    ".write": false
  }
}
```

**The database URL is hardcoded, not read from `google-services.json`'s `firebase_url`.** That field is only populated if the RTDB instance already existed *when the file was downloaded from the console* — this project's didn't yet, so it's absent from the file the client provided. Re-requesting a fresh download just for that one field wasn't worth it versus a constant (`FirebaseSyncManager.DATABASE_URL`) — if the project's RTDB instance is ever recreated under a different URL, update that constant.

**Gradle additions**: `com.google.gms.google-services` plugin (reads `google-services.json` at build time), Firebase BoM 35.2.0 + `firebase-database`/`firebase-auth` (no `-ktx` suffix — recent Firebase BOM versions merged the Kotlin extensions into the base artifacts and no longer publish separate `-ktx` modules, worth remembering if adding another Firebase product later), `kotlinx-coroutines-play-services` (for `Task<T>.await()`). New manifest permissions: `INTERNET`, `ACCESS_NETWORK_STATE`. `app/google-services.json` now holds the client's real project (`hesham-pos`), committed as-is — Firebase API keys in this file are not secrets (access is governed by the security rules above, not by hiding the key), so this is safe to commit per Google's own guidance.

## 7j. HANDOFF — Reports Overview rebuilt as a real dashboard, as of 2026-12-01

§7h deferred this screen entirely ("client said they'd send the correct spec separately"). The spec arrived as a screenshot of the actual intended design plus a short clarifying note: four stat cards — total sales (by date range), net profit, total capital, total debts, each with a vs-previous-period change indicator — and a daily trend chart per metric, all driven by one shared date range. What existed before this (`OverviewViewModel`/`OverviewScreen`) wasn't a dashboard at all — Phase 1's reading of an apparently-empty Figma node had repurposed it as a hidden cross-screen "default date range for new reports" setter (`ReportDateRangeDefaults`). That behavior is preserved (the new screen's date pickers still write into the same singleton) so `NewReportViewModel` isn't silently broken, but the screen itself is now a real dashboard built on top.

**New `OverviewRepository`** computes everything in Kotlin from each DAO's existing `observeAll()` flows (one-shot `.first()` reads, same pattern as `ReportsRepository.countResults()`) rather than new SQL aggregation queries — consistent with how every other report in this app already does its filtering/grouping. Sales and profit are genuine date-ranged flows, so both their stat-card totals and per-day series are strictly bound to the selected range, and profit reuses the *exact* simplification the existing Profit Report already uses (current `item.avgCost`, not a historical per-sale cost snapshot — this app's moving-average costing doesn't keep one, so this is consistency with precedent, not a new shortcut).

**Judgment call — capital and debts are point-in-time balances, not flows, so they're treated differently from sales/profit.** The existing Debt Report already establishes the precedent that "total debts" is always the live current value, no date filter ("هذا التقرير يعرض كل الديون حتى تاريخه اليوم" — see `ReportsRepository.observeDebtRows`'s doc comment); Overview's stat-card numbers for capital and debts follow that same precedent and always show the live snapshot regardless of the selected range. The client's "curves for these too, by the same date range" request still needed an actual historical trend, though — met via an **anchored backward reconstruction**: walk backward day-by-day from the live current total, undoing each day's own net change (purchases add to capital/sales remove at current avgCost; invoices add to debts/receipts remove), so the series is only ever an *approximation* for past days but is always exactly correct at the live/current end of the range. Pinned down with a 5-case instrumented test (`OverviewRepositoryTest`) using a hand-verified purchase/sale/receipt timeline, since this reverse-delta math has real correctness risk and "looks right on an empty chart" isn't meaningful verification for it.

**Chart rendering**: no charting library in this project (checked first) — `core/designsystem/components/LineChart.kt` is a small reusable `Canvas`-based line+area chart (zero baseline so a loss day still reads correctly, compact K/M y-axis labels, thinned x-axis date labels). Verified on-device that the dashboard renders correctly end-to-end on an empty database (all-zero stat cards, flat-zero charts, "—" change badges, no crash) — the actual computed values were verified via the instrumented test above rather than by eyeballing a populated chart, since manual multi-day UI data entry proved too fragile/slow a verification method for this kind of money-math feature (same lesson as the Phase 8 purchase-reversal math).

## 7k. HANDOFF — Client feedback round 2: Cash Box, Overview revisions, table/number formatting, as of 2026-12-02

A second feedback batch arrived as Arabic voice-note-style text plus a newly exported `hesham v2.fig` and six WhatsApp screenshots. The live Figma MCP file (key `gTL00Ru3uqN6LSbt3CVEhs`) turned out to be **stale** relative to this export — it doesn't contain any of the new Cash Box nodes at all — so this batch's design intent was read directly from the `.fig` export's compressed text (zstd-decompress, then scan for the designer's own long-text notes, which are far more reliable than inferring from label proximity — text-dump order doesn't track visual/screen order).

**Inventory table header wrapping** (`core/designsystem/components/DataTable.kt`): column headers now wrap to 2 lines (`maxLines = 2`, `labelSmall`) instead of truncating to 1 line, per "يكون في سكرول لليمين واليسار او ينحطو الكلمات تحت بعضهم... والافضل تحت بعض" (prefer stacking words over a horizontal scroll).

**Money formatting** (`core/ui/Formatters.kt`): `Money.formatUsd()` now thousand-groups and drops trailing zero decimals (`"500,000"` not `"500000.000"`, `"5.25"` not `"5.250"`), per "ما بدها صفار وفواصل... الفواصل عند الحاجة وليس مع وجود الاصفار". Builds a new `DecimalFormat` per call since it isn't thread-safe and this is invoked from both the UI thread and background print rendering.

**New Cash Box feature** ("حركة الصندوق") — a brand-new ledger screen, confirmed via the designer's own note in the `.fig` export: *"توجد هون الدفعات المضافة وفواتير المبيعات وبيتنقص وبينزاد من الرصيد تبعا لها"* ("here are the added deposits and the sales invoices; the balance decreases/increases according to them") — i.e. **exactly two document types feed this ledger**: manual deposits and sales invoices (a sale's cash portion only — `paidUsdCash + paidSypCash/conversionRate` — not its debt portion; receipts are deliberately excluded, they're a customer-balance document, not a cash-box one).
- New `DepositEntity`/`DepositDao` (table `deposits`, DB bumped v2→v3 — no migration needed, this app already uses `fallbackToDestructiveMigration` pre-release). New `DocumentType.DEPOSIT` ("DEP") reusing the existing numbering scheme, confirmed by the designer note *"رقم الدفعة مثل العادة بعد الرمز دليل السنة وبعدالشخطة اول رقمين للشهر وبعدها الخانات تسلسلي"*. `referenceNumber` is free-text and optional, confirmed by *"رقم الفاتورة انا بضيفه وممكن اتركه فاضي"* — it's not validated against a real invoice.
- `feature/cashbox/CashBoxRepository` merges deposits + sales invoices, sorts oldest-first (note: unlike every other list DAO in this app, `DepositDao.observeAll()` is deliberately `ORDER BY date ASC` to match the ledger's natural reading order), and computes a running balance. Since this ledger is a real append-only source of truth, `balanceAsOf(date)` is an **exact** reconstruction, not an approximation. Guarded against `paidSypCash / conversionRate` dividing by zero when a sale has no SYP cash component (legitimate — `conversionRate` may be `0` in that case) — this also incidentally protects the existing `OverviewRepositoryTest` fixtures, which use a placeholder `conversionRate = 0` on sales that don't pay in SYP.
- `CashBoxListScreen` (table/list + search-by-document-number + pagination, matching every other list screen's `PAGE_SIZE = 100` convention), `NewDepositScreen` (reference #/date/amount form, mirrors `NewPurchaseScreen`'s shape), `DepositSuccessScreen` (confirmation only — no print/send, unlike the invoice/receipt success screens, per the Figma mock). Print/send on the list screen reuse `TablePrintDocument`/`TablePrintRenderer` (the Reports precedent), exporting the full filtered result, not just the current page.
- New Home button "حركة الصندوق", **PIN-protected** (added to `PIN_PROTECTED_DESTINATIONS` — at least as sensitive as Reports/Settings).

**Overview revisions** (`feature/reports/OverviewRepository.kt`/`OverviewScreen.kt`):
- **Removed the "vs previous period" % comparison entirely** — `OverviewMetric` no longer has `changePercent`, and `ChangeBadge` is gone — per *"بشو عم يقارن؟ بأي فترة سابقة؟... اذا بدك خليها بلا... بلا نقارنة"* (what's it even comparing against? just drop the comparison).
- **The former "total capital" card is now "الصندوق" (cash box)**, per *"بدل عدد العملاء نحط الصندوق"*. Computed from `CashBoxRepository` — the exact-ledger `balanceAsOf(end)` for the stat-card number and an exact day-by-day `balanceAsOf(d)` series for the chart, rather than the approximated backward-reconstruction `capital` used before (that approximation is still used for `debts`, unchanged this round — it has no real ledger backing it the way cash box now does).
- The "curves must follow the selected date range" ask was already satisfied by the §7j rebuild (`reconstructSeries`/`dailySeries` are already bound to `start..end`) — no further change needed there.
- `OverviewRepositoryTest` updated: the capital/percent-change test cases are removed; a new `cashBoxReflectsDepositsAndSalesInvoiceCashButNotReceiptsOrDebt` case extends the existing hand-verified timeline with one deposit and cash-paying sale, asserting the exact (not approximated) reconstructed series.

**Sales Invoice Edit** (*"بفاتورة المبيعات لازم يكون في تعديل"*, deferred from this round) was built in §7l, below.

## 7l. HANDOFF — Client feedback round 2 cont'd: Purchase-edit cleanup, Sales Invoice Edit, three regressions found by on-device testing, as of 2026-12-03

Finished the remaining §7k items plus a few more from the same client-feedback pass. No commits/pushes made — all changes are local, pending approval as usual.

- **Purchase invoice always editable/deletable**: finished removing the last `isLatest` references from `PurchaseEditViewModel`/`PurchaseEditScreen`/strings.xml (the field itself, and the `PurchaseLineDetail.isLatest`-driven "not latest" warning banner, had already been dropped from the DAO/repository layer in an earlier pass — this just caught up the two screens still reading it).
- **Overview trend charts honoring the selected date range**: investigated, already correct from §7j's `reconstructSeries`/`dailySeries` binding — no code change.
- **Sales Invoice Edit**: implemented, same payment-only scope and reversal-then-reapply pattern as Purchase/Receipt edit (`SalesRepository.updateInvoice`, new `InvoiceEditViewModel`/`InvoiceEditScreen`, `SalesInvoiceDao.update`, `InvoiceEdit` route). Verified end-to-end on-device: edited an invoice's cash split twice (full payment → partial payment), confirmed `debtUsd`/`balanceAfter` and the customer's `balance` recomputed correctly in the DB both times.

Three bugs surfaced only through on-device testing (not visible from reading the code), all found and fixed while verifying the above:
1. **App-wide button text sizing regression**, self-inflicted earlier this session (§7k's `TextAutoSize.StepBased()` fix for `PrimaryButton`): its default `maxFontSize` (112sp) let short labels *grow* to fill the button instead of only shrinking long ones, ballooning every button's text app-wide. Fixed by pinning `maxFontSize = 20.sp` (the design's own `labelLarge` size) in `core/designsystem/components/Buttons.kt`.
2. **Reports screen effectively non-functional** ("ما مبين شي، كل التقارير مو شغالة"): `ReportDetailScreen` defined the same send/print/delete buttons both in `Scaffold`'s `bottomBar` *and* again at the end of the scrollable content — the duplicate set crowded the `weight(1f)` `DataTable` down to near-zero height. Pre-existing bug, unrelated to this session's other edits; fixed by deleting the duplicate trailing button block.
3. **`InvoiceDetailScreen` crash** (`IllegalStateException`: "measured with infinity maximum height constraints"): its `Column(Modifier.verticalScroll(...))` directly nested `DataTable`'s internal (unconditional) `LazyColumn`. Fixed generally rather than one-off: `DataTable` gained a `scrollable: Boolean = true` parameter (`false` renders rows in a plain `Column` instead of a `LazyColumn`, for screens already scrolling as a whole); `InvoiceDetailScreen` now passes `scrollable = false`. Same technique is reusable for any future detail screen hitting this.
4. **Invoice Edit saved correctly but the invoice detail screen kept showing stale values after returning from تعديل** — `InvoiceDetailViewModel` loaded the invoice with a one-shot `getById` instead of observing it, so the (correctly-updated) DB row wasn't reflected until the process restarted. `ReceiptDetailViewModel` had already solved this exact problem for receipts (`observeById` + `combine(...).stateIn(...)`, with a comment noting *why*); replicated the same pattern for `InvoiceDetailViewModel` (`SalesInvoiceDao`/`SalesRepository` gained `observeById`). Confirmed fixed by editing the same invoice twice in one session and seeing each save reflected immediately on return.

All four fixes were found via screenshots + `uiautomator dump` + `adb logcat` on a real invoice with line-item data — static reading of the Reports/Overview code looked correct going in.

## 7m. HANDOFF — Cash box client feedback (WhatsApp, 2026-12-03): date-picker bug + receipts in the ledger

Two items from a WhatsApp screenshot + Arabic message, both fixed and verified on-device, no commits/pushes made yet:

- **Reported bug**: "adding a deposit at top-left subtracts from the cash box instead of adding it" (client's words: *"باضافة حركة او دفعة هون بالزاوية اليسار فوق بتطرح المبلغ من الصندوق ما بتزيده"*). Root cause was **not** arithmetic — clean repro attempts with deposits/invoices that didn't touch the date picker all computed correctly. The real cause: `DatePickerField`'s confirm handler always truncated the picked date to local midnight (`pickedDate.atStartOfDay(...).toInstant()`), even when the user picks "today" without changing anything (a very common habit). A deposit/document saved this way got a timestamp *earlier* than other same-day documents recorded via `Instant.now()`, so `CashBoxRepository`'s `sortedBy { it.date }` placed it first — its ledger row's "balance after" then showed only its own amount instead of the cumulative total, which looks exactly like "it subtracted" to someone glancing at the column. Fixed generically in the shared component (`core/designsystem/components/DatePickerField.kt`): when the picked date equals today, keep `Instant.now()` (preserving time-of-day) instead of truncating; only past/future dates still truncate to midnight. This fixes sort-order correctness for every date-picker use in the app, not just cash box.
- **Feature request**: "receipt vouchers (سندات القبض) must also appear in the cash box ledger" (client's words: *"ولازم ينزل بحركة الصندوق سندات القبض كمان"*). Added `CashBoxSource.Receipt` (full `amountUsd`, always counted as cash — receipts have no debt/credit split) alongside the existing `Deposit`/`SalesInvoice` sources: `CashBoxRepository` gained a `ReceiptDao` dependency and merges `receiptDao.observeAll()` into `toRows()`; `CashBoxPrinting` gained a "سند قبض" type label; `CashBoxListScreen`/`CashBoxListRoute` gained an `onReceiptClick` callback wired in `AppNavHost` to navigate to `ReceiptDetail`.
- Verified end-to-end on-device: inserted a credit-only invoice (cash=0) and a 30 USD receipt for the same customer; the cash box ledger correctly showed the invoice row with balance 0 and the receipt row as "سند قبض" with cash amount 30 and running balance 30; tapping the receipt row correctly opened its Receipt Detail screen.
- Side effect of this work: running `connectedDebugAndroidTest` for the cash-box change surfaced a **pre-existing androidTest compile break** in `PurchasesRepositoryTest.kt`, left over from an earlier pass (§7k) that changed `PurchasesRepository`'s constructor and removed the old "only latest purchase editable" restriction in favor of a full-history `recomputeAvgCost` replay, but never updated this test file. `./gradlew :app:testDebugUnitTest` does **not** compile `androidTest/` sources, so this had gone undetected. Rewrote the test file to match current behavior (all purchases editable/deletable, not just the latest; expected `avgCost` values recomputed and hand-verified against the replay algorithm's documented approximation) and updated `OverviewRepositoryTest.kt`'s `CashBoxRepository` constructor call + expected totals/series for the new receipts-in-cash-box behavior. All tests pass on-device.

## 8. How to build & run

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
export ANDROID_HOME=$HOME/.local/android-sdk
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"

cd /Users/issamotoz/conductor/workspaces/hesham/thimphu
./gradlew :app:assembleDebug             # first run downloads Gradle 9.9.1 + deps (several minutes)

emulator -avd Tab_A11_API_36 -no-snapshot-load &     # tablet; or use the running Pixel_8_Play_API_36 (phone)
adb wait-for-device
./gradlew :app:installDebug
adb shell am start -n com.hesham.pos/.MainActivity
adb exec-out screencap -p > .context/home-tablet.png  # compare with the Figma screenshot of node 1:370
```

Unit tests: `./gradlew :app:testDebugUnitTest`. Instrumented/Room tests (need a running emulator or device): `./gradlew :app:connectedDebugAndroidTest`. No `sudo` is needed for anything above. Android Studio is not installed and not required.

## 9. Figma map (file key `gTL00Ru3uqN6LSbt3CVEhs`, page `0:1`)

Pull any screen with the Figma MCP (`get_design_context` — load the `figma-design-to-code` skill first; `get_screenshot` for a visual target; `get_metadata` for the layer tree). Frames are phone-width (402) for forms and wider (534–1069) for tablet tables.

| Node | Screen | Module |
|---|---|---|
| `1:370` | الشاشة الرئيسية — Home | home ✅ implemented |
| `1:11` | سند قبض جديد — New receipt (customer search → card → USD, rate, SYP → تم) | receipts ✅ implemented |
| `10:452` | Receipt success (print / save / send) | receipts ✅ implemented |
| `1:588` | سندات القبض — Receipts table | receipts ✅ implemented |
| `1:636` | سند قبض — Receipt detail | receipts ✅ implemented (+ edit, confirmed designed via the تعديل button) |
| `1:57` | فاتورة جديدة — New invoice: pick customer | sales |
| `10:346` | الأصناف — category picker | sales |
| `1:106` | Items grid with qty +/− and total | sales |
| `1:247` | My Cart | sales |
| `3:64` | الدفع — payment methods (USD cash / SYP cash / debt, rate) | sales |
| `1:372` | تم الدفع بنجاح — invoice success (print / send) | sales |
| `1:429` | فواتير المبيعات — Sales invoices table | sales |
| `1:477` | فاتورة مبيعات — Invoice detail (print/send/edit/delete) | sales |
| `8:3` | Invoice print layout (receipt width) | printing ✅ implemented (reused for receipts too — see §7f; Reports print via a separate generic table, no node exists for that) |
| `1:665` | فواتير المشتريات — Purchases table | purchases ✅ implemented (per-line grain — no separate detail node exists) |
| `1:731` | فاتورة مشتريات جديدة — New purchase | purchases ✅ implemented |
| `1:754` | العملاء — Customers table | customers ✅ implemented |
| `1:808` | بطاقة عميل — Customer card | customers ✅ implemented |
| `1:836`, `11:783` | عميل جديد — New/edit customer | customers ✅ implemented (one shared form; `11:783` assumed to be the same fields pre-filled, not independently fetched) |
| `1:536` | حركة العميل — Customer statement | customers ✅ implemented (Phase 3; Phase 4 added row-tap navigation to invoice/receipt detail) |
| `1:858` | المخزون — Items table | inventory ✅ implemented |
| `1:930` | بطاقة قطعة — Item card | inventory ✅ implemented |
| `1:1015`, `33:1390` | قطعة جديدة — New/edit item | inventory ✅ implemented (one shared form; `33:1390` assumed to be the same fields pre-filled, not independently fetched) |
| `33:1484` | صنف جديد — New category | inventory ✅ implemented (create only — no list/edit/delete UI exists in Figma for categories) |
| `1:959` | حركة القطعة — Item movement | inventory ✅ implemented (Phase 3) |
| `1:1122` | التقارير — Reports hub | reports ✅ implemented |
| `1:1549` | نظرة عامة — Overview (date range) | reports ✅ implemented (reinterpreted as setting the default date range for new reports — see §7e) |
| `1:1071` / `1:1052` / `1:1134` | Sales reports: table / new / detail | reports ✅ implemented |
| `1:1213` / `1:1194` / `1:1264` | Profit reports: table / new / detail | reports ✅ implemented |
| `1:1324` / `1:1375` / `1:1401` | Inventory reports: table / new / detail | reports ✅ implemented |
| `1:1462` / `1:1501` | Debt reports: table / detail | reports ✅ implemented (no new-report filter form — direct creation, per the file) |
| `1:1561`, `11:826`, `11:949`, `11:1230` | الإعدادات — Settings (printer, PIN, backup, wipe; variants) | settings ✅ implemented — see §7g |
| `1:534`, `3:156` | lucide/chevron-left (back icon) | designsystem |
| `1:176`, `1:180`–`1:196` | List / Plus / Minus icons | designsystem |

Designer notes (requirements) live as long text layers inside `11:1230` and `33:1484` — re-read them before implementing sales payment, numbering, reports or settings.

## 10. Conventions for whoever writes the code

- One screen = `XxxScreen.kt` (stateless, takes `UiState` + callbacks) + `XxxViewModel.kt` (`@HiltViewModel`, exposes `StateFlow<XxxUiState>`) + `XxxUiState.kt`. Wire with `hiltViewModel()` in the nav graph.
- Repositories return `Flow`s; all DB writes for a document happen in **one** `@Transaction` DAO method.
- Money = `BigDecimal` (`core/domain/Money.kt`), stored as TEXT; never `Double`.
- Strings: every user-visible string in `values/strings.xml` (Arabic) **and** `values-en/strings.xml`. Never hardcode.
- Layout: no absolute positioning from the Figma export — translate to Column/Row/Lazy* with the design's paddings; use `WindowSizeClass` — `Expanded` = table layouts (the wide Figma frames), otherwise the phone frames.
- Reuse `core/designsystem` components; add new shared ones there (DataTable, SearchField, Pager, CurrencyField, DatePickerField, PinDialog) rather than per-feature copies.
- Commit at the end of each phase with a message `Phase N: <summary>`.
