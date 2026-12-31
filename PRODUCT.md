# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

One person in India running the money side of a big household project: a house renovation or construction, a wedding, a shop fit-out. They note what was spent each day, often at the site or right after paying, and keep track of what they owe each thekedar, shop and vendor. They are not accountants. They already know cash book and khata apps (CashBook, Khatabook) and Google Pay.

## Product Purpose

Purser keeps one book per project. Each book is a cash book, like CashBook:

- note Cash In and Cash Out, with an optional party, category, payment mode, note and bill;
- mark Cash Out to a party as udhaar (taken, not paid yet);
- see what you owe each party in its own ledger.

Success means the user always knows three things for each book:

- how much the project has cost so far;
- how much they still owe, and to whom;
- how much of the budget is left.

They should never have to reconcile a notebook again.

## Positioning

Cash book apps track only money in and out. Khata apps track only parties. Purser joins them for one project: a CashBook-style list of money in and out, plus udhaar per party, so the cash balance and what you owe are both right.

A new book asks only for a name. Categories grow from use and budgets are set inside the book; nothing is tied to one kind of book.

## Operating Context

- Entries are made on a phone, often outdoors at a site, one-handed, right after a payment.
- Amounts are in rupees with Indian digit grouping (₹1,25,000).
- Payments are made by cash, UPI, card or bank transfer, and bills arrive as paper slips.
- Reports are shared on WhatsApp with family or the thekedar.

## Capabilities and Constraints

- **Storage:**
  - Data stays on the phone (Room).
  - Android's own backup covers it when it can be encrypted.
  - CSV export exists.
  - A backup file, and optional backup to the user's own Google Drive.
- **Meaning of entries:** these are fixed and must never be inverted.
  - Cash In = money received; the balance goes up.
  - Cash Out = money paid; the balance goes down. To a party, it lowers what you owe them.
  - Udhaar = taken from a party without paying; you owe more and the cash balance does not move.
  - Udhaar given = a party took from you without paying; they owe you and the cash balance does not move.
  - Due = udhaar taken + received − paid − udhaar given. Below zero, they owe you.
- **Cost rule:** cost = cash out + udhaar still owed, so paying udhaar never counts twice.
- **Features in scope:**
  - Reports and charts, with a shareable PDF.
  - Search and filters.
  - Payment mode (cash, UPI, card, bank), the account or card, and a bill photo on each entry.
  - Accounts and cards saved once and used in every book.
  - Automatic entries from bank SMS and payment notifications, read on the phone only (docs/auto-log.md).
  - A budget per book or month, and per category.
  - Entries that repeat, transfers between accounts, and an app lock.
  - One payment split between people and categories.
  - The balance of each account, corrected by the bank's own SMS.
  - A reminder to a party on WhatsApp, which the user sends.
  - Many entries changed at once.
  - A home-screen widget, launcher shortcuts and a daily reminder.
- **Not in scope yet:**
  - Sharing a book with another person.
  - Members and roles.

## Brand Commitments

- **Name:** Purser: the officer who keeps a ship's money and accounts.
- **Look:** an iOS feel on Android, with the restraint of Google Pay, Razorpay and CRED: liquid glass for controls, solid ground for figures, flat colour with a job, real shop and bank logos, little text. See DESIGN.md.
- **Colour:** Purser's own blue, and a colour per book. "Wallpaper colours" is an option, off by default.
- **Red and green:** both stay fixed so they always mean the same thing.
  - Red means Cash Out, what you owe, or over budget.
  - Green means Cash In or what others owe you.
  - Udhaar is neutral, because no cash moved.

## Evidence on Hand

- The first use is a real house renovation: day rates, small site expenses and payments to a thekedar.
- There are no testimonials, users or metrics. None should be invented.

## Product Principles

1. Correct money first: every total must reconcile with the entries that make it.
2. One-handed and fast: the amount comes first, sensible defaults, and the next entry is one tap away.
3. Words over jargon: "You owe ₹X", "Owes you ₹X" and "Udhaar", never accounting terms.
4. Familiar over clever: patterns a Google Pay or iPhone user already knows.

## Accessibility & Inclusion

- Touch targets are at least 48 dp.
- Layouts work at 1.3× font scale.
- Colour is never the only signal: Cash In has a + sign, and every amount says Cash In or Cash Out to a screen reader.
- Every icon-only control has a content description.
