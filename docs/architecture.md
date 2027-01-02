# Architecture

Purser is a native Android app in Kotlin and Jetpack Compose, with a Room database. There is one Gradle module and no server. One person keeps several books (household, renovation, wedding, shop), and each is a list of money in and money out with a running balance.

In the code a book is `Book`. Its table is still called `projects`, the first name it had, so old databases open without a rebuild.

## Data model

```mermaid
erDiagram
  BUSINESS ||--o{ BOOK : groups
  BOOK ||--o{ PARTY : has
  BOOK ||--o{ ENTRY : has
  BOOK ||--o{ REPEAT : has
  BOOK ||--o{ ACTIVITY : "history of"
  PARTY ||--o{ ENTRY : "optional"
  REPEAT ||--o{ ENTRY : makes
  ENTRY ||--o{ CAPTURE : "read from"
  BOOK {
    string id
    string name
    string settingsJson "BookSettings"
    string businessId
  }
  ENTRY {
    string id
    date date
    enum kind "IN, OUT, CREDIT (udhaar taken), LENT (udhaar given), MOVE (transfer)"
    long amount "paise"
    string item "category"
    string partyId
    enum mode "CASH, UPI, CARD, BANK"
    string account "HDFC Bank ··1234"
    string toAccount "only for MOVE"
    string repeatId
    string splitId "shared by the parts of one payment"
    string photo "file in filesDir/bills"
  }
  CAPTURE {
    string id "hash of the message"
    string text
    string ref
    string entryId
  }
  REPEAT {
    enum every "WEEK, MONTH, YEAR"
    date start
    date next
  }
```

Two more tables stand alone: `accounts` (saved accounts and cards, each with a balance if you gave one) and `category_looks` (a category's picked icon and colour, for every book). An entry keeps its account and category as text, so nothing breaks when either is deleted; renaming one renames its entries.

- **Money is `Long` paise.** There is no floating point money.
- **Every row has a UUID**, so a CSV row can find its entry again.
- **Book settings are JSON in one column.** They are always read and written whole, and a new field with a default needs no migration.
- **Migrations.** The schema is at version 10, and every version is in `app/schemas`. Versions 3 and 5 are written by hand in `AppDatabase.kt`; Room makes the others.

## Money rules

| Kind | Shown as | Cash balance | What you owe the party |
|---|---|---|---|
| `IN` | Cash In | goes up | goes up: you received money from them |
| `OUT` | Cash Out | goes down | goes down: you paid them |
| `CREDIT` | Udhaar taken | no change | goes up: taken, not paid yet |
| `LENT` | Udhaar given | no change | goes down: they took it from you, not paid yet |
| `MOVE` | Transfer | no change | no party |

```mermaid
flowchart LR
  U[Udhaar taken from a party] -->|adds| D[Due to the party]
  P[Cash Out to the party] -->|lowers| D
  P -->|lowers| B[Cash balance]
  I[Cash In] -->|raises| B
  O[Cash Out, no party] -->|lowers| B
  T[Transfer between own accounts] -.->|changes neither| B
  G[Udhaar given to a party] -->|lowers| D
  D -->|below zero| A[They owe you]
```

- **Balance** = cash in − cash out.
- **Due** = udhaar taken + received − paid − udhaar given, per party. Below zero, they owe you. The two are summed apart, so an advance to the caterer never cancels what you owe the decorator.
- **Cost** = cash out + udhaar still owed. Paying udhaar moves it from one part to the other, so nothing is counted twice.
- **Budget left** = budget − cost, for the whole book or for the month. A category's budget is a part of the book's, never added to it.
- **Spending by category** counts udhaar when it is taken. A payment to a party with no category is left out, because the udhaar it settles was already counted.
- **Transfers** (a card bill, cash from an ATM) are in no total of a book. They do move account balances.
- **A split payment** is saved as one entry per part with the same `splitId`. A person's part is money paid for them, so they owe it to you. The parts always add up to the payment.

## Account balances

```mermaid
flowchart LR
  S[Balance you typed, and when] --> B[Balance now]
  E[Entries on that account added since] -->|in raises, out lowers| B
  M[Bank SMS that gives the balance left] -->|replaces the number and the time| S
```

A balance is a number and the moment it was true (`Account.balance`, `balanceAt`). Every entry on the account after that moves it, so a missed entry is off only until the bank's next SMS with a balance. For a credit card the balance is what is to be paid. `data/Balances.kt`, covered by `BalancesTest`.

The rules above are plain Kotlin in `data/Ledger.kt` and `data/Reports.kt`, covered by `LedgerTest` and `ReportsTest`.

## Repeating entries

```mermaid
flowchart TD
  O[App opens] --> Q{A repeat's next date has come?}
  Q -->|no| Z[Nothing]
  Q -->|yes| S{Same amount already entered within 3 days?}
  S -->|yes| T[Tie that entry to the repeat]
  S -->|no| N[Make the entry]
  T --> A[Move on to the next date]
  N --> A
  A --> Q
  M[Bank message, later] -->|same amount, near its date| C[Confirms the entry instead of adding one]
```

They run when the app opens, not in the background, because until then nobody looks at the entries. Dates count from the start, so rent on the 31st stays on the 31st after a February. At most 500 are made at once; the rest follow at the next start.

## Updates

```mermaid
flowchart TD
  O[App opens] --> D{Asked GitHub in the last day?}
  D -->|yes| Z[Nothing]
  D -->|no| G[Read the latest release]
  G -->|no network| Z
  G --> N{Newer than this version, with an APK, and not offered before?}
  N -->|no| Z
  N -->|yes| F{A form or sheet is open?}
  F -->|yes| W[Wait until it is closed]
  W --> S
  F -->|no| S[Sheet: what changed, Download]
  S -->|Download| B[The browser gets the APK, Android installs it over the app]
  S -->|closed| R[Settings keeps showing the new version]
```

Settings > Check for updates asks at once. What the sheet shows is the list in the release's notes, the lines that start with `- `, so they are written for the user and kept short. `data/Updates.kt`, covered by `UpdatesTest`.

## Screens

One activity and Navigation Compose with type-safe routes (`Nav.kt`).

```mermaid
flowchart TD
  H[Home: balance, books, latest entries] --> B[Book]
  H --> S[Settings]
  H -. sheet .-> W[Businesses]
  B --> E[Entries tab]
  B --> P[Parties tab]
  B --> C[Charts tab]
  E --> D[Entry page]
  P --> L[Party ledger]
  B -->|+| F[Entry form]
  B -. menu .-> BS[Book settings, report, activity]
  BS --> BC[Categories]
  BS --> EF[Entry form]
  S --> AL[Auto-log]
  S --> AC[Accounts and cards]
  S --> R[Repeating entries]
  S --> G[General: lock, reminder, widget]
  S --> AP[Appearance]
  S --> BK[Backup, CSV, Google Drive]
```

Forms and choices are pages or bottom sheets. Deleting shows a snackbar with Undo. How it looks is in [DESIGN.md](../DESIGN.md).

## Code layout

```
app/src/main/java/dev/adityaongit/expenses/
  App.kt            what lives as long as the app: database, preferences, writes
  MainActivity.kt   theme and navigation host
  Nav.kt            routes
  Lock.kt           app lock
  Notify.kt         notifications: a payment logged, the daily reminder
  Reminder.kt       when the daily reminder comes
  Widget.kt         the home-screen widget
  data/             no UI; most of it has no Android in it either
    Model.kt          tables and settings
    AppDatabase.kt    database and migrations       Store.kt   every query
    Ledger.kt         balances and dues             Balances.kt what is in each account
    Reports.kt        totals by category and month  Repeats.kt when an entry comes back
    Money.kt          rupees as text and back
    PaymentParser.kt  bank message to payment       AutoLog.kt SMS and notifications, saving
    Banks.kt          bank list and search          Bills.kt   bill photos
    Backup.kt         full backup and restore       Csv.kt     export and import
    Drive.kt          Google Drive backup           Prefs.kt   app settings
    Updates.kt        newer releases on GitHub
  ui/
    theme/   every colour and text style; no other file has a colour value for the app
    kit/     parts shared by all pages
    home/  book/  entry/  category/  report/  settings/     one folder per area
```

## Decisions

| Decision | Why |
|---|---|
| No view models, no dependency injection | `App` holds the database, and screens collect Room flows directly. One user and one database need no more. |
| Writes run on the app's own scope | Closing a sheet or leaving a page never cancels a save. A write that fails shows a message. |
| Whole lists in memory | A book is read whole and filtered in Kotlin. Measured with 50,000 entries: starting and scrolling are as fast as with 200. Paging can wait. |
| The activity handles rotation itself | Forms keep what was typed. |
| Logos ship in the app | No server learns where the user spends. `scripts/shops.txt` lists about 760 shops and the words that find them; `scripts/fetch-logos.py` downloads what is missing and writes `ShopLogos.kt`. |
| The glass is written here (`ui/kit/Glass.kt`) | It is one shader and a few modifiers. The library that does the same needs a newer Compose than the stable one. |
| The browser downloads an update, not the app | The app needs no permission to install other apps. |
| The reminder is one piece of WorkManager work that sets the next | No exact-alarm permission. Android may bring it a few minutes late. |
| WhatsApp gets the text, the user sends it | No contacts or messaging permission. |
| `OUT` has no minus sign on screen | As in Google Pay: spending is the usual case, so only money in is marked. |

## Not built

- **Sharing a book with another person.** With Drive's `drive.file` permission a second Google account can't open a file the first one's app made. This needs a wider permission, which Google has to verify, or a server.
- **Sync between two phones.** Backup and restore move everything; there is no merge.
- **Members and roles.**
