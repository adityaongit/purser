package dev.adityaongit.expenses.ui.category

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.adityaongit.expenses.data.CategoryLook

/**
 * The looks people picked, by category name in lower case. [App] keeps it up to date, and Compose
 * redraws what reads it. Apart from the icons, as it is made when the app starts and they are slow.
 */
var categoryLooks by mutableStateOf<Map<String, CategoryLook>>(emptyMap())

fun look(name: String) = categoryLooks[name.trim().lowercase()]
