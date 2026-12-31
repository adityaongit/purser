# Backup

There are three ways to keep a copy, all in **Settings > Backup and restore**.

| | What is in it | Where it goes | Restoring |
|---|---|---|---|
| **Backup file** (`.zip`) | Database, bill photos, manifest | Wherever you save it | Replaces everything on the phone |
| **CSV** | Entries as rows, without photos | Wherever you save it | Adds to what is there; rows with a known ID are updated |
| **Google Drive** | The backup file and, if chosen, the CSV | A "Purser Backups" folder in your own Drive | Pick a backup from the list |

Android's own backup also copies the app to your Google account, but only on phones that can encrypt it: Android 9 or later with a screen lock. The backup file and the CSV are not encrypted, so keep them where you would keep a bank statement.

## Restoring

```mermaid
flowchart TD
  A[Pick a backup file, or one from Drive] --> B[Unpack into its own folder]
  B --> C{Ours, not from a newer version, and every row reads well?}
  C -->|no| X[Say why. Nothing has changed]
  C -->|yes| D[Show what is in it and what is on the phone]
  D -->|Cancel| Y[Unpacked files are deleted]
  D -->|Replace and restart| E[Restart, then swap the files before the database opens]
  E --> F[Room brings an older backup up to date]
```

A backup is somebody's file until it is checked, so it is opened and read whole before anything on the phone is touched. The checks are in `readAll` in `data/Backup.kt`.

## Backing up to Google Drive

```mermaid
flowchart TD
  A[Scheduled run, or Back up now] --> B{Google gives a token?}
  B -->|it wants to ask again| Z[Settings says: connect again]
  B -->|yes| C{Any entries on this phone?}
  C -->|no| Y[Stop: an empty phone must not replace a backup]
  C -->|yes| D{Folder still there?}
  D -->|no| E[Find an earlier one that this user owns, or make it]
  D -->|yes| F
  E --> F{Replace the same file?}
  F -->|yes| G[Upload over it. Drive keeps old versions about 30 days]
  F -->|no| H[Upload a dated file, then delete all but the newest 10]
```

- **Permission:** `drive.file` only. The app sees the files it made and nothing else in the Drive.
- **Schedule:** WorkManager, every so many days, on Wi-Fi only if chosen, and not on a low battery.
- **No secrets in the app.** Google knows the app by package name and signing key. The token is asked for each time and never stored.
- The calls are plain HTTPS in `data/Drive.kt`; five calls did not need Google's client library.

## Google Cloud setup

Google gives tokens only to registered apps, so a build signed with another key needs its own project. It is free and takes about ten minutes.

1. Create a Google Cloud project and turn on the **Google Drive API**.
2. Set up the consent screen: audience External, the app's name, a support email, and the `drive.file` scope.
3. Create an OAuth client of type **Android** with the package name `dev.adityaongit.expenses` and the SHA-1 from `./gradlew signingReport`.
4. Add the Google accounts that will use it under **Audience > Test users**.

The project behind the released APK is in **Testing**, because publishing needs a homepage and a privacy policy page. Until then only accounts on its test list can connect, and Google asks them to connect again about once a week.
