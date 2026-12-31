package dev.adityaongit.expenses.data

/**
 * A bank to pick: [short] goes in the account's name, [full] is what the bank calls itself. A
 * [known] one is a big bank, not a town's co-operative.
 */
class BankName(val short: String, val full: String, private val known: Boolean) {
    private val words = "$short $full".words()
    private val joined = listOf(short, full).map { it.words().joinToString("") }
    /** "sboi" and "sbi", so both ways of shortening a name find it. */
    private val initials =
        full.words().let { w ->
            listOf(w, w - setOf("of", "and")).map { l -> l.joinToString("") { it.take(1) } }
        }

    /**
     * How well [query] fits, 0 best, or null. Known banks go first, so "baroda" is Bank of Baroda,
     * then names that start with it.
     */
    fun rank(query: List<String>): Int? {
        val q = query.joinToString("")
        val at =
            when {
                joined.any { it.startsWith(q) } || q in initials -> 0
                initials.any { it.startsWith(q) } ||
                    query.all { w -> words.any { it.startsWith(w) } } -> 1
                else -> return null
            }
        return if (known) at else at + 2
    }
}

private fun String.words() = lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }

/** The banks in res/raw/banks.txt (scripts/fetch-banks.py), the best known first. */
fun readBanks(text: String): List<BankName> =
    text
        .lines()
        .filter { it.isNotBlank() }
        .map { BankName(it.substringBefore('|'), it.substringAfter('|'), '|' in it) }

/** The banks [query] can mean, best first. */
fun List<BankName>.search(query: String): List<BankName> {
    val q = query.words()
    return if (q.isEmpty()) this
    else mapNotNull { b -> b.rank(q)?.let { b to it } }.sortedBy { it.second }.map { it.first }
}
