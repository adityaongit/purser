# Threat model: Purser
<!-- threat-model-format: 1 -->

## System
Purser is an Android app that keeps one person's cash books on their own phone. It has no server and no accounts.
The books are in a Room database and the bill photos in the app's private files. With the user's permission it reads
new bank SMS and the notifications of payment apps, and turns them into entries. It uses the network for a backup to the
user's own Google Drive (scope `drive.file`), and to ask GitHub once a day for the app's latest release. Tests, `docs/` and `scripts/` do not ship.

## Principals
- P1 Sender of a message: anyone who can send this phone an SMS or a notification. Controls: the text, and to a degree
  the sender's name. Trusted for: nothing.
- P2 Another app on the phone, without root. Controls: the intents it sends and the notifications it posts. Trusted
  for: nothing.
- P3 Maker of a file: whoever made a CSV or a backup that the user imports. Controls: all of its bytes. Trusted for:
  nothing until the user confirms the import, and never for paths or code.
- P4 Someone who holds the unlocked phone while the app is locked. Trusted for: nothing inside the app.
- P5 The user. Trusted for everything.

## Assets
- A1 The books, with the bank messages behind them: what the user earns, spends, owes, and with whom.
- A2 The Google Drive access token: reads and writes the backups.
- A3 The truth of the books: no entry that did not happen, none lost.

## Wanted
- W1 Reading or changing A1 from another app: exported components, content URIs, intents. Where: S1, S4. Why: privacy is
  the reason the app exists.
- W2 Data that leaves the phone other than by the user's own export, share or backup. Where: all.
- W3 A message or a file that crashes the app on every start, hangs it, or destroys what is there. Where: S2, S3.
- W4 A file that writes outside the app's restore folder, or reads another file. Where: S3.
- W5 A way past the app lock. Where: S1.
- W6 A message from a sender who is not a bank that is logged as a payment. Where: S2.

## Not wanted
- N1 Attacks that need root, a debugger or a modified system. Reason: Android's sandbox is already lost.
- N2 The release is signed with the debug key. Reason: the app is installed by hand, not from a store; written in the
  README. Source: `app/build.gradle.kts`.
- N3 A bank header (VM-HDFCBK) that a telecom operator lets someone spoof. Reason: it can't be told apart on the phone;
  each entry keeps its message as proof and can be deleted.
- N4 Backups and CSV files that the user saves are not encrypted. Reason: they are for the user to open and keep.
- N5 What is in a "payment logged" notification or the daily reminder (a count of entries, no amounts) while the app lock is on. Reason: the bank's own SMS shows the same on
  the same screen, and Android can hide notification text on the lock screen.
- N6 An app that carries a payment app's package name. Reason: Android allows one app per name, so the real one can't be
  installed; the user has to sideload it and give notification access.

## Validation
- V1 A finding names the principal, the input it sends and the code path to the harm.
- V2 `./gradlew :app:testDebugUnitTest` runs the parser, CSV and ledger tests.

## Surfaces
### S1 App entry and lock
- paths: `app/src/main/AndroidManifest.xml`, `app/src/main/java/dev/adityaongit/expenses/*.kt`
- reached by: P2, P4
- input: launcher, shortcut and notification intents
- invariants:
  - I1 With the lock on, no page is shown before the phone's own unlock succeeds. Leaving for less than 60 seconds does
    not lock. Enforced: `Lock.kt`.
  - I2 Only `MainActivity` and `SmsReceiver` are exported, and only the system can reach the receiver. Enforced:
    `AndroidManifest.xml`.
  - I3 The home-screen widget shows no amounts while the lock is on. Enforced: `Widget.kt`.
- sinks: opening an entry, starting a new one

### S2 Reading messages
- paths: `app/src/main/java/dev/adityaongit/expenses/data/AutoLog.kt`,
  `app/src/main/java/dev/adityaongit/expenses/data/PaymentParser.kt`
- reached by: P1, P2
- input: SMS and notification text
- invariants:
  - I1 Only an SMS header, the exact name of a known bank, or a listed payment app is read. A header the app does not know
    is accepted, so small banks work. Enforced: `PaymentParser.kt` `isBankSender`, `AutoLog.kt`.
  - I2 A message is cut to a fixed length before the parser sees it. Enforced: `AutoLog.kt`.
  - I3 Text that is not a payment is not stored. Enforced: `AutoLog.kt`.
- sinks: new entries, a notification

### S3 Imported files
- paths: `app/src/main/java/dev/adityaongit/expenses/data/Backup.kt`,
  `app/src/main/java/dev/adityaongit/expenses/data/Csv.kt`,
  `app/src/main/java/dev/adityaongit/expenses/data/Bills.kt`,
  `app/src/main/java/dev/adityaongit/expenses/ui/settings/*.kt`
- reached by: P3
- input: a zip with a database and photos, a CSV
- invariants:
  - I1 A backup is unpacked to its own folder, checked, and replaces the books only after the user confirms. Enforced:
    `Backup.kt` `stageBackup`, `applyStagedBackup`.
  - I2 A name in the zip never becomes a path. Enforced: `Backup.kt` `unpack`, `Bills.kt` `file`.
  - I3 A backup is read whole before the user is asked, and holds only tables and indexes. Enforced: `Backup.kt` `readAll`.
  - I4 An id from a file can't equal a page's own list key. Enforced: a prefix with a colon on each list key.
- sinks: the database file, the bills folder

### S4 What leaves the app
- paths: `app/src/main/java/dev/adityaongit/expenses/data/Drive.kt`,
  `app/src/main/java/dev/adityaongit/expenses/data/Updates.kt`,
  `app/src/main/java/dev/adityaongit/expenses/ui/report/*.kt`,
  `app/src/main/java/dev/adityaongit/expenses/ui/book/Remind.kt`, `app/src/main/java/dev/adityaongit/expenses/ui/kit/Files.kt`,
  `app/src/main/res/xml/*.xml`
- reached by: P2, P3
- input: note text in CSV and PDF, party names in a WhatsApp reminder, answers from the Drive API and GitHub
- invariants:
  - I1 The file provider serves only `cache/camera` and `cache/reports`. Enforced: `file_paths.xml`.
  - I2 A CSV cell that a spreadsheet would run as a formula is made plain text. Enforced: `Csv.kt` `csvCell`.
  - I3 The Drive token is never stored or logged. Enforced: `Drive.kt`.
  - I4 Android's cloud backup gets the books only when the phone encrypts them; Android 8 can't, so it gets nothing.
    Enforced: `backup_rules*.xml`.
  - I5 A WhatsApp reminder is only typed into the chat; the user sends it. A phone number is cut to its digits before it
    goes into the link. Enforced: `Remind.kt`.
  - I6 The check for updates sends no data of the user or the phone. It offers only an APK from this project's releases,
    which the browser downloads; Android installs it only when it is signed with the same key. Enforced: `Updates.kt`.
- sinks: share sheet, Drive upload, a link opened in the browser, a chat in WhatsApp or Google Messages
