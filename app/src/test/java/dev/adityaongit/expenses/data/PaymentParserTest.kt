package dev.adityaongit.expenses.data

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Message shapes the banks and UPI apps send, with made-up names and numbers. */
class PaymentParserTest {
    private val at =
        LocalDateTime.of(2026, 12, 12, 14, 5)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

    private fun check(
        sender: String,
        text: String,
        kind: Kind,
        rupees: String,
        mode: PayMode,
        account: String?,
        who: String,
        ref: String? = null,
        time: String = "14:05",
        date: String = "2026-12-12",
        upiApp: Boolean = false,
    ) {
        val p = parsePayment(sender, text, at, upiApp) ?: throw AssertionError("Not read: $text")
        assertEquals(
            text,
            listOf(kind, parseMoney(rupees), mode, account, who, ref, date, time),
            listOf(p.kind, p.amount, p.mode, p.account, p.who, p.ref, p.date, p.time),
        )
    }

    @Test
    fun `UPI paid from a bank account`() {
        check(
            "VM-HDFCBK-S",
            "Sent Rs.450.00\nFrom HDFC Bank A/C *1234\nTo GOSSIP CAFE\nOn 12/12/26\nRef 567890567890\nNot You?\nCall 18005550000/SMS BLOCK UPI to 7305550000",
            Kind.OUT,
            "450",
            PayMode.UPI,
            "HDFC Bank ··1234",
            "Gossip Cafe",
            "567890567890",
        )
        check(
            "JD-SBIUPI-S",
            "Dear UPI user A/C X4321 debited by 250.0 on date 12Dec26 trf to SWIGGY Refno 634500001111. If not u? call 1800000000. -SBI",
            Kind.OUT,
            "250",
            PayMode.UPI,
            "SBI ··4321",
            "Swiggy",
            "634500001111",
        )
        check(
            "AX-ICICIT-S",
            "ICICI Bank Acct XX123 debited for Rs 1,240.50 on 12-Dec-26; RAPIDO credited. UPI:634500002222. Call 18000000 for dispute. SMS BLOCK 123 to 9200000000.",
            Kind.OUT,
            "1240.50",
            PayMode.UPI,
            "ICICI Bank ··123",
            "Rapido",
            "634500002222",
        )
        check(
            "AD-AXISBK-S",
            "INR 90.00 debited\nA/c no. XX5678\n12-12-26, 10:15:00\nUPI/P2M/634500003333/CHAI POINT\nNot you? SMS BLOCKUPI Cust ID to 919900000000\nAxis Bank",
            Kind.OUT,
            "90",
            PayMode.UPI,
            "Axis Bank ··5678",
            "Chai Point",
            "634500003333",
            time = "10:15",
        )
        check(
            "VK-KOTAKB-S",
            "Sent Rs.10.00 from Kotak Bank AC X9722 to ravi.kumar@okaxis on 12-12-26.UPI Ref 634500004444. Not you, https://kotak.example/Fraud",
            Kind.OUT,
            "10",
            PayMode.UPI,
            "Kotak ··9722",
            "Ravi Kumar",
            "634500004444",
        )
        check(
            "BP-PNBSMS-S",
            "A/c X0011 debited INR 125.00 Dt 12-12-26 12:00:00 to Zepto thru UPI:634500005555.Bal INR 9000.00-PNB",
            Kind.OUT,
            "125",
            PayMode.UPI,
            "PNB ··0011",
            "Zepto",
            "634500005555",
            time = "12:00",
        )
        check(
            "VM-IDFCFB-S",
            "Your A/c XX4614 debited by Rs. 1,172.06 on 12/12/26; REDBUS credited. RRN 634500006666. Available balance Rs. 9,134.15. Team IDFC FIRST Bank",
            Kind.OUT,
            "1172.06",
            PayMode.UPI,
            "IDFC FIRST ··4614",
            "Redbus",
            "634500006666",
        )
        check(
            "CP-CANBNK-S",
            "Dear Customer, Acct XX123 Dr. INR 80.00 on 12/12/2026 to M. K. STORES; UPI: 634500007777; Bal INR 3,669.50. Not you? SMS BLOCKUPI to 9000000000-CanaraBank",
            Kind.OUT,
            "80",
            PayMode.UPI,
            "Canara Bank ··123",
            "M. K. Stores",
            "634500007777",
        )
        // A phone number or a QR id is not a name, so the whole UPI ID stays.
        check(
            "VK-KOTAKB-S",
            "Sent Rs.51.00 from Kotak Bank AC X9999 to 9876500000@paytm on 12-12-26.UPI Ref 634500008888. Not you, x",
            Kind.OUT,
            "51",
            PayMode.UPI,
            "Kotak ··9999",
            "9876500000@paytm",
            "634500008888",
        )
    }

    @Test
    fun `card spends name the card`() {
        check(
            "JD-ICICIB",
            "INR 1,299.00 spent using ICICI Bank Card XX7001 on 12-Dec-26 on AMAZON PAY IN E COMMERCE. Avl Limit: INR 1,18,000.00. If not you, call 1800 2662",
            Kind.OUT,
            "1299",
            PayMode.CARD,
            "ICICI Bank Credit Card ··7001",
            "Amazon",
        )
        check(
            "VM-SBICRD-S",
            "Rs.1,234.00 spent on your SBI Credit Card ending 8899 at AMAZON on 12/12/26. Trxn. not done by you? Report at https://sbicard.example",
            Kind.OUT,
            "1234",
            PayMode.CARD,
            "SBI Credit Card ··8899",
            "Amazon",
        )
        check(
            "AX-ICICIT-S",
            "INR 899.00 spent using ICICI Bank Card XX7001 on 12-Dec-26 on NETFLIX. Avl Limit: INR 1,20,000.00. If not you, call 18000000/SMS BLOCK 7001 to 9200000000",
            Kind.OUT,
            "899",
            PayMode.CARD,
            "ICICI Bank Credit Card ··7001",
            "Netflix",
        )
        check(
            "VM-HDFCBK-S",
            "Spent Rs.572.25 On HDFC Bank Card 4455 At ..GAME ON On 2026-12-12:08:26:20.Not You? To Block+Reissue Call 1800000000/SMS BLOCK CC 4455 to 7300000000",
            Kind.OUT,
            "572.25",
            PayMode.CARD,
            "HDFC Bank Credit Card ··4455",
            "Game On",
            time = "08:26",
        )
        check(
            "AD-AXISBK-S",
            "Spent INR 500\nAxis Bank Card no. XX1234\n12-12-26 10:11:12 IST\nBLINKIT\nAvl Limit: INR 98000\nNot you? SMS BLOCK 1234 to 919900000000",
            Kind.OUT,
            "500",
            PayMode.CARD,
            "Axis Bank Credit Card ··1234",
            "Blinkit",
            time = "10:11",
        )
        check(
            "VK-KOTAKB-S",
            "INR 20 spent on Kotak Credit Card x5236 on 12-DEC-2026 at UPI-638903921672-CORN. Avl limit INR 73733.02 Fraud? https://kotak.example/q",
            Kind.OUT,
            "20",
            PayMode.CARD,
            "Kotak Credit Card ··5236",
            "Corn",
            "638903921672",
        )
        check(
            "VM-HDFCBK-S",
            "A transaction of Rs. 222 was made using your HDFC Bank Pixel Play Credit Card at redbus@axis via UPI 634500009999 on 12/12/26 at 21:37. Not you? Block your Card: https://x or SMS BLOCKPCC 0000 to 1800000000",
            Kind.OUT,
            "222",
            PayMode.CARD,
            "HDFC Bank Credit Card",
            "Redbus",
            "634500009999",
            time = "21:37",
        )
        check(
            "AD-AUBANK-S",
            "INR 259.90 spent at TELEGRAM PREMIUM on AU Bank Credit Card x1234 12-12-2026 05:49:40 PM. Not you? Call 1800000000",
            Kind.OUT,
            "259.90",
            PayMode.CARD,
            "AU Bank Credit Card ··1234",
            "Telegram Premium",
            time = "17:49",
        )
    }

    @Test
    fun `bank transfers and cash`() {
        check(
            "VM-HDFCBK-S",
            "Payment Successful! Rs. 12345.67 from A/c ****4321 to ACMEPAYMENTS via HDFC Bank NetBanking. Not you?Call 1800000000",
            Kind.OUT,
            "12345.67",
            PayMode.BANK,
            "HDFC Bank ··4321",
            "Acmepayments",
        )
        check(
            "VK-KOTAKB-S",
            "Rs.1900.00 withdrawn via Kotak Debit Card XX1111 on 12/12/2026 at S1BN000000001. Avl Bal Rs.5000.27 Not you?Tap https://x",
            Kind.OUT,
            "1900",
            PayMode.BANK,
            "Kotak ··1111",
            "ATM withdrawal",
        )
        check(
            "CP-CANBNK-S",
            "A/c XX123 Cr INR 1,00,000.00 on 12/12/26 from TEST PAYER; IMPS: 123456789012; Bal INR 1,05,000.00-CanaraBank",
            Kind.IN,
            "100000",
            PayMode.BANK,
            "Canara Bank ··123",
            "Test Payer",
            "123456789012",
        )
        check(
            "VK-KOTAKB-S",
            "Received Rs.250.00 in your Kotak Bank AC X3333 from john.doe@oksbi on 12-12-26.UPI Ref 222222222222. Not you, https://x",
            Kind.IN,
            "250",
            PayMode.UPI,
            "Kotak ··3333",
            "John Doe",
            "222222222222",
        )
        check(
            "VM-HDFCBK-S",
            "Credit Alert!\nRs.500.00 credited to HDFC Bank A/c XX1234 on 12-12-26 from VPA asha@okicici (UPI 634500001234)",
            Kind.IN,
            "500",
            PayMode.UPI,
            "HDFC Bank ··1234",
            "Asha",
            "634500001234",
        )
        check(
            "JM-INDUSB-S",
            "Dear Customer, refund of INR 499 from Zomato has been credited to your IndusInd Bank Credit Card XXXX5678 on 11-Dec-26 and the refund amount has been adjusted",
            Kind.IN,
            "499",
            PayMode.CARD,
            "IndusInd Credit Card ··5678",
            "Zomato",
            date = "2026-12-11",
        )
        check(
            "VK-KOTAKB-S",
            "Cashback of Rs.50.00 has been sent to your Kotak Bank A/c x5555. Credited on 12-12-26. UPI Ref 999999999999",
            Kind.IN,
            "50",
            PayMode.UPI,
            "Kotak ··5555",
            "",
            "999999999999",
        )
    }

    @Test
    fun `UPI apps' own notifications`() {
        check(
            "Google Pay",
            "You paid ₹250.00 to Sharma Tea Stall",
            Kind.OUT,
            "250",
            PayMode.UPI,
            null,
            "Sharma Tea Stall",
            upiApp = true,
        )
        check(
            "Google Pay",
            "Ravi Kumar paid you ₹1,500.00",
            Kind.IN,
            "1500",
            PayMode.UPI,
            null,
            "Ravi Kumar",
            upiApp = true,
        )
        check(
            "PhonePe",
            "Received ₹500 from Asha Verma",
            Kind.IN,
            "500",
            PayMode.UPI,
            null,
            "Asha Verma",
            upiApp = true,
        )
        check(
            "Paytm",
            "Paid ₹75 to Metro Card Recharge from HDFC Bank",
            Kind.OUT,
            "75",
            PayMode.UPI,
            "HDFC Bank",
            "Metro Card Recharge",
            upiApp = true,
        )
    }

    @Test
    fun `messages where no money moved are left alone`() {
        listOf(
                "123456 is your OTP for a Dr. INR 500.00 transaction on your Canara Bank card. Do not share it with anyone.",
                "Rs.500 will be debited from your A/c XX1234 on 15-12-26 for NETFLIX autopay. -HDFC Bank",
                "Ravi has requested money Rs.500 from you on Google Pay. On approving, Rs.500 will be debited",
                "Your Yes Bank Credit Card payment of INR 10,000 is due by 25-12-2026",
                "Debit INR 500.00 from Axis Bank A/c XX0000 failed due to insufficient funds. Please try again.",
                "Credit INR 500.00 to Axis Bank A/c XX0000 declined. Please try again.",
                "Get 10% cashback up to Rs.500 credited on your first spend. Apply now!",
                "Payment of Rs 1317.80 received for your BOBCARD ending 2844 on 2026-12-12.",
                "Payment of INR 1500.0 received for CanaraBank CreditCard 4321 on 12-12-2026. Avl limit: INR 50000.0",
                "Your A/C 2134***12345 has Avl BAL of INR 1,234.56 as on 12/12/26 04:10 AM.",
                "Refund initiated: Amt: Rs.34274.66 on HDFC Bank Credit Card 1111.",
                "Auto Pay HDFC Bank NACH Mandate : Rs. 100000.00 To:NationalSecurities received today for processing.",
                "Transaction Successful! USD 99.99 spent on your IDFC FIRST Bank Credit Card ending XX5678 at NETFLIX on 12-DEC-2026 Avbl Limit: INR 25000.00",
                "More spends, smaller payments. Convert Rs.3619 spent on your HDFC Bank Credit Card ending xx0000 to SmartEMI",
                "Your order has shipped",
            )
            .forEach { assertNull(it, parsePayment("VM-HDFCBK-S", it, at)) }
    }

    @Test
    fun `only banks are trusted, never a phone number`() {
        listOf("VM-HDFCBK", "JD-SBIUPI-S", "HDFC Bank", "SBI").forEach {
            assertTrue(it, isBankSender(it))
        }
        listOf("+91 98765 00000", "9876500000", "Papa", "HDFC Bank Support", "Bob", "57575701", "")
            .forEach {
                assertFalse(it, isBankSender(it))
            }
    }

    @Test
    fun `one payment told twice is one entry`() {
        fun capture(p: Payment, source: String, at: Long) =
            Capture("x", at, source, "", p.kind, p.amount, p.who, p.account, p.ref, "", "e")
        val sms =
            parsePayment(
                "VM-HDFCBK",
                "Sent Rs.10.00 From HDFC Bank A/C *1234 To CHAI On 12/12/26 Ref 111122223333",
                at,
            )!!
        val app = parsePayment("Google Pay", "You paid ₹10.00 to Chai", at, true)!!
        val saved = capture(sms, "HDFC Bank", at)
        assertTrue(
            "bank and app, a minute apart",
            samePayment(saved, app, "Google Pay", at + 60_000),
        )
        assertFalse(
            "bank and app, an hour apart",
            samePayment(saved, app, "Google Pay", at + 3_600_000),
        )
        assertFalse(
            "two teas from one app",
            samePayment(capture(app, "Google Pay", at), app, "Google Pay", at + 60_000),
        )
        assertTrue("same UPI number, any time", samePayment(saved, sms, "SBI", at + 3_600_000))
        assertFalse(
            "other UPI number",
            samePayment(saved, sms.copy(ref = "999922223333"), "SBI", at),
        )
        assertFalse("other amount", samePayment(saved, app.copy(amount = 1), "Google Pay", at))
    }

    @Test
    fun `the note carries the proof`() {
        val p =
            parsePayment(
                "VK-KOTAKB-S",
                "Sent Rs.10.00 from Kotak Bank AC X9722 to ravi.kumar@okaxis on 12-12-26.UPI Ref 634500004444",
                at,
            )!!
        assertEquals(
            "Paid to Ravi Kumar\nUPI Ref 634500004444\nUPI ID ravi.kumar@okaxis",
            p.narration(),
        )
    }

    private fun book(id: String, business: String) =
        Book(id = id, name = id, settingsJson = "{}", businessId = business)

    private val everyday = book("everyday", "personal")
    private val wedding = book("wedding", "personal")
    private val counter = book("counter", "shop")
    private val stock = book("stock", "shop")
    private val books = listOf(everyday, wedding, counter, stock)

    @Test
    fun `a payment goes to the one book that knows the person`() {
        val parties =
            listOf(
                Party(bookId = "wedding", name = "Annapurna Caterers"),
                Party(bookId = "wedding", name = "Raju"),
                Party(bookId = "stock", name = "Raju"),
            )
        fun to(who: String, usual: Book) = bookFor(who, parties, books, own = null, usual)
        assertEquals(wedding, to("ANNAPURNA CATERERS", everyday))
        assertEquals(everyday, to("Swiggy", everyday))
        assertEquals("two books know Raju", everyday, to("Raju", everyday))
        assertEquals(stock, to("Raju", stock))
        assertEquals(everyday, to("", everyday))
    }

    @Test
    fun `an account with its own book keeps to that business`() {
        val parties =
            listOf(
                Party(bookId = "wedding", name = "Annapurna Caterers"),
                Party(bookId = "stock", name = "Amul"),
            )
        fun to(who: String) = bookFor(who, parties, books, own = counter, usual = everyday)
        assertEquals(counter, to("Swiggy"))
        assertEquals("a party in the same business", stock, to("Amul"))
        assertEquals("a party in another business", counter, to("Annapurna Caterers"))
    }

    @Test
    fun `a message finds the saved account it means`() {
        val saved =
            listOf(
                "HDFC Salary ··1234",
                "HDFC Bank Credit Card ··5678",
                "SBI ··1234",
                "Kotak ··9999",
                "Kotak ··8888",
            )
        assertEquals(
            "HDFC Salary ··1234",
            savedAccount("HDFC Bank ··1234", saved.filter { "SBI" !in it }),
        )
        assertEquals("SBI ··1234", savedAccount("SBI ··234", saved.drop(1)))
        assertEquals(
            "another bank's card with the same digits",
            null,
            savedAccount("ICICI Bank Credit Card ··5678", saved),
        )
        assertEquals("only the bank is named", "SBI ··1234", savedAccount("SBI", saved))
        assertEquals("two Kotak accounts", null, savedAccount("Kotak", saved))
        assertEquals(
            "a bank account is not the bank's card",
            null,
            savedAccount("HDFC Bank", saved.drop(1)),
        )
        assertEquals(null, savedAccount("SBI ··4321", saved))
        assertEquals(null, savedAccount(null, saved))
    }

    @Test
    fun `paying a card's bill is a transfer, not spending`() {
        fun move(sender: String, text: String) =
            parsePayment(sender, text, at)!!.let { listOf(it.kind, it.account, it.to, it.mode) }
        assertEquals(
            listOf(Kind.MOVE, "HDFC Bank ··1234", "HDFC Bank Credit Card", PayMode.BANK),
            move(
                "VM-HDFCBK-S",
                "Rs.15000.00 debited from A/c XX1234 on 12-12-26 towards Credit Card payment. Avl Bal Rs.20000",
            ),
        )
        assertEquals(
            listOf(Kind.MOVE, "ICICI Bank ··987", "SBI Credit Card", PayMode.BANK),
            move(
                "JD-ICICIB-S",
                "ICICI Bank Acct XX987 debited for Rs 4200.00 on 12-Dec-26 for SBI Credit Card bill. Call 18002662 for dispute",
            ),
        )
    }

    /** Anyone can send a text made to keep a pattern busy: each must be done in a blink. */
    @Test
    fun hostileTextIsReadQuickly() {
        val pieces =
            listOf(
                "to ",
                "x",
                "1",
                "9,",
                "a.",
                "upi ref ",
                "upi/1/",
                "card x*",
                " .;",
                "on 1 ",
                "a@",
                "₹1 ",
                "credit card ",
                "bal ",
                "@upi_a",
                "10:10 a ",
                "to your ",
                "ist ",
            )
        val texts = pieces.map { "Rs 5 debited paid " + it.repeat(2000 / it.length) }
        texts.forEach { text ->
            val start = System.nanoTime()
            parsePayment("VM-HDFCBK", text.take(2000), 0)
            val ms = (System.nanoTime() - start) / 1_000_000
            assertTrue("$ms ms for ${text.take(40)}", ms < 200)
        }
    }

    @Test
    fun `reads what is left in the account, and never a card's limit`() {
        fun left(text: String) = parsePayment("VM-HDFCBK", text, at)?.balance
        val paid = "Rs.200 debited from A/c XX1234 on 12-12-26 to Ravi."
        assertEquals(5000_27L, left("$paid Avl Bal Rs.5000.27 Not you? Call 1800"))
        assertEquals(9000_00L, left("$paid Bal INR 9000.00-PNB"))
        assertEquals(9134_15L, left("$paid Available balance is Rs. 9,134.15."))
        assertEquals(100_00L, left("$paid Avl Bal:INR 100"))
        assertNull(left(paid))
        assertNull(left("$paid Avl Limit: INR 1,18,000.00"))
        assertNull(left("$paid Avl Bal Rs.500.00 DR"))
        assertNull(left("$paid Keep min bal Rs.500"))
    }
}
