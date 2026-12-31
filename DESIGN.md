---
name: Purser
description: Cash books and automatic payment logging that look like Google Pay with an iOS feel - white pages, one near-white card, pastel discs, capsule buttons and little text.
colors:
  primary: "#0B57D0"
  on-primary: "#FFFFFF"
  primary-container: "#D3E3FD"
  on-primary-container: "#0842A0"
  background: "#FFFFFF"
  card: "#F8FAFD"
  field: "#F1F4F9"
  on-surface: "#1F1F1F"
  on-surface-variant: "#5F6368"
  outline-variant: "#DDE1E6"
  owe: "#C5221F"
  paid: "#137333"
  dark-primary: "#A8C7FA"
  dark-background: "#131314"
  dark-card: "#1E1F20"
  dark-on-surface: "#E3E3E3"
  dark-owe: "#F28B82"
  dark-paid: "#81C995"
  tint-blue: "#0B57D0"
  tint-teal: "#007B83"
  tint-yellow: "#9A6200"
  tint-pink: "#B80672"
  tint-purple: "#7627BB"
  tint-green: "#188038"
  tint-orange: "#B84A00"
  tint-grey: "#5F6368"
typography:
  amount-input: { fontFamily: "Google Sans", fontSize: "52px", fontWeight: 400, lineHeight: "60px", fontFeature: "tnum" }
  hero: { fontFamily: "Google Sans", fontSize: "40px", fontWeight: 400, lineHeight: "48px" }
  page-title: { fontFamily: "Google Sans", fontSize: "28px", fontWeight: 400, lineHeight: "36px" }
  sheet-title: { fontFamily: "Google Sans", fontSize: "22px", fontWeight: 400, lineHeight: "28px" }
  section: { fontFamily: "Google Sans", fontSize: "20px", fontWeight: 400, lineHeight: "28px" }
  row: { fontFamily: "Google Sans", fontSize: "16px", fontWeight: 500, lineHeight: "22px", fontFeature: "tnum" }
  body: { fontFamily: "Google Sans", fontSize: "14px", fontWeight: 400, lineHeight: "20px" }
rounded:
  field: "16px"
  card: "20px"
  sheet: "28px"
  full: "9999px"
spacing:
  page: "24px"
---

# Design System: Purser

The bar is Google Pay, Razorpay and CRED for restraint, and iOS for the feel. Light colours are measured from Google Pay's Play Store screenshots. Those show no dark theme, so dark is the palette Google's other apps use. The values live in `ui/theme/Colors.kt` and `ui/theme/Theme.kt`, and nowhere else; sizes here are dp and sp.

## Principles

1. **Colour has a job.** A book's own colour is on its disc and nowhere else. A category's colour is on its icon. Blue marks what can be tapped. Green is money in, red is what you owe, a negative balance or over budget. No gradients, large blocks of strong colour or decoration.
2. **One way to do a thing.** A book page has one + button. Cash In or Cash Out is chosen in the form.
3. **Say it once.** A row has a name, one short secondary line and an amount. Account numbers, times and references are on the entry's own page.
4. **One left edge.** Titles, cards, sheets, the keypad and buttons all start 24 from the side (`Gutter`), as on Google Pay's home.
5. **Same proportions on every phone.** Sizes were chosen on a screen 411 wide. Many phones are 360, where the same sizes look zoomed in, so the whole app draws up to 15% smaller there (`fitDensity`). The phone's own text size still applies on top.
6. **Settings are pages, not one list.** The first page only leads on, with each page's state beside its name; switches live inside.

## Icons and pictures

- **Weight:** Phosphor **Bold** for controls, because iOS toolbar symbols are semibold. Phosphor **Fill** for tabs and categories. Apple's own SF Symbols may only be used on Apple platforms.
- **Size:** 24 in top bars, 22 to 24 in rows.
- **Leading pictures are always circles.** In order: the shop's real logo, the category's icon on a pastel disc, or the person's first letter on one. Pastels and inks are Google's own pairs (such as `#FEEFC3` under `#7A4B00`), not a colour faded with transparency, which turns muddy. A book's letter is white on the book's solid colour, so a book never looks like a person.
- **Bank marks** have no background of their own. In a row's second line they are small and stand in for the account name; on their own they sit on a pale disc.
- **A category's icon and colour** follow its name until the user picks others. The pick is for every book.

## Surfaces

- **Liquid glass** is what controls are made of, after iOS 26. All of it is in `ui/kit/Glass.kt`:

  | Piece | Where | What it does |
  |---|---|---|
  | `glass()` | Tab bar, top buttons, main buttons, snackbar, sheets | The page behind is blurred, its colours lifted, and bent at the rim. Thin tint, lit edge. |
  | `Droplet` | The thumb of tabs, segmented controls and switches, while it moves | A clear lens that swells over the bar and bends the words under it. At rest it is the plain thumb. |
  | `press()` | Everything that can be tapped | Swells a few pixels and springs back. On glass and buttons, light spreads from the finger. |
  | `frost()` | Chips and pills in the page | A tint and a lit rim only, as there is nothing behind them to show. |

- **What is read is not glass.** Rows, cards and figures sit on solid ground. A sheet has more tint than a button.
- Blur needs Android 12 and the lens Android 13. Below that, glass is a nearly solid panel.
- **Rows sit straight on the page,** with no box and no dividers. The press shows as a rounded shape a little wider than the row. Space and headings do the grouping. The page is white (dark: `#131314`).
- **Cards** are only for a block of information: the balance, a chart, a note. Near-white with a hairline (dark: `#1E1F20`), radius 20. Never a card inside a card.
- **Balance card:** as in Google Pay's bank balance. A large regular-weight number with a small ₹ and small grey paise, the book's disc at the right, then In and Out in two equal cells ruled by hairlines (`StatGrid`). You owe and Budget are lines under a hairline that open the parties and the budget. The bar turns red only when over.
- The page fades out under the top bar. The large title shrinks into the bar on scroll.

- **Figures line up on a grid.** Two or more figures of the same rank share a `StatGrid`: equal cells, one left edge, hairlines between. They are never loose text at different indents.

## Components

- **Home:** the balance card with the total, spent and received this month and what you owe, then the books, then the five latest entries. The button adds an entry.
- **Picking many:** hold an entry, then tap others. The tab bar gives way to a glass bar with Category, Paid with, Move and Delete, each with Undo.
- **Menus and choices are bottom sheets,** never drop-downs. A sheet has a title, then rows with an icon each. Destructive rows are red and last.
- **Choosing a bank** works as in Google Pay: a search box that is ready to type in, popular banks, then all banks. Typing narrows the list; short forms such as SBI or KVB work. A bank without a logo gets a grey bank icon.
- **Fields** are filled, with the label inside and no outline.
- **Entry form:** the amount and a calculator keypad open first; the arrow moves on to category, then account. Each is a grid of tiles in the place of the keypad.
- **Said and done:** a word that acts in place, such as Copy, turns into what happened (a tick and Copied) for a moment.
- **Everything pressed is a capsule or a circle,** 52 high for main buttons. One filled blue per screen, at most one pale blue beside it. A button that is off is grey, not faded blue.
- **Remove and Delete** in a sheet are an outlined capsule with red text, never a red fill.
- **Filter chips** are outlined, and pale blue when on.
- **Keypad:** pale grey digits, pale blue operators and one blue key, like Google's calculator.
- **Switches** are green when on, as in iOS.
- **Undo, not confirm:** deleting an entry shows a snackbar with Undo. Only deletes that Undo cannot cover ask first.

## Type

Google Sans, the face Google Pay is set in, under the SIL Open Font License. Large text is regular weight; row names and amounts are medium. Amounts in rows use tabular figures so they line up. The large balance does not, because its commas would stand too far apart. The file is cut down to Latin, so other scripts use the phone's own fonts. Only one hero amount per screen.

## Money rules

- As in Google Pay, spends have no sign and money in is green with a +. Screen readers hear "Cash Out" or "Cash In" before the amount. The PDF report keeps − for Cash Out, because it is read without colour.
- Colour is never the only signal: a due always has "You owe" or "Owes you" next to it.
- Owe red and paid green never follow the wallpaper, even with "Wallpaper colours" on.
- A transfer between your own accounts is neutral: it is neither spent nor received.
- Below zero a due is "Owes you ₹X", never a minus.

## Accessibility

Touch targets of at least 48. Works at 1.3x font size. Every icon button has a label. Motion is off when the phone's animations are off.
