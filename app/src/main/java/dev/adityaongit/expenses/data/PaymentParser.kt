package dev.adityaongit.expenses.data

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatterBuilder
import java.util.Locale
import kotlin.math.abs

// Reads a bank SMS or a UPI app's notification into a payment. Pure Kotlin, no Android:
// covered by PaymentParserTest. One set of rules for every bank, not a parser per bank, so a
// bank that is not in the list still works and only loses its name.

/** A payment as a message describes it. */
data class Payment(
    val kind: Kind,
    val amount: Long,
    val mode: PayMode,
    /** "HDFC Bank ··1234" or "SBI Credit Card ··5678"; null when the message names none. */
    val account: String?,
    val ref: String?,
    /** The shop or person, as the message has it. Blank when it has none. */
    val who: String,
    val upiId: String?,
    val date: String,
    val time: String,
    /**
     * For a [Kind.MOVE]: where it went, "Credit Card" with the bank's name if the message has one.
     */
    val to: String? = null,
    /** What the bank says is left in the account. Null when it doesn't. */
    val balance: Long? = null,
)

/** Who a cash withdrawal is with. */
const val ATM = "ATM withdrawal"

/** Only UPI and IMPS have references of 12 digits. */
fun isUpiRef(ref: String): Boolean = ref.length == 12 && ref.all(Char::isDigit)

private class Bank(val label: String, sender: String, name: String) {
    /** Matches the code in an SMS header, like HDFCBK in VM-HDFCBK-S. */
    val sender = Regex(sender, RegexOption.IGNORE_CASE)
    val name = Regex("\\b(?:$name)\\b", RegexOption.IGNORE_CASE)
}

// First match wins, so "South Indian Bank" is before "Indian Bank".
private val Banks =
    listOf(
        Bank("SBI", "SBI|SBYONO", "SBI|State Bank of India"),
        Bank("HDFC Bank", "HDFC", "HDFC Bank|HDFCBank"),
        Bank("ICICI Bank", "ICICI", "ICICI Bank|ICICI"),
        Bank("Axis Bank", "AXIS", "Axis Bank"),
        Bank("Kotak", "KOTAK", "Kotak"),
        Bank("PNB", "PNB", "PNB|Punjab National Bank"),
        // BOB only in capitals: Bob is a person.
        Bank("Bank of Baroda", "BOB", "Bank of Baroda|BOBCARD|(?-i:BOB)"),
        Bank("Canara Bank", "CANBNK|CANARA", "Canara ?Bank"),
        Bank("Union Bank", "UNIONB|UBOI", "Union Bank(?: of India)?"),
        Bank("IDFC FIRST", "IDFC", "IDFC FIRST(?: Bank)?"),
        Bank("IndusInd", "INDUS", "IndusInd"),
        Bank("Yes Bank", "YESB", "Yes Bank"),
        Bank("Federal Bank", "FEDB|FEDFIB|FEDSCP", "Federal Bank"),
        Bank("AU Bank", "AUBANK|AUBSMS", "AU (?:Small Finance )?Bank|AU A/c"),
        Bank("RBL Bank", "RBL", "RBL Bank"),
        Bank("IDBI Bank", "IDBI", "IDBI Bank"),
        Bank("South Indian Bank", "SIBSMS|SIBLTD", "South Indian Bank"),
        Bank("Indian Bank", "INDBNK|INDBK", "Indian Bank"),
        Bank("Central Bank", "CENTBK|CBOI", "Central Bank of India|CBoI"),
        Bank("Bank of India", "BOIIND|BOISMS", "Bank of India|BOI"),
        Bank("Indian Overseas", "IOBCHN|IOBSMS", "Indian Overseas Bank|IOB"),
        Bank("Bandhan Bank", "BANDHN|BDNSMS", "Bandhan Bank"),
        Bank("Karnataka Bank", "KBLBNK|KARBNK", "Karnataka Bank"),
        Bank("HSBC", "HSBC", "HSBC"),
        Bank("StanChart", "SCBANK|STANCH", "Standard Chartered|StanChart"),
        Bank("Amex", "AMEX", "American Express|AMEX"),
        Bank("DBS", "DBSBNK", "DBS|digibank"),
        Bank("OneCard", "ONECRD|ONECARD", "OneCard"),
    )

private fun rx(p: String) = Regex(p, RegexOption.IGNORE_CASE)

/**
 * A bank's SMS header: VM-HDFCBK, JD-SBIUPI-S. Never a phone number, which anyone can send from.
 */
private val Header = Regex("^[A-Za-z]{2}-[A-Za-z0-9]{3,11}(?:-[A-Za-z])?$")

/** Whether [sender] is an SMS header, which finds the chat, and not a name an app shows for it. */
fun isHeader(sender: String): Boolean = Header.matches(sender.trim())

/**
 * Whether a message from [sender] can be a bank's: a header, or the name of a known bank and
 * nothing else, as an SMS app may show it. Anyone can call themselves "HDFC Bank Support" in a
 * chat.
 */
fun isBankSender(sender: String): Boolean {
    val s = sender.trim()
    return isHeader(s) || Banks.any { it.name.matches(s) }
}

/** The bank's name for an SMS header or title, or null. */
fun bankName(sender: String): String? =
    Banks.find { it.sender.containsMatchIn(sender.replace(" ", "")) }?.label

private const val AMOUNT = "([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"

private val Rupees = rx("(?:\\brs[.:]?|\\binr\\.?|₹)\\s*$AMOUNT")

/** SBI's UPI message has no currency: "debited by 250.0 on date". */
private val BareRupees = rx("\\b(?:debited|credited) (?:by|for|with) $AMOUNT\\b")

private val BeforeBalance =
    rx("(?:bal|balance|limit|lmt|avl|avbl|available|outstanding)[^0-9]{0,14}$")

/** "Avl Bal Rs.5000.27", "Bal INR 9000.00". Never a card's limit, and never one overdrawn. */
private val Left =
    rx(
        "(?<!min )(?<!minimum )\\bbal(?:ance)?\\b(?: is| of|:|-|\\.)* ?(?:rs[.:]?|inr\\.?|₹)\\s*$AMOUNT\\b(?![0-9.]* ?(?:dr|od)\\b)"
    )

/** Messages that name an amount but no money has moved. */
private val NotYet =
    rx(
        "\\b(?:otp|one[- ]time password|verification code|requested|requesting|request (?:of|for|from)|collect request|" +
            "will be|to be debited|would be|shall be|is due|due (?:on|by|date|of)|overdue|(?:total|min|minimum)(?: amt| amount)? due|" +
            "reminder|scheduled|pre-?approved|eligible|apply now|get (?:up ?to|flat|cr|rs|₹|[0-9])|offer valid|t&c|" +
            "for processing|refund initiated|mandate|auto ?pay (?:is |facility |has )|convert rs|smartemi|statement)\\b|\\bwin\\b"
    )

private val Failed =
    rx(
        "\\b(?:declined|failed|unsuccessful|not (?:been )?(?:processed|completed)|could not|insufficient)\\b"
    )

private val GaveBack = rx("\\b(?:refund(?:ed)?|revers(?:ed|al)|cashback)\\b")

private val In =
    rx(
        "\\b(?:paid you|sent you|(?:sent|paid|transferred) to your|credited|received|refunded|refund of|deposited|reversed|credit (?:of )?(?:inr|rs|₹)|added to your)\\b|\\bcr\\.?(?= )"
    )

private val Out =
    rx(
        "\\b(?:debited|spent|sent|paid|withdrawn|deducted|charged|purchase|transferred|transfer of|debit (?:of )?(?:inr|rs|₹)|transaction of|payment of|payment successful)\\b|\\bdr\\.?(?= )"
    )

private val Received = rx("\\breceived\\b")

/** The advice after the facts, full of phone numbers and the word "UPI". */
private val Tail =
    rx(
        "(?:not (?:you|u)\\b|not done|if not |if this|to (?:report|dispute|block)|dispute|helpline|\\bsms block|\\bcall [0-9]|fwd sms|https?:).*$"
    )

private val CreditCard =
    rx(
        "credit ?card|bobcard|onecard|\\brupay card|(?:avl|avbl|available)\\.? (?:credit )?(?:lmt|limit)|sms (?:blkcc|block ?p?cc)"
    )

private val DebitCard = rx("debit ?card")

/**
 * A bank telling that a card's bill was paid from an account: the money is still yours to have
 * spent before.
 */
private val CardBill =
    rx(
        "\\b(?:towards|to|for|against)\\b[^.;]{0,40}\\b(?:credit ?card|cc)\\b|\\bcredit ?card (?:bill|payment|dues|repayment)|\\bcc (?:bill|payment)\\b"
    )

private val AtAtm = rx("\\batm\\b|withdrawn")

private val Upi = rx("\\bupi|\\bvpa\\b")

private val OtherTransfer = rx("\\b(?:imps|neft|rtgs)\\b")

private val PaytmWallet = rx("paytm wallet")

private val AmazonPay = rx("apay|amazon pay")

private val Stored = rx("balance|wallet")

private const val MASKED = "((?:[x*.]+ ?)?[0-9]*[x*]*[0-9]{3,})\\b"

private val CardNo = rx("card\\s*(?:no\\.?|number|ending(?: with| in)?|:)?\\s*$MASKED")

private val AccountNo =
    rx("(?:\\ba/?c|\\bacct|\\baccount)\\.?\\s*(?:no\\.?|number|ending(?: with| in)?|:)?\\s*$MASKED")

private val BareMask = rx("\\b(x{2,}[0-9]{3,})\\b")

private val Ref =
    rx(
        "(?:upi|ref|reference|refno|rrn|utr|imps|neft|rtgs|txn|transaction)[^a-z0-9]{0,4}" +
            "(?:(?:transaction|txn|ref|reference|refno|no|id|number|is|p2[a-z]|utr)[^a-z0-9]{0,4}){0,4}((?=[a-z]*[0-9]{4})[a-z0-9]{6,25})\\b(?!@)"
    )

private const val STOP =
    "(?=\\s+on\\s+(?:date\\s+)?[0-9]|\\s+(?:on\\s+(?:your\\s+)?[\\w ]{0,24}(?:card|bank)|via|thru|through|using|ref|refno|upi|rrn|utr|dt|has|is|was|from|avl|avbl|in your)\\b|\\s*[;(\\[]|,|(?<!\\b[a-z])\\.\\s|\\.?$|\\s+-|/upi|\\s+[0-9]{1,2}[-/])"

private val WhoOut =
    listOf(
        rx(";\\s*([^;.]+?) credited"),
        rx("(?:upi|imps|neft|inb)/(?:p2[a-z]/)?[a-z0-9]+/([^/.]+?)(?=/|\\.|\\s+(?:avl|not)|$)"),
        rx("@upi_(.+?)(?=\\s+[0-9]|$)"),
        rx("\\bon [0-9]{1,2}[-/ ][a-z0-9]{2,3}[-/ ][0-9]{2,4} (?:on|at) (.+?)(?=\\.|\\s+avl|$)"),
        rx(
            "\\b(?:to|towards|at)[:\\s]+(?:vpa\\s+)?(?!your\\b|a/?c\\b|account\\b|the\\b)(.+?)$STOP"
        ),
        rx("[0-9]{2}:[0-9]{2}(?::[0-9]{2})?(?: ist)? ([^0-9].+?)(?=\\s+(?:avl|avbl|available))"),
    )

private val WhoIn =
    listOf(
        rx("^(?:.*?[.:!] )?(.+?) (?:has )?(?:paid|sent) you"),
        rx(
            "\\b(?:from|by)[:\\s]+(?:vpa\\s+)?(?!your\\b|an?\\b|a/?c\\b|account\\b|rs\\b|inr\\b|₹)(.+?)$STOP"
        ),
        rx("(?:upi|imps|neft)/(?:p2[a-z]/)?[a-z0-9]+/([^/.]+?)(?=/|\\.|\\s+(?:avl|not)|$)"),
    )

private val UpiId = rx("\\b([a-z0-9._-]{2,}@[a-z]{2,})\\b(?!\\.)")

private val DateText =
    rx(
        "\\b([0-9]{1,2}[-/][0-9]{1,2}[-/](?:[0-9]{4}|[0-9]{2})|[0-9]{4}-[0-9]{2}-[0-9]{2}|[0-9]{1,2}[- ]?[a-z]{3}[- ]?(?:[0-9]{4}|[0-9]{2}))(?![0-9])"
    )

private val TimeText = rx("(?<!-)\\b([0-9]{1,2}):([0-9]{2})(?::[0-9]{2})?(?:\\s*([ap])\\.?m)?\\b")

private val DateFormats =
    listOf("d/M/yyyy", "d/M/yy", "yyyy/M/d", "d/MMM/yyyy", "d/MMM/yy", "dMMMyyyy", "dMMMyy").map {
        DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern(it)
            .toFormatter(Locale.ENGLISH)
    }

/**
 * The payment in [text], or null when it is not one: a code, a request, a reminder, an offer, a
 * failed payment, or a card saying its bill was paid. The bank's own message about paying that bill
 * is a [Kind.MOVE], as the card's spends are logged already. [at] is when the message came; the
 * date and time in it win when they are close to that. [upiApp] marks a UPI app's own notification,
 * which rarely says "UPI".
 */
fun parsePayment(sender: String, text: String, at: Long, upiApp: Boolean = false): Payment? {
    val whole = text.replace(Regex("\\s+"), " ").trim()
    val t = whole.replace(Tail, "").trim()
    if (NotYet in t) return null
    val gaveBack = GaveBack in t
    if (Failed in t && !gaveBack) return null
    val amount = amountIn(t) ?: return null
    val way = wayOf(t, gaveBack) ?: return null

    // Paid from an account that has a number, so not a purchase made with the card itself.
    val bill = way == Kind.OUT && CardBill in t && AccountNo in t
    val kind = if (bill) Kind.MOVE else way
    val creditCard = !bill && CreditCard in whole
    // A card's bill being paid: "Payment of Rs 500 received for your card".
    if (creditCard && !gaveBack && (kind == Kind.IN || Received in t)) return null

    val bank = bankName(sender) ?: bankIn(t)
    val wallet = walletIn(t)
    val upiId = UpiId.find(t)?.groupValues?.get(1)
    val ref = Ref.find(t)?.groupValues?.get(1)?.uppercase()
    val atm = kind == Kind.OUT && AtAtm in t
    val byUpi =
        upiApp ||
            wallet != null ||
            upiId != null ||
            Upi in t ||
            // HDFC never says UPI. IMPS has 12-digit numbers too, but is always named.
            ref != null && isUpiRef(ref) && OtherTransfer !in t
    val posted = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())
    return Payment(
        kind = kind,
        amount = amount,
        mode =
            when {
                creditCard -> PayMode.CARD
                atm -> PayMode.BANK
                DebitCard in t && !bill -> PayMode.CARD
                byUpi -> PayMode.UPI
                else -> PayMode.BANK
            },
        account = wallet ?: accountIn(t, bank, creditCard),
        ref = ref,
        who =
            when {
                atm -> ATM
                bill -> ""
                else -> whoIn(t, kind)
            },
        upiId = upiId,
        date = dateIn(t, posted.toLocalDate()).toString(),
        time = (timeIn(t) ?: posted.toLocalTime()).toString().take(5),
        to =
            if (bill) join(CardBill.find(t)?.let { bankIn(it.value) } ?: bank, "Credit Card")
            else null,
        balance = Left.find(t)?.let { parseMoney(it.groupValues[1]) },
    )
}

private operator fun String.contains(pattern: Regex) = pattern.containsMatchIn(this)

private fun join(vararg parts: String?) = parts.filterNotNull().joinToString(" ")

/** The first amount that is not a balance or a limit. */
private fun amountIn(t: String): Long? =
    (Rupees.findAll(t).firstOrNull { BeforeBalance !in t.substring(0, it.range.first) }
            ?: BareRupees.find(t))
        ?.let { parseMoney(it.groupValues[1]) }
        ?.takeIf { it > 0 }

/** In or out, by what is said first, or null when the message says neither. */
private fun wayOf(t: String, gaveBack: Boolean): Kind? {
    val firstIn = In.find(t)?.range?.first
    val firstOut = Out.find(t)?.range?.first
    return when {
        firstIn == null && firstOut == null -> null
        // "₹50 cashback sent to your account", "refund ... credited": in, whatever comes first.
        gaveBack || firstOut == null -> Kind.IN
        firstIn == null -> Kind.OUT
        else -> if (firstIn <= firstOut) Kind.IN else Kind.OUT
    }
}

private fun bankIn(t: String): String? = Banks.find { it.name in t }?.label

private fun walletIn(t: String): String? =
    when {
        PaytmWallet in t -> "Paytm Wallet"
        AmazonPay in t && Stored in t -> "Amazon Pay"
        else -> null
    }

/** "HDFC Bank ··1234", or as much of it as the message tells. */
private fun accountIn(t: String, bank: String?, creditCard: Boolean): String? {
    fun last4(number: Regex) =
        number.find(t)?.groupValues?.get(1)?.takeLastWhile(Char::isDigit)?.takeLast(4)
    val number =
        if (creditCard) last4(CardNo) else last4(AccountNo) ?: last4(CardNo) ?: last4(BareMask)
    val name = join(bank, "Credit Card".takeIf { creditCard && bank != "OneCard" })
    return join(
            name.ifEmpty { if (number != null) "Account" else null },
            number?.let { "··$it" },
        )
        .ifEmpty { null }
}

private fun whoIn(t: String, kind: Kind): String =
    (if (kind == Kind.IN) WhoIn else WhoOut)
        .firstNotNullOfOrNull { r ->
            r.find(t)?.groupValues?.get(1)?.let(::cleanName)?.ifEmpty { null }
        }
        .orEmpty()

/** The date in the message when it is in the week up to [today], or [today]. */
private fun dateIn(t: String, today: LocalDate): LocalDate =
    DateText.find(t)?.groupValues?.get(1)?.let(::readDate)?.takeIf {
        it in today.minusDays(7)..today
    } ?: today

private fun timeIn(t: String): LocalTime? {
    val (h, min, half) = TimeText.find(t)?.destructured ?: return null
    val hour =
        when (half.lowercase()) {
            "" -> h.toInt()
            "p" -> h.toInt() % 12 + 12
            else -> h.toInt() % 12
        }
    return if (hour < 24 && min.toInt() < 60) LocalTime.of(hour, min.toInt()) else null
}

private fun readDate(s: String): LocalDate? {
    val d = s.replace('-', '/').replace(' ', '/')
    return DateFormats.firstNotNullOfOrNull { f ->
        runCatching { LocalDate.parse(d, f) }.getOrNull()
    }
}

/** "GOSSIP CAFE" as "Gossip Cafe", "UPI-6389-CORN" as "Corn", "ravi.kumar@ybl" as "Ravi Kumar". */
private fun cleanName(raw: String): String {
    var n =
        raw.trim()
            .replace(rx("^upi[-_/][0-9]*[-_/]?"), "")
            .trim(' ', '.', '_', '-', ',', ':', '*')
            .replace(rx("(?<=amazon) pay(?: in)?(?: e ?commerce)?$"), "")
    if ('@' in n) {
        val local = n.substringBefore('@')
        // Only a readable handle becomes a name; phone numbers and QR ids stay as the full UPI ID.
        if (!local.any { it.isDigit() } && local.length > 2) n = local.replace(Regex("[._-]+"), " ")
        else return n
    }
    if (n.none { it.isLetter() } || n.length > 60) return ""
    return if (n == n.uppercase() || n == n.lowercase())
        n.lowercase()
            .split(' ')
            .filter { it.isNotEmpty() }
            .joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
    else n
}

/** What goes in the entry's note: what happened, then the numbers that prove it. */
fun Payment.narration(): String =
    listOfNotNull(
            when {
                kind == Kind.MOVE -> "Card bill"
                who == ATM -> who
                who.isEmpty() -> if (kind == Kind.IN) "Money received" else "Payment"
                kind == Kind.IN -> "Received from $who"
                else -> "Paid to $who"
            },
            ref?.let {
                "${if (mode == PayMode.UPI || isUpiRef(it)) "UPI Ref" else "Ref"} $it"
            },
            upiId?.let { "UPI ID $it" },
        )
        .joinToString("\n")

/**
 * The book a payment to [who] goes to. An account's [own] book comes before the [usual] one. The
 * one book that has them as a party comes before both, so the caterer's payment lands in the
 * wedding; but money of an account with its own book stays in that business.
 */
fun bookFor(who: String, parties: List<Party>, books: List<Book>, own: Book?, usual: Book): Book {
    val start = own ?: usual
    val known =
        parties
            .filter { who.isNotBlank() && it.name.trim().equals(who.trim(), ignoreCase = true) }
            .map { it.bookId }
    val fits = books.filter { it.id in known && (own == null || it.businessId == own.businessId) }
    return if (start in fits) start else fits.singleOrNull() ?: start
}

private fun digitsOf(account: String) = account.substringAfter("··", "").filter { it.isDigit() }

private fun bankOf(account: String) = Banks.find { it.name.containsMatchIn(account) }?.label

private fun isCard(account: String) = "card" in account.lowercase()

/**
 * Whether two names are one account: the same last digits (some banks send three, some four), and
 * not two different banks.
 */
fun sameAccount(a: String, b: String): Boolean {
    val x = digitsOf(a)
    val y = digitsOf(b)
    if (minOf(x.length, y.length) < 3 || !(x.endsWith(y) || y.endsWith(x))) return false
    val bank = bankOf(a)
    val other = bankOf(b)
    return bank == null || other == null || bank == other
}

/**
 * The one of the user's [saved] accounts that a message means by [told], or null when none or
 * several fit. A message that names only the bank means the only account saved with that bank.
 */
fun savedAccount(told: String?, saved: List<String>): String? {
    if (told == null) return null
    saved
        .find { it.equals(told, ignoreCase = true) }
        ?.let {
            return it
        }
    if (digitsOf(told).isNotEmpty()) return saved.filter { sameAccount(told, it) }.singleOrNull()
    val bank = bankOf(told) ?: return null
    return saved.filter { bankOf(it) == bank && isCard(it) == isCard(told) }.singleOrNull()
}

private const val MINUTES = 60_000L

/** How far apart the bank's SMS and the UPI app's notification for one payment can come. */
const val SAME_PAYMENT_WINDOW = 10 * MINUTES

/**
 * Whether [new] is the payment [old] already logged, told by another sender: the bank's SMS and the
 * UPI app both report it. The bank's 12-digit UPI number settles it when both have one. Without
 * that, only messages from different senders close together match, so two real ₹10 teas from one
 * app stay two.
 */
fun samePayment(old: Capture, new: Payment, source: String, at: Long): Boolean {
    if (old.kind != new.kind || old.amount != new.amount) return false
    fun rrn(s: String?) = s?.takeIf(::isUpiRef)
    val a = rrn(old.ref)
    val b = rrn(new.ref)
    if (a != null && b != null) return a == b
    if (old.account != null && new.account != null && old.account != new.account) return false
    return old.source != source && abs(old.at - at) <= SAME_PAYMENT_WINDOW
}
