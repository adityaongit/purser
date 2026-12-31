<div align="center">

<img src="docs/images/logo.svg" width="96" alt="Purser logo">

# Purser

**Cash books that fill themselves in.**<br>
A native Android expense tracker that reads your bank's messages on your phone, and keeps them there.

[**Download the APK**](https://github.com/adityaongit/purser/releases/latest) · Android 8 or later · 3 MB · no account, no server, no ads

<br>

<img src="docs/images/home.webp" width="24%" alt="Home: total balance, this month, books and latest entries">
<img src="docs/images/book.webp" width="24%" alt="A book: balance, budget and entries by day">
<img src="docs/images/charts.webp" width="24%" alt="Charts: spending by category and account">
<img src="docs/images/entry.webp" width="24%" alt="One entry, with the bank message it came from">

</div>

## Why

Apps that log your payments ask to read your SMS and notifications, and you have to trust where those go. Purser does the reading on the phone, in code you can check: [`AutoLog.kt`](app/src/main/java/dev/adityaongit/expenses/data/AutoLog.kt) and [`PaymentParser.kt`](app/src/main/java/dev/adityaongit/expenses/data/PaymentParser.kt) make no network calls.

It is also a proper cash book. One book per household, renovation, wedding or shop, and a ledger for each person you buy from on credit (udhaar), so both the cash balance and what you owe are right.

## Features

| | |
|---|---|
| **Logs payments by itself** | UPI, card and bank payments from bank SMS or notifications, with the shop, account, time and reference. The SMS and the UPI app telling you twice makes one entry. |
| **Books** | Each with its own balance, categories, budget and colour. Group them by business. |
| **Udhaar** | What you owe each party, a passbook-style ledger, and advances. |
| **Budgets** | For the whole book or each month, and per category. |
| **Repeating entries** | Rent, salary, subscriptions. A bank message about one confirms it instead of adding a second. |
| **Accounts and cards** | Save them once, pick them in one tap, see what went through each. Card bills and ATM withdrawals are transfers, not spending. |
| **Charts and reports** | By category, account and month. Share a PDF, or export CSV for Excel. |
| **Bills** | A photo on any entry, and any entry as a picture to send. |
| **App lock** | Your phone's own fingerprint or PIN. |
| **Backup** | A single file, CSV both ways, or automatic backup to your own Google Drive. |

<div align="center">
<img src="docs/images/add.webp" width="24%" alt="Adding an entry on a calculator keypad">
<img src="docs/images/parties.webp" width="24%" alt="Parties and what you owe each">
<img src="docs/images/party.webp" width="24%" alt="One party's ledger">
<img src="docs/images/report.webp" width="24%" alt="Choosing a report to share">
<br><br>
<img src="docs/images/home-dark.webp" width="24%" alt="Home in dark mode">
<img src="docs/images/charts-dark.webp" width="24%" alt="Charts in dark mode">
<img src="docs/images/report-dark.webp" width="24%" alt="Reports in dark mode">
<img src="docs/images/autolog.webp" width="24%" alt="Auto-log settings">
<br>
<sub>Demo data. Names and amounts are made up.</sub>
</div>

## How a payment gets logged

```mermaid
flowchart LR
  S[Bank SMS] --> F{From a bank or a payment app?}
  N[Notification] --> F
  F -->|no| X[Ignored, never stored]
  F -->|yes| P{A finished payment?}
  P -->|OTP, offer, request, failure| X
  P -->|yes| D{Already logged?}
  D -->|yes| M[Adds what was missing]
  D -->|no| E[New entry, with the message as proof]
```

It is off until you turn it on. How the book, category and account are chosen, and what to do when Android restricts the permission, is in [docs/auto-log.md](docs/auto-log.md).

## Install

1. Download the APK from [Releases](https://github.com/adityaongit/purser/releases/latest) on your phone and open it. Android asks you to allow installs from your browser.
2. Make a book.
3. For auto-log, open **Settings > Auto-log payments**. On Android 13 or later you first have to [allow restricted settings](docs/auto-log.md#setting-up-a-phone), because the app is not from a store.

Good to know:

- **Signing.** The APK is signed with the developer's debug key, not a Play Store key. Releases from this page update each other. A build you make yourself has another key, so Android makes you remove the installed app first, and its data goes with it: export a backup before.
- **Google Drive backup** works only for Google accounts on the project's test list for now ([why](docs/drive-backup.md#google-cloud-setup)). The backup file and CSV work for everyone.

## Privacy

- Your books stay in the app's private storage. There is no server, analytics or crash reporting.
- The app asks for new SMS only (`RECEIVE_SMS`). It can't open your inbox or send messages.
- The network is used for one thing: a backup to your own Google Drive, if you turn it on. The app can see only the files it made there.
- Shop and bank logos ship inside the app, so no server learns where you spend.
- What it defends against, and what it does not, is written down in [docs/threat-model.md](docs/threat-model.md).

## Build

Needs JDK 17 or later and the Android SDK (`local.properties` with `sdk.dir`, or `ANDROID_HOME`).

```sh
./gradlew :app:installDebug        # on a connected phone or emulator
./gradlew :app:testDebugUnitTest   # money, ledger, bank messages, CSV, repeats, logos
./gradlew :app:assembleRelease     # app/build/outputs/apk/release/app-release.apk
scripts/seed-demo.py               # demo books, emulator only; safe to run again
```

Kotlin, Jetpack Compose and Room. No dependency injection, no view models, one module:

```
app/src/main/java/dev/adityaongit/expenses/
  data/         entities, database, ledger maths, bank messages, backup, CSV, Drive
  ui/theme/     every colour and text style
  ui/kit/       shared parts: cards, rows, sheets, fields, keypad, logos
  ui/home/      home, books, businesses
  ui/book/      a book: entries, parties, charts, budget
  ui/entry/     an entry: form, page, bill photo
  ui/category/  category icons and picker
  ui/report/    PDF and CSV reports
  ui/settings/  accounts, auto-log, repeats, backup
```

Code is formatted with [ktfmt](https://github.com/facebook/ktfmt), `--kotlinlang-style`.

| Read more | |
|---|---|
| [Architecture](docs/architecture.md) | Data model, money rules, screens, decisions |
| [Auto-log](docs/auto-log.md) | What is read, how it is matched, phone setup |
| [Drive backup](docs/drive-backup.md) | How it works, Google Cloud setup |
| [Threat model](docs/threat-model.md) | Who could attack what, and the answer |
| [Design system](DESIGN.md) · [Product](PRODUCT.md) | How it looks and why it exists |

## Credits

- Icons: [Phosphor](https://phosphoricons.com) (MIT).
- Font: [Google Sans](https://github.com/googlefonts/googlesans), cut down to Latin (SIL OFL). "Google Sans" is a trademark of Google LLC; this app is not affiliated with Google.
- Bank marks: the `nkscoder-indian-banks` package (MIT). Bank names: [Razorpay's IFSC data](https://github.com/razorpay/ifsc) (MIT), cut down to banks live on UPI.
- Shop icons come from each app's Play Store page (`scripts/fetch-logos.py`).
- Licence texts are in [docs/licenses](docs/licenses).

Shop and bank names and logos are trademarks of their owners. They only label a payment to that shop or bank, and mean no affiliation or endorsement.
