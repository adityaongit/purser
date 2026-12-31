package dev.adityaongit.expenses.ui.kit

import dev.adityaongit.expenses.R

// Shop and bank logos, found by name. They are inside the app (scripts/fetch-logos.py), because
// asking a logo service for each one would tell it where the money goes.

/**
 * [words] as they come in bank messages. One of five letters or more also matches run together:
 * ZOMATOONLINE.
 */
private class Brand(val logo: Int, words: String) {
    val words =
        words.split(' ').map { " " + it.replace('_', ' ') + if (it.length >= 5) "" else " " }
}

// First match wins: a shop before the app that paid it, "Indian Overseas Bank" before "Indian
// Bank".
private val Shops =
    listOf(
        Brand(R.drawable.logo_swiggy, "swiggy instamart"),
        Brand(R.drawable.logo_zomato, "zomato"),
        Brand(R.drawable.logo_blinkit, "blinkit grofers"),
        Brand(R.drawable.logo_zepto, "zepto"),
        Brand(R.drawable.logo_bigbasket, "bigbasket big_basket"),
        Brand(R.drawable.logo_jiomart, "jiomart"),
        Brand(R.drawable.logo_licious, "licious"),
        Brand(R.drawable.logo_uber, "uber uberindia"),
        Brand(R.drawable.logo_ola, "ola olacabs ola_cabs"),
        Brand(R.drawable.logo_rapido, "rapido roppen"),
        Brand(R.drawable.logo_irctc, "irctc"),
        Brand(R.drawable.logo_redbus, "redbus"),
        Brand(R.drawable.logo_makemytrip, "makemytrip make_my_trip mmt"),
        Brand(R.drawable.logo_goibibo, "goibibo"),
        Brand(R.drawable.logo_indigo, "indigo_air interglobe goindigo"),
        Brand(R.drawable.logo_airbnb, "airbnb"),
        Brand(R.drawable.logo_oyo, "oyo"),
        Brand(R.drawable.logo_primevideo, "prime_video primevideo amazon_prime"),
        Brand(R.drawable.logo_amazon, "amazon amzn"),
        Brand(R.drawable.logo_flipkart, "flipkart"),
        Brand(R.drawable.logo_myntra, "myntra"),
        Brand(R.drawable.logo_meesho, "meesho"),
        Brand(R.drawable.logo_ajio, "ajio"),
        Brand(R.drawable.logo_nykaa, "nykaa"),
        Brand(R.drawable.logo_decathlon, "decathlon"),
        Brand(R.drawable.logo_ikea, "ikea"),
        Brand(R.drawable.logo_lenskart, "lenskart"),
        Brand(R.drawable.logo_netflix, "netflix"),
        Brand(R.drawable.logo_spotify, "spotify"),
        Brand(R.drawable.logo_youtube, "youtube"),
        Brand(R.drawable.logo_hotstar, "hotstar jiohotstar"),
        Brand(R.drawable.logo_chatgpt, "openai chatgpt"),
        Brand(R.drawable.logo_claude, "anthropic claude_ai"),
        Brand(R.drawable.logo_bookmyshow, "bookmyshow bigtree"),
        Brand(R.drawable.logo_airtel, "airtel"),
        Brand(R.drawable.logo_jio, "jio reliance_jio jio_prepaid"),
        Brand(R.drawable.logo_vi, "vodafone vi_postpaid vi_prepaid"),
        Brand(R.drawable.logo_apollo, "apollo_pharm apollo_247 apollo247 apollo_24"),
        Brand(R.drawable.logo_tata1mg, "tata_1mg 1mg tata1mg"),
        Brand(R.drawable.logo_netmeds, "netmeds"),
        Brand(R.drawable.logo_starbucks, "starbucks"),
        Brand(R.drawable.logo_dominos, "dominos domino_s jubilant_food"),
        Brand(R.drawable.logo_mcdonalds, "mcdonald mcdelivery"),
        Brand(R.drawable.logo_kfc, "kfc"),
        Brand(R.drawable.logo_pizzahut, "pizza_hut pizzahut"),
        Brand(R.drawable.logo_indianoil, "indian_oil indianoil iocl"),
        Brand(R.drawable.logo_hpcl, "hpcl hindustan_petroleum hp_petrol"),
        Brand(R.drawable.logo_shell, "shell_india shell_petrol shell_fuel"),
        Brand(R.drawable.logo_urbancompany, "urban_company urbancompany urbanclap"),
        Brand(R.drawable.logo_steam, "steamgames steam_games steam_purchase"),
        Brand(R.drawable.logo_gpay, "google_pay gpay"),
        Brand(R.drawable.logo_google, "google"),
        Brand(R.drawable.logo_phonepe, "phonepe"),
        Brand(R.drawable.logo_paytm, "paytm"),
        Brand(R.drawable.logo_cred, "cred"),
    )

private val BankLogos =
    listOf(
        Brand(R.drawable.logo_sbi, "sbi state_bank_of_india"),
        Brand(R.drawable.logo_hdfc, "hdfc hdfcbank"),
        Brand(R.drawable.logo_icici, "icici"),
        Brand(R.drawable.logo_axis, "axis"),
        Brand(R.drawable.logo_kotak, "kotak"),
        Brand(R.drawable.logo_pnb, "pnb punjab_national"),
        Brand(R.drawable.logo_bob, "bob bank_of_baroda bobcard"),
        Brand(R.drawable.logo_canara, "canara"),
        Brand(R.drawable.logo_union, "union_bank"),
        Brand(R.drawable.logo_idfc, "idfc"),
        Brand(R.drawable.logo_indusind, "indusind"),
        Brand(R.drawable.logo_yes, "yes_bank"),
        Brand(R.drawable.logo_au, "au_bank au_small"),
        Brand(R.drawable.logo_rbl, "rbl"),
        Brand(R.drawable.logo_idbi, "idbi"),
        Brand(R.drawable.logo_iob, "indian_overseas iob"),
        Brand(R.drawable.logo_southindian, "south_indian"),
        Brand(R.drawable.logo_indian, "indian_bank"),
        Brand(R.drawable.logo_central, "central_bank"),
        Brand(R.drawable.logo_boi, "bank_of_india boi"),
        Brand(R.drawable.logo_bandhan, "bandhan"),
        Brand(R.drawable.logo_karnataka, "karnataka_bank"),
        Brand(R.drawable.logo_hsbc, "hsbc"),
        Brand(R.drawable.logo_stanchart, "stanchart standard_chartered"),
        Brand(R.drawable.logo_amex, "amex american_express"),
        Brand(R.drawable.logo_dbs, "dbs"),
        Brand(R.drawable.logo_citi, "citi citibank"),
        Brand(R.drawable.logo_federal, "federal"),
        Brand(R.drawable.logo_jupiter, "jupiter"),
        Brand(R.drawable.logo_slice, "slice"),
        Brand(R.drawable.logo_paytm, "paytm"),
        Brand(R.drawable.logo_airtel, "airtel"),
    )

private fun List<Brand>.find(name: String): Int? {
    // A UPI ID ends in the payment app's name (sharma@paytm), which is not who was paid.
    val t =
        " " +
            name.lowercase().replace(Regex("@\\S+"), "").replace(Regex("[^a-z0-9]+"), " ").trim() +
            " "
    return find { b -> b.words.any { it in t } }?.logo
}

/** The logo of the shop [who] names, or null. */
fun shopLogo(who: String): Int? = Shops.find(who)

/** The logo of the bank in an account's name ("HDFC Bank ··1234"), or null. */
fun bankLogo(account: String): Int? =
    if (Unlike.containsMatchIn(account)) null else BankLogos.find(account)

/**
 * Banks that only share words with a big one: City Union Bank, a district's Co-operative Central
 * Bank.
 */
private val Unlike = Regex("co-?operative|city union", RegexOption.IGNORE_CASE)
