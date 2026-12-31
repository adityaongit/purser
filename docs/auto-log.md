# Auto-log: entries from bank messages

Purser can read new bank SMS and payment notifications and write the entry itself: amount, date, time, UPI or card, which account or card, who was paid, and the reference number. The original message is kept with the entry as proof.

It is off until switched on in **Settings > Auto-log payments**. There are two ways in, and either is enough:

- **Bank SMS** (the main one): Android hands each new SMS to Purser, whole and at once.
- **UPI and bank apps:** notification access, for payments the bank sends no SMS about.

## Flow

```mermaid
flowchart TD
  S[New SMS] --> B{Is the sender a bank ID?}
  N[Notification] --> A{From the SMS app?}
  A -->|yes| B
  A -->|no| U{A UPI app or bank app?}
  U -->|no| X[Dropped: not saved, not logged]
  B -->|no, a phone number or a person's name| X
  B -->|yes| C[parsePayment]
  U -->|yes| C
  C -->|OTP, request, failure, reminder, offer, foreign currency| X
  C -->|finished payment| K[Account: use the saved account it matches]
  K --> D{Same payment already read?}
  D -->|same message| X
  D -->|other sender, such as SMS plus UPI app| M[Fill in what the first did not know]
  D -->|no| Y{A repeating entry due about now?}
  Y -->|yes| V[Confirms that entry]
  Y -->|no| W{Which book?}
  W -->|payee is a party in exactly one book| P[That book, and lowers what you owe them]
  W -->|anyone else| R[The account's own book, else the default one. Category: last used for this shop, else guessed from its name]
  P --> T[Notification: what was logged, and where]
  R --> T
```

## Who counts as a bank

- An SMS header such as `VM-HDFCBK`. Any header is accepted, not only the banks the app knows, so a small bank works too. Telecom operators give headers to registered businesses only.
- In a notification from the SMS app, also the exact name of a known bank. "HDFC Bank Support" is not one, because anyone can call themselves that in a chat.
- Never a phone number.
- From UPI and bank apps, only their own notices. A chat message in a UPI app is left out: anyone can write that they have paid.

## Which book

**Log to** on the Auto-log page has a default book and, under it, each saved account. An account can have a book of its own, in any business: with one bank account for the shop and one for home, each fills its own business.

For each payment (`bookFor` in `PaymentParser.kt`):

1. It starts with the account's own book, or the default one when it has none.
2. If the person paid is a party in exactly one other book, it goes there. Money of an account with its own book stays in that book's business.
3. If several books have that person, step 1 decides.

An entry in the wrong book can be moved from its page.

## Which account

Accounts saved in **Settings > Accounts and cards** are matched by their last digits and bank (`savedAccount` in `PaymentParser.kt`). Some banks send three digits and some four; both match. A message that names only the bank means the one account saved with that bank. When none or several fit, the entry keeps the name from the message, and it is listed under "Found in your entries" to save later.

When the message says what is left in that account ("Avl bal", "Available limit" for a card is not one), and the account has a balance in Purser, the balance is set to it.

## The message, later

An entry's page shows the message it came from. **Copy** copies it. **Open** goes to that bank's chat in Google Messages. It is there only when Google Messages is the phone's SMS app and the message came as an SMS; Google Messages opens a chat, not one message in it.

| Code | Job |
|---|---|
| `data/AutoLog.kt` | `SmsReceiver` and `PaymentListener` (what Android calls), which apps count, duplicates, saving |
| `data/PaymentParser.kt` | Text to payment, the book and the account, with no Android code; covered by `PaymentParserTest` |
| `Notify.kt` | "Payment logged" notification |
| `ui/settings/AutoLogScreen.kt` | Switch, access, book choice, recent payments |
| `ui/kit/Logos.kt` | Shop and bank logo by word match, from the list in `scripts/shops.txt`; covered by `LogosTest` |

## Privacy

- The SMS permission is `RECEIVE_SMS` only: Purser sees new messages as they arrive and cannot open the inbox or send. Android words its question as "send and view SMS messages" because it asks for the whole SMS group at once.
- Android's notification access covers every app. Purser looks only at the SMS app and the payment and bank apps listed in `AutoLog.kt`, and drops everything else at once.
- Only finished payments are saved, in the app's own database. They are part of backups, including a Drive backup if you turn that on.
- `AutoLog.kt` and the parser make no network calls. Logos ship inside the app, so no server learns where you spend.

## Setting up a phone

1. Settings > Auto-log payments: switch it on and choose the book.
2. Tap **Bank SMS** and allow it.
3. If Android refuses (Android 13 and later, for an app not installed from a store): open app info, tap ⋮, choose **Allow restricted settings**, then allow SMS under Permissions.
4. Optional: tap **UPI and bank apps** and allow notification access.
5. Save your accounts in **Settings > Accounts and cards**.

### Without the SMS permission

Android 15 replaces the text of notifications that look like they hold a one-time code before other apps can read them. Bank messages with long numbers can be caught by this. In an emulator test (API 35) 3 of 5 payments were missing with the setting on, and all 5 were read with it off. SMS read directly are not affected.

To rely on notifications alone, turn off **Enhanced notifications** in Android's notification settings, or keep it on and run this from a computer:

```sh
adb shell cmd appops set dev.adityaongit.expenses RECEIVE_SENSITIVE_NOTIFICATIONS allow
```

Then turn notification access for Purser off and on again. The command alone is not enough.

### Google Play

Google Play limits the SMS permissions to a few kinds of app and asks for a declaration. Check its current policy before publishing there. Installing the APK yourself is not affected.

## Not logged, on purpose

OTPs, payment requests, failed or declined payments, bill reminders, offers, a card saying that its bill was paid (the bank's own message about it becomes a transfer) and foreign-currency spends.

## Testing

An SMS from a bank, on an emulator:

```sh
adb emu sms send VM-HDFCBK "Sent Rs.349.00 From HDFC Bank A/C *1234 To SWIGGY On 31/12/26 Ref 636512345678"
```

A debug build also accepts notifications posted from adb, treated as SMS:

```sh
adb shell "cmd notification post -S messaging --conversation 'VM-HDFCBK' --message 'VM-HDFCBK:Sent Rs.349.00 From HDFC Bank A/C *1234 To SWIGGY On 31/12/26 Ref 636512345678' t1 'x'"
```

Use a new reference number each time, or it counts as the same payment. If nothing is logged on Android 15 or later, the text was probably hidden (see above): "debited from A/c ... UPI Ref 6001..." is, for example.

To support a new message format, add the message (with the numbers changed) to `PaymentParserTest` first.
