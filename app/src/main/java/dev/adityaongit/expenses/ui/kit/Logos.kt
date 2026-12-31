package dev.adityaongit.expenses.ui.kit

import dev.adityaongit.expenses.R

// Shop and bank logos, found by name. They are inside the app (scripts/fetch-logos.py), because
// asking a logo service for each one would tell it where the money goes.

/**
 * A logo and the [words] that find it, as they come in bank messages: "_" is a space. One of five
 * letters or more also matches run together (ZOMATOONLINE), unless it ends with a "_".
 */
internal class Logo(val image: Int, words: String) {
    private val words =
        words.split(' ').map { " " + it.replace('_', ' ') + if (it.length >= 5) "" else " " }

    /** How long the longest of its words in [text] is, or 0. */
    fun match(text: String): Int = words.maxOf { if (it in text) it.length else 0 }
}

private val BankLogos =
    listOf(
        Logo(R.drawable.logo_sbi, "sbi state_bank_of_india"),
        Logo(R.drawable.logo_hdfc, "hdfc hdfcbank"),
        Logo(R.drawable.logo_icici, "icici"),
        Logo(R.drawable.logo_axis, "axis"),
        Logo(R.drawable.logo_kotak, "kotak"),
        Logo(R.drawable.logo_pnb, "pnb punjab_national"),
        Logo(R.drawable.logo_bob, "bob bank_of_baroda bobcard"),
        Logo(R.drawable.logo_canara, "canara"),
        Logo(R.drawable.logo_union, "union_bank"),
        Logo(R.drawable.logo_idfc, "idfc"),
        Logo(R.drawable.logo_indusind, "indusind"),
        Logo(R.drawable.logo_yes, "yes_bank"),
        Logo(R.drawable.logo_au, "au_bank au_small"),
        Logo(R.drawable.logo_rbl, "rbl"),
        Logo(R.drawable.logo_idbi, "idbi"),
        Logo(R.drawable.logo_iob, "indian_overseas iob"),
        Logo(R.drawable.logo_southindian, "south_indian"),
        Logo(R.drawable.logo_indian, "indian_bank"),
        Logo(R.drawable.logo_central, "central_bank"),
        Logo(R.drawable.logo_boi, "bank_of_india boi"),
        Logo(R.drawable.logo_bandhan, "bandhan"),
        Logo(R.drawable.logo_karnataka, "karnataka_bank"),
        Logo(R.drawable.logo_hsbc, "hsbc"),
        Logo(R.drawable.logo_stanchart, "stanchart standard_chartered"),
        Logo(R.drawable.logo_amex, "amex american_express"),
        Logo(R.drawable.logo_dbs, "dbs"),
        Logo(R.drawable.logo_citi, "citi citibank"),
        Logo(R.drawable.logo_federal, "federal"),
        Logo(R.drawable.logo_jupiter, "jupiter"),
        Logo(R.drawable.logo_slice, "slice"),
        Logo(R.drawable.logo_paytm, "paytm"),
        Logo(R.drawable.logo_airtel, "airtel"),
    )

/** The best match, by its longest word: Air India Express before Air India. */
private fun List<Logo>.find(name: String): Int? {
    // A UPI ID ends in the payment app's name (sharma@paytm), which is not who was paid.
    val text =
        " " +
            name.lowercase().replace(Regex("@\\S+"), "").replace(Regex("[^a-z0-9]+"), " ").trim() +
            " "
    return maxByOrNull { it.match(text) }?.takeIf { it.match(text) > 0 }?.image
}

/** The logo of the shop [who] names, or null. */
fun shopLogo(who: String): Int? = Shops.find(who) ?: PaymentCompanies.find(who)

/** The logo of the bank in an account's name ("HDFC Bank ··1234"), or null. */
fun bankLogo(account: String): Int? =
    if (Unlike.containsMatchIn(account)) null else BankLogos.find(account)

/**
 * Banks that only share words with a big one: City Union Bank, a district's Co-operative Central
 * Bank.
 */
private val Unlike = Regex("co-?operative|city union", RegexOption.IGNORE_CASE)
