package dev.adityaongit.expenses.ui.kit

import dev.adityaongit.expenses.R
import org.junit.Assert.assertEquals
import org.junit.Test

class LogosTest {
    @Test
    fun shopsAreFoundAsBanksWriteThem() {
        mapOf(
                "ZOMATOONLINE" to R.drawable.logo_zomato,
                "Amazon Pay India" to R.drawable.logo_amazon,
                "AMAZON PRIME" to R.drawable.logo_primevideo,
                "Uber" to R.drawable.logo_uber,
                "swiggy.stores@axb" to R.drawable.logo_swiggy,
                "Domino's Pizza" to R.drawable.logo_dominos,
                "OLA" to R.drawable.logo_ola,
                "Ola Electric" to R.drawable.logo_olaelectric,
                "Namma Metro" to R.drawable.logo_nammametro,
                "Third Wave Coffee" to R.drawable.logo_thirdwave,
                "THIRDWAVECOFFEE" to R.drawable.logo_thirdwave,
                "Zomato District" to R.drawable.logo_district,
                "Haldiram's" to R.drawable.logo_haldirams,
                "PVR INOX Ltd" to R.drawable.logo_pvr,
                "CANVA* 04512" to R.drawable.logo_canva,
            )
            .forEach { (who, logo) -> assertEquals(who, logo, shopLogo(who)) }
    }

    @Test
    fun otherNamesGetNoLogo() {
        // Parts of longer words, the app in a UPI ID, and shops that only share a word.
        listOf(
                "Colaba Cafe",
                "Credit note",
                "Sharma Tea Stall",
                "sharma@paytm",
                "Apollo Tyres",
                "Shell shaped tiles",
                "Zara Khan",
                "Tanishq Sharma",
                "Canvas and frames",
                "One more thing",
                "H M Traders",
                "",
            )
            .forEach { assertEquals(it, null, shopLogo(it)) }
    }

    @Test
    fun banksWithLikeNamesAreToldApart() {
        mapOf(
                "HDFC Bank ··1234" to R.drawable.logo_hdfc,
                "ICICI Bank Credit Card ··7001" to R.drawable.logo_icici,
                "State Bank of India" to R.drawable.logo_sbi,
                "Bank of India ··1" to R.drawable.logo_boi,
                "Central Bank ··1" to R.drawable.logo_central,
                "Indian Overseas ··1" to R.drawable.logo_iob,
                "Indian Bank ··1" to R.drawable.logo_indian,
                "South Indian Bank ··1" to R.drawable.logo_southindian,
                "Union Bank ··1" to R.drawable.logo_union,
                "My wallet" to null,
                "City Union Bank ··1" to null,
                "Bellary District Co-operative Central Bank" to null,
                "Karnataka Vikas Grameena Bank" to null,
            )
            .forEach { (name, logo) -> assertEquals(name, logo, bankLogo(name)) }
    }
}
