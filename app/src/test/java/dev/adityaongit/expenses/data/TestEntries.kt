package dev.adityaongit.expenses.data

/** An entry for a test, in a book called "p". */
fun entry(
    date: String,
    kind: Kind,
    amount: Long,
    party: String? = null,
    at: Long = 0,
    item: String = "",
) =
    Entry(
        bookId = "p",
        date = date,
        kind = kind,
        partyId = party,
        item = item,
        amount = amount,
        createdAt = at,
    )
