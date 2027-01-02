<div align="center">

<img src="docs/images/logo.svg" width="96" alt="Purser logo">

# Purser

**Cash books that fill themselves in.**<br>
A native Android expense tracker that reads your bank's messages on your phone, and keeps them there.

[**Download the APK**](https://github.com/adityaongit/purser/releases/latest) · Android 8 or later · 5 MB · no account, no server, no ads

<br>

<img src="docs/images/home.webp" width="24%" alt="Home: total balance, this month, what you owe and are owed, and the books">
<img src="docs/images/book.webp" width="24%" alt="A book: entries by day with the shops' logos, under a glass tab bar">
<img src="docs/images/charts.webp" width="24%" alt="Charts: spending by category">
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
| **Udhaar, both ways** | What you owe each party and what they owe you, in a passbook-style ledger. Remind them on WhatsApp in two taps. |
| **Split a payment** | Between friends, who then owe you their part, or between categories. |
| **Live account balances** | Say once what is in an account. Entries move it, and the bank's own SMS corrects it. Cards show what is to be paid. |
| **Budgets** | For the whole book or each month, and per category. |
| **Repeating entries** | Rent, salary, subscriptions. A bank message about one confirms it instead of adding a second. |
| **760 shop logos** | From Zomato to your electricity board, found on the phone. No logo service learns where you spend. |
| **Charts and reports** | By category, account and month. Share a PDF, or export CSV for Excel. |
| **Change many at once** | Hold an entry, pick more, then change the category or account, move or delete them. Undo works. |
| **One tap away** | A home-screen widget, shortcuts on the app icon and a daily reminder. |
| **Bills** | A photo on any entry, and any entry as a picture to send. |
| **App lock** | Your phone's own fingerprint or PIN. It hides the widget's numbers too. |
| **Backup** | A single file, CSV both ways, or automatic backup to your own Google Drive. |

<div align="center">
<img src="docs/images/add.webp" width="24%" alt="Adding an entry on a calculator keypad">
<img src="docs/images/split.webp" width="24%" alt="Splitting a dinner between three people">
<img src="docs/images/party.webp" width="24%" alt="One party's ledger, with a button to remind them on WhatsApp">
<img src="docs/images/accounts.webp" width="24%" alt="Accounts with their balances">
<br><br>
<img src="docs/images/bulk.webp" width="24%" alt="Three entries picked, with a glass bar to change them">
<img src="docs/images/report.webp" width="24%" alt="Choosing a report to share">
<img src="docs/images/widget.webp" width="24%" alt="The home-screen widget and the shortcuts on the app icon">
<img src="docs/images/book-light.webp" width="24%" alt="A book in light mode">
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
- The app asks for new SMS only (`RECEIVE_SMS`). It can't open your inbox or send messages. A WhatsApp reminder is typed in for you to send.
- The network is used for two things. A backup to your own Google Drive, if you turn it on; the app can see only the files it made there. And once a day, when you open the app, it asks GitHub for the latest release; the request says nothing about you or your books.
- Shop and bank logos ship inside the app, so no server learns where you spend.
- What it defends against, and what it does not, is written down in [docs/threat-model.md](docs/threat-model.md).

## Build

Needs JDK 17 or later and the Android SDK (`local.properties` with `sdk.dir`, or `ANDROID_HOME`).

```sh
./gradlew :app:installDebug        # on a connected phone or emulator
./gradlew :app:testDebugUnitTest   # money, ledger, balances, bank messages, CSV, logos
./gradlew :app:assembleRelease     # app/build/outputs/apk/release/app-release.apk
scripts/seed-demo.py               # demo books, emulator only; safe to run again
```

Kotlin, Jetpack Compose and Room. No dependency injection, no view models, one module:

```
app/src/main/java/dev/adityaongit/expenses/
  data/         entities, database, ledger maths, bank messages, backup, CSV, Drive
  ui/theme/     every colour and text style
  ui/kit/       shared parts: glass, cards, rows, sheets, fields, keypad, logos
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
- The glass is written for this app, after iOS 26 and the ideas in [Kyant0/backdrop](https://github.com/Kyant0/AndroidLiquidGlass) (Apache 2.0).
- Font: [Google Sans](https://github.com/googlefonts/googlesans), cut down to Latin (SIL OFL). "Google Sans" is a trademark of Google LLC; this app is not affiliated with Google.
- Bank marks: the `nkscoder-indian-banks` package (MIT). Bank names: [Razorpay's IFSC data](https://github.com/razorpay/ifsc) (MIT), cut down to banks live on UPI.
- Shop icons come from each app's Play Store page or the shop's own website (`scripts/shops.txt`, `scripts/fetch-logos.py`).
- Licence texts are in [docs/licenses](docs/licenses).

Shop and bank names and logos are trademarks of their owners. They only label a payment to that shop or bank, and mean no affiliation or endorsement.
