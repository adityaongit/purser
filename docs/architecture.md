# Design: multi-project expense tracker for Android

Native Android successor to the renovation web app in `../expense-tracker`. Kotlin, Jetpack Compose and Material 3. One user keeps several projects (renovation, wedding, construction...), each with its own settings. Data lives on the phone. Each project can also be mirrored to a Google Sheet in the user's own Drive.

Each book is called a **project**. "Account" is avoided because the ledger already has vendor accounts and the user has a Google account. Projects belong to one person: sharing a project with another Google account is out of scope for now.

## 1. What generalizes from the renovation app

The renovation app has two features, both hard-coded:

| Renovation app | General form |
|---|---|
| Mistri and majdoor counts at a per-day rate | **Rate items**: a per-project list of things counted per day (name and default rate, counted in half days). Wedding has none. A shop could have "Helper". |
| Misc rows (rassi, tea...) | **Expenses** with a per-project list of categories or quick reasons. |
| Vendor ledgers with credit and debit | **Parties**: same thing, any project. Wedding: caterer, decorator, tent house. |
| Daily total counted in the thekedar's ledger | `dailyPartyId` setting, unchanged. |
| Settings: two rates and the linked vendor | One `ProjectSettings` object per project (section 3). |

So the scalable part is not new features. It is making the existing two features configurable per project, and turning the renovation setup into one template among several.

## 2. Data model

Three tables in Room. Every row has a UUID and `updatedAt`, so sync can later merge rows from two phones (section 5). Deletes are plain deletes until sync needs tombstones.

```mermaid
erDiagram
  PROJECT ||--o{ PARTY : has
  PROJECT ||--o{ ENTRY : has
  PARTY ||--o{ ENTRY : "credit / debit"
  PROJECT {
    string id
    string name
    string settingsJson "ProjectSettings"
    long createdAt
  }
  PARTY {
    string id
    string projectId
    string name
  }
  ENTRY {
    string id
    string projectId
    date date
    enum kind "WORK, EXPENSE, CREDIT, DEBIT"
    string partyId "CREDIT and DEBIT only"
    string item "rate item, category or reason"
    double qty "WORK only, 0.5 steps"
    long rate "WORK only, snapshot of the day's rate"
    long amount "paise"
    string note
  }
```

Everything that costs money is one `ENTRY` row:

- `WORK`: 2 mistri on 5 Dec at ₹1,000 is one row (`item=Mistri, qty=2, rate=1000, amount=2000`). The rate is copied onto the row, so changing the rate in Settings never rewrites past days. The old app did the same with `mistriRate` per day.
- `EXPENSE`: a misc row or a wedding expense (`item=Catering`).
- `CREDIT` / `DEBIT`: ledger entries for a party.

A "day" is not a table. The Daily screen groups `WORK` and `EXPENSE` rows by date. This removes the old "one day per date, merge on save" logic, because two adds on the same date are just more rows.

Amounts are stored as `Long` paise. No floating point money.

### Credit and debit

The words follow your own books, where each party has an account:

| Entry | Means | Effect on what you owe them |
|---|---|---|
| **Credit · taken** | Material or work taken from them without paying yet | Increases |
| **Debit · paid** | Money paid to them | Reduces |

- **You owe** = total credit − total debit. When it is negative you paid in advance, and the app says "Advance ₹X" instead of showing a minus amount. Zero is "Settled".
- A party's ledger lists entries oldest to newest and shows what you owe after each one. On the same date, credits come before debits, so a payment never looks like an advance just because it was entered first.
- The ledger tab totals what you owe and the advances separately. An advance to the caterer never cancels what you owe the decorator.
- Daily spending and ledger dues are never added together, because a thekedar's credit can be the same money as the days.
- The entry form shows "Before" and "After saving" totals, so the direction can be checked before saving. The party page has two separate buttons, Credit · taken and Debit · paid, instead of one toggle.

All of this is pure Kotlin in `data/Ledger.kt` and covered by `LedgerTest`.

One flat entries table is also what makes CSV export and the Google Sheet simple: one table becomes one CSV file or one sheet tab, with no joins.

## 3. Per-project settings and templates

Settings are one Kotlin data class, stored as JSON in `project.settingsJson`:

```kotlin
@Serializable
data class ProjectSettings(
    val screens: List<Screen> = listOf(Screen.Daily, Screen.Ledger), // tabs shown, in order
    val rateItems: List<RateItem> = emptyList(),   // Mistri ₹1000, Majdoor ₹600 (paise)
    val categories: List<String> = emptyList(),    // expense chips: Tea, Rassi / Venue, Catering
    val dailyPartyId: String? = null,              // day totals count as credit in this party's ledger
    val partyLabel: String = "Vendor",             // "Vendor", "Thekedar", "Supplier"
)

@Serializable
data class RateItem(val name: String, val rate: Long) // counted in half days

enum class Screen { Daily, Expenses, Ledger }
```

Why JSON rather than a settings table:

- Settings are always read and written as a whole, never queried.
- A new field with a default needs no Room migration. Old JSON decodes with the default; `ignoreUnknownKeys` lets an older app read newer JSON.
- It goes to the sheet as one cell and to a backup as one value.

### Templates

A template is a `ProjectSettings` value in code. Creating a project copies it. The project never references the template afterwards, so changing a template never changes existing projects, and editing a project never changes the template.

```kotlin
val Templates = listOf(
    "Renovation / construction" to ProjectSettings(
        screens = listOf(Screen.Daily, Screen.Ledger),
        rateItems = listOf(RateItem("Mistri", 1000_00), RateItem("Majdoor", 600_00)),
        categories = listOf("Tea", "Rassi", "Brush", "Transport"),
        partyLabel = "Vendor",
    ),
    "Wedding" to ProjectSettings(
        screens = listOf(Screen.Expenses, Screen.Ledger),
        categories = listOf("Venue", "Catering", "Decor", "Clothes", "Jewellery", "Gifts", "Travel"),
    ),
    "Blank" to ProjectSettings(screens = listOf(Screen.Expenses)),
)
```

```mermaid
flowchart LR
  T[Built-in template] -- copy --> P1[Project settings]
  E[Existing project] -- "copy settings (no entries)" --> P2[New project settings]
  P1 --> S[Edit in project Settings]
  P2 --> S
```

"New project" offers the built-in templates plus "Same settings as <project>". That second option covers user-made templates without a template table or editor. Adding a built-in template is one new list entry in `data/Model.kt`.

## 4. Screens

Single activity, Navigation Compose with type-safe routes. Material 3 throughout: `MaterialTheme` colors (with dynamic color on Android 12+), `WindowSizeClass` for tablets, 48dp touch targets, `LazyColumn` for every list, forms in `ModalBottomSheet`, state in ViewModels backed by Room `Flow`s.

```mermaid
flowchart TD
  L[Projects list] --> H[Project]
  H --> D[Daily tab]
  H --> X[Expenses tab]
  H --> G[Ledger tab]
  G --> V[Party ledger]
  H --> PS[Book settings: rate items, categories, linked party, screens]
  L --> AS[App settings: Google sync, CSV export, restore]
  D -. "add / edit" .-> Sheet[Bottom sheet form]
  X -.-> Sheet
  V -.-> Sheet
```

The look follows cash book apps that people in India already know: white cards on a grey background, one totals card at the top of every list, entries grouped under date headings, and big buttons fixed at the bottom. In the app, a project is called a **book**.

- **Books list**: one card per book with its name, when it last changed, total spent, and what you owe or have paid in advance. The last opened book opens on launch, so a one-book user never sees this screen.
- **Book**: tabs at the top for the screens in `settings.screens` (none when there is one), export and settings in the top bar, and the tab's action as a full-width button at the bottom.
- **Daily**: totals card (workers, other expenses, days), the linked thekedar's balance, then one card per day under month headings, with worker counts as tags and the total till that day. "Add day" starts with the previous day's counts.
- **Expenses**: totals card (all, this month), category filter chips, entries grouped by date. The form puts the amount first and has "Save & add new".
- **Vendors** (the label comes from `partyLabel`): what you owe in total, advances, and one row per vendor.
- **Vendor ledger**: like a passbook. Each line has a tag (Credit · taken or Debit · paid), the amount with + or −, and what you owe after it. Two buttons at the bottom: red **Credit · taken** and green **Debit · paid**. The form shows what you owe now and after saving.

Colors carry meaning and never come from the wallpaper:

| Color | Means |
|---|---|
| Red | Money spent, credit taken, what you owe |
| Green | Debit paid, advance |

## 5. Storage and sync

Room on the phone is always the source of truth. The user picks one of two modes per project.

### Local only

- **CSV export**: Storage Access Framework `ACTION_CREATE_DOCUMENT`, so the user picks where the file goes (Downloads, Drive, WhatsApp). No storage permission. One CSV per project, one row per entry.
- **Android Auto Backup**: on by default (`allowBackup=true`). Android copies the app's database to the user's Google Drive about once a day and restores it on reinstall or on a new phone signed in to the same Google account. No code, no sign-in. Limits: the user cannot see or open the backup, it runs only on Wi-Fi while charging and idle, and it is a whole-app snapshot, not sync.

### Google Sheet

Each project gets one spreadsheet in the user's Drive, created by the app. Tabs: `Entries`, `Parties`, `Settings`. The sheet is readable and filterable, and it is also the backup: a new phone restores a project by reading it.

```mermaid
sequenceDiagram
  participant UI
  participant Room
  participant W as WorkManager job
  participant S as Google Sheet
  UI->>Room: save entry (updatedAt = now)
  Room-->>UI: Flow updates the screen at once
  Room->>W: enqueue unique "sync <project>" (network required, 5 s delay)
  W->>S: read Entries, Parties, Settings
  W->>Room: merge by id, newer updatedAt wins, deleted rows stay deleted
  W->>S: rewrite the tabs from Room
```

- **Scope**: `drive.file` only. Google rates it non-sensitive: the app sees only files it created or the user opened with it. No access to the rest of the user's Drive, and no security assessment to publish. The broader `spreadsheets` scope is sensitive and needs extra verification, so it is not used.
- **Auth**: Google Identity Services `AuthorizationClient` (play-services-auth) gives an access token on the phone. No backend server. Needs a Google Cloud project with the Sheets API enabled and an Android OAuth client (package name + signing SHA-1).
- **API**: four Sheets REST calls (create spreadsheet, `values:batchGet`, `values:batchClear`, `values:batchUpdate`) over HTTPS with kotlinx.serialization. The Google Java client libraries are not needed for four calls.
- **Push**: every change enqueues one unique WorkManager job per project with `ExistingWorkPolicy.REPLACE`, so a burst of edits becomes one sync. WorkManager handles offline, retries with backoff and app restarts.
- **Pull and merge**: each sync reads the sheet before writing, and the app syncs when it opens. Merging is per row by `id` and `updatedAt`, so two phones on the same Google account can both edit. The old app overwrote the whole dataset and the last save won.
- **Edits in the sheet**: the app owns the tabs and rewrites them, so hand edits there are lost. Add your own tabs or charts beside them.
- **Formula injection**: text that starts with `=`, `+`, `-` or `@` is written with `valueInputOption=RAW`, so it is never run as a formula.

### Options considered and rejected

| Option | Why not |
|---|---|
| Apps Script web app (current approach) | No Cloud project needed, but every user must paste a script and deploy it, and anyone with the URL can read and write. Fine for one household, not for other users. |
| Drive `appDataFolder` JSON backup | Hidden from the user and not readable. The sheet does the same job and is readable. |
| Firebase / own server | Running cost and a backend to maintain, and the data no longer lives in the user's own Drive. |
| Two-way sync of hand edits in the sheet | Needs change detection on cells the user typed into. Large, error-prone, and not asked for. |

## 6. Code layout

One Gradle module. No Hilt and no ViewModels: `App` (the `Application`) holds the database, and screens collect Room `Flow`s directly. Writes run on the app's own coroutine scope, so closing a sheet never cancels a save. The activity handles configuration changes itself, so forms keep what was typed on rotation.

```
app/src/main/java/dev/adityaongit/expenses/
  MainActivity.kt   App, routes, navigation
  data/Model.kt     entities, ProjectSettings, Templates
  data/Db.kt        Room database and DAO
  data/Ledger.kt    days, ledger math, money, CSV (pure Kotlin, unit tested)
  ui/Ui.kt          theme, shared fields and sheets
  ui/Projects.kt    project list, new project
  ui/Project.kt     Daily, Expenses and Ledger tabs, day and expense forms
  ui/Party.kt       a party's ledger, credit/debit form
  ui/Settings.kt    project settings, CSV export, delete
```

Dependencies: Compose BOM, Material 3, Navigation Compose, Room (KSP), kotlinx.serialization. WorkManager and play-services-auth are added with Google sync. minSdk 26.

## 7. Build order

1. **Done.** Scaffold, Room, projects, templates, Daily, Expenses, Ledger and CSV export. The app is complete in local mode.
2. Google sign-in, sheet creation, push.
3. Pull and merge, restore a project on a new phone.
4. Import the renovation data from the current "Home Renovation" sheet: `App Days` become `WORK` rows (one per rate item), `App Misc` become `EXPENSE` rows, `bill` becomes `CREDIT` and `payment` becomes `DEBIT`.

## 8. Later

- **Sharing a project with another Google account.** Not needed now. With `drive.file`, a second account cannot open a sheet the first one's app created, so this needs the sensitive `drive` or `spreadsheets` scope (Google verification) or a server. Same-account, multi-phone sync works without either.
- **Budgets.** A wedding usually has a budget per category. It would be one optional field on `ProjectSettings`.
