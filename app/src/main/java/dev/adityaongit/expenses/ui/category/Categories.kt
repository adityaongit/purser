package dev.adityaongit.expenses.ui.category

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Fill
import com.adamglin.phosphoricons.fill.AirplaneTilt
import com.adamglin.phosphoricons.fill.Armchair
import com.adamglin.phosphoricons.fill.ArrowCounterClockwise
import com.adamglin.phosphoricons.fill.Baby
import com.adamglin.phosphoricons.fill.Bank
import com.adamglin.phosphoricons.fill.Barbell
import com.adamglin.phosphoricons.fill.Basket
import com.adamglin.phosphoricons.fill.Bed
import com.adamglin.phosphoricons.fill.Bell
import com.adamglin.phosphoricons.fill.Bicycle
import com.adamglin.phosphoricons.fill.Briefcase
import com.adamglin.phosphoricons.fill.Buildings
import com.adamglin.phosphoricons.fill.Cake
import com.adamglin.phosphoricons.fill.Camera
import com.adamglin.phosphoricons.fill.Car
import com.adamglin.phosphoricons.fill.Carrot
import com.adamglin.phosphoricons.fill.Cigarette
import com.adamglin.phosphoricons.fill.Coffee
import com.adamglin.phosphoricons.fill.Confetti
import com.adamglin.phosphoricons.fill.Cow
import com.adamglin.phosphoricons.fill.Diamond
import com.adamglin.phosphoricons.fill.Drop
import com.adamglin.phosphoricons.fill.Envelope
import com.adamglin.phosphoricons.fill.Factory
import com.adamglin.phosphoricons.fill.FilmSlate
import com.adamglin.phosphoricons.fill.FirstAidKit
import com.adamglin.phosphoricons.fill.FlowerLotus
import com.adamglin.phosphoricons.fill.ForkKnife
import com.adamglin.phosphoricons.fill.GasPump
import com.adamglin.phosphoricons.fill.Gift
import com.adamglin.phosphoricons.fill.GraduationCap
import com.adamglin.phosphoricons.fill.Hammer
import com.adamglin.phosphoricons.fill.HardHat
import com.adamglin.phosphoricons.fill.Heart
import com.adamglin.phosphoricons.fill.House
import com.adamglin.phosphoricons.fill.Key
import com.adamglin.phosphoricons.fill.Laptop
import com.adamglin.phosphoricons.fill.Lightning
import com.adamglin.phosphoricons.fill.Money
import com.adamglin.phosphoricons.fill.MonitorPlay
import com.adamglin.phosphoricons.fill.Motorcycle
import com.adamglin.phosphoricons.fill.Orange
import com.adamglin.phosphoricons.fill.PaintBrush
import com.adamglin.phosphoricons.fill.PawPrint
import com.adamglin.phosphoricons.fill.Percent
import com.adamglin.phosphoricons.fill.Phone
import com.adamglin.phosphoricons.fill.Pipe
import com.adamglin.phosphoricons.fill.Plant
import com.adamglin.phosphoricons.fill.Plug
import com.adamglin.phosphoricons.fill.Receipt
import com.adamglin.phosphoricons.fill.Scissors
import com.adamglin.phosphoricons.fill.Shield
import com.adamglin.phosphoricons.fill.ShoppingBag
import com.adamglin.phosphoricons.fill.ShoppingCart
import com.adamglin.phosphoricons.fill.Star
import com.adamglin.phosphoricons.fill.Storefront
import com.adamglin.phosphoricons.fill.TShirt
import com.adamglin.phosphoricons.fill.Tag
import com.adamglin.phosphoricons.fill.Television
import com.adamglin.phosphoricons.fill.Tractor
import com.adamglin.phosphoricons.fill.Train
import com.adamglin.phosphoricons.fill.Tree
import com.adamglin.phosphoricons.fill.Truck
import com.adamglin.phosphoricons.fill.Umbrella
import com.adamglin.phosphoricons.fill.Users
import com.adamglin.phosphoricons.fill.Wine
import com.adamglin.phosphoricons.fill.Wrench
import dev.adityaongit.expenses.data.ATM
import dev.adityaongit.expenses.data.CategoryLook
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.QuickPick
import dev.adityaongit.expenses.ui.kit.IconDisc
import dev.adityaongit.expenses.ui.theme.Money
import dev.adityaongit.expenses.ui.theme.Tint
import dev.adityaongit.expenses.ui.theme.Tints
import dev.adityaongit.expenses.ui.theme.tint
import kotlin.math.absoluteValue

/**
 * A ready-made category: its icon, its colour (a place in [Tints]) and the words that mean it, in a
 * category's name or a shop's. [offer] says which side of the entry form suggests it before a book
 * has used it; null only gives its icon to categories people name themselves.
 */
private class Preset(
    val name: String,
    val icon: ImageVector,
    val tint: Int,
    words: String,
    val offer: Kind? = null,
) {
    val words = words.split(' ').map { it.replace('_', ' ') }
}

// First match wins, so narrower words come before broader ones.
private val Presets =
    listOf(
        Preset(
            "Food",
            PhosphorIcons.Fill.ForkKnife,
            2,
            "food swiggy zomato restaurant dhaba catering caterer lunch dinner khana eatclub dominos pizza burger mcdonald kfc biryani bakery",
            Kind.OUT,
        ),
        Preset(
            "Tea & snacks",
            PhosphorIcons.Fill.Coffee,
            6,
            "tea_ chai chaayos coffee snack cafe starbucks juice",
            Kind.OUT,
        ),
        Preset(
            "Groceries",
            PhosphorIcons.Fill.ShoppingCart,
            5,
            "grocer blinkit zepto bigbasket instamart dmart kirana milk doodh vegetable sabzi fruit supermarket ration jiomart",
            Kind.OUT,
        ),
        Preset(
            "Fuel",
            PhosphorIcons.Fill.GasPump,
            3,
            "fuel petrol diesel cng hpcl iocl bpcl indian_oil bharat_petroleum shell",
            Kind.OUT,
        ),
        Preset(
            "Transport",
            PhosphorIcons.Fill.Car,
            0,
            "transport uber ola_ olacabs rapido metro taxi cab_ parking fastag bus_ auto",
            Kind.OUT,
        ),
        Preset(
            "Shopping",
            PhosphorIcons.Fill.ShoppingBag,
            4,
            "shopping amazon flipkart myntra meesho ajio nykaa mall decathlon ikea lenskart",
            Kind.OUT,
        ),
        Preset(
            "Bills",
            PhosphorIcons.Fill.Lightning,
            1,
            "bill recharge airtel jio vodafone wifi broadband internet postpaid",
            Kind.OUT,
        ),
        Preset(
            "Rent",
            PhosphorIcons.Fill.House,
            6,
            "rent nobroker society maintenance venue hall",
            Kind.OUT,
        ),
        Preset(
            "Health",
            PhosphorIcons.Fill.FirstAidKit,
            3,
            "health medicine medical pharmacy pharma hospital doctor clinic apollo 1mg netmeds dentist",
            Kind.OUT,
        ),
        Preset(
            "Subscriptions",
            PhosphorIcons.Fill.MonitorPlay,
            4,
            "subscription netflix spotify hotstar youtube prime openai apple google_play icloud",
        ),
        Preset(
            "Fun",
            PhosphorIcons.Fill.FilmSlate,
            3,
            "fun_ movie bookmyshow pvr inox game steam party outing",
            Kind.OUT,
        ),
        Preset(
            "Travel",
            PhosphorIcons.Fill.AirplaneTilt,
            0,
            "travel flight train irctc hotel makemytrip goibibo indigo redbus oyo airbnb trip",
            Kind.OUT,
        ),
        Preset(
            "Education",
            PhosphorIcons.Fill.GraduationCap,
            0,
            "education school college fees tuition course book",
            Kind.OUT,
        ),
        Preset(
            "Personal care",
            PhosphorIcons.Fill.FlowerLotus,
            3,
            "salon parlour barber haircut gym_ spa_ grooming",
        ),
        Preset(
            "Material",
            PhosphorIcons.Fill.Hammer,
            6,
            "material cement sand brick steel rassi tile marble granite plywood",
            Kind.OUT,
        ),
        Preset(
            "Labour",
            PhosphorIcons.Fill.HardHat,
            2,
            "labour labor mistri mistry majdoor thekedar contractor worker mason carpenter wages",
            Kind.OUT,
        ),
        Preset(
            "Electrical",
            PhosphorIcons.Fill.Plug,
            2,
            "electric wire switch bijli bescom power light",
        ),
        Preset("Plumbing", PhosphorIcons.Fill.Pipe, 0, "plumb pipe tap sanitary water"),
        Preset("Paint", PhosphorIcons.Fill.PaintBrush, 4, "paint putty brush"),
        Preset("Tools", PhosphorIcons.Fill.Wrench, 7, "tool repair hardware service"),
        Preset(
            "Delivery",
            PhosphorIcons.Fill.Truck,
            1,
            "delivery tempo truck courier porter dunzo freight",
        ),
        Preset(
            "Decor",
            PhosphorIcons.Fill.Confetti,
            3,
            "decor flower tent celebration event dj_ band_",
        ),
        Preset(
            "Clothes",
            PhosphorIcons.Fill.TShirt,
            4,
            "cloth dress saree suit lehenga tailor shoes",
        ),
        Preset("Jewellery", PhosphorIcons.Fill.Diamond, 1, "jewel gold ring diamond"),
        Preset("Pets", PhosphorIcons.Fill.PawPrint, 6, "pet_ pets dog_ cat_food vet_"),
        Preset("Cash withdrawal", PhosphorIcons.Fill.Money, 5, "atm withdrawal cash_"),
        Preset("Salary", PhosphorIcons.Fill.Briefcase, 5, "salary payroll stipend", Kind.IN),
        Preset("Advance", PhosphorIcons.Fill.Bank, 1, "advance deposit client loan", Kind.IN),
        Preset("Gift", PhosphorIcons.Fill.Gift, 3, "gift shagun donation", Kind.IN),
        Preset(
            "Refund",
            PhosphorIcons.Fill.ArrowCounterClockwise,
            1,
            "refund cashback return",
            Kind.IN,
        ),
        Preset("Interest", PhosphorIcons.Fill.Percent, 5, "interest dividend", Kind.IN),
        Preset("Shop", PhosphorIcons.Fill.Storefront, 0, "shop store market"),
    )

private fun preset(text: String): Preset? {
    // A word matches from its start, so "tea" is not found in "steam". One ending in "_" is whole.
    val t = " " + text.lowercase() + " "
    return Presets.find { it.name.equals(text.trim(), ignoreCase = true) }
        ?: Presets.find { p -> p.words.any { " $it" in t } }
}

/** Icons that no ready-made category uses, to pick by hand. */
private val MoreIcons =
    listOf(
        "Phone" to PhosphorIcons.Fill.Phone,
        "Laptop" to PhosphorIcons.Fill.Laptop,
        "Television" to PhosphorIcons.Fill.Television,
        "Camera" to PhosphorIcons.Fill.Camera,
        "Envelope" to PhosphorIcons.Fill.Envelope,
        "Bed" to PhosphorIcons.Fill.Bed,
        "Armchair" to PhosphorIcons.Fill.Armchair,
        "Key" to PhosphorIcons.Fill.Key,
        "Buildings" to PhosphorIcons.Fill.Buildings,
        "Factory" to PhosphorIcons.Fill.Factory,
        "Baby" to PhosphorIcons.Fill.Baby,
        "Heart" to PhosphorIcons.Fill.Heart,
        "Barbell" to PhosphorIcons.Fill.Barbell,
        "Bicycle" to PhosphorIcons.Fill.Bicycle,
        "Motorcycle" to PhosphorIcons.Fill.Motorcycle,
        "Train" to PhosphorIcons.Fill.Train,
        "Drop" to PhosphorIcons.Fill.Drop,
        "Plant" to PhosphorIcons.Fill.Plant,
        "Tree" to PhosphorIcons.Fill.Tree,
        "Tractor" to PhosphorIcons.Fill.Tractor,
        "Cow" to PhosphorIcons.Fill.Cow,
        "Basket" to PhosphorIcons.Fill.Basket,
        "Carrot" to PhosphorIcons.Fill.Carrot,
        "Orange" to PhosphorIcons.Fill.Orange,
        "Cake" to PhosphorIcons.Fill.Cake,
        "Wine" to PhosphorIcons.Fill.Wine,
        "Cigarette" to PhosphorIcons.Fill.Cigarette,
        "Scissors" to PhosphorIcons.Fill.Scissors,
        "Umbrella" to PhosphorIcons.Fill.Umbrella,
        "Shield" to PhosphorIcons.Fill.Shield,
        "Users" to PhosphorIcons.Fill.Users,
        "Star" to PhosphorIcons.Fill.Star,
        "Tag" to PhosphorIcons.Fill.Tag,
        "Bell" to PhosphorIcons.Fill.Bell,
    )

/** Every icon a category can have, by the name it is saved under. */
val CategoryIcons: Map<String, ImageVector> =
    Presets.associate { it.name to it.icon } + MoreIcons + ("Receipt" to PhosphorIcons.Fill.Receipt)

/**
 * The looks people picked, by category name in lower case. [App] keeps it up to date, and Compose
 * redraws what reads it.
 */
var categoryLooks by mutableStateOf<Map<String, CategoryLook>>(emptyMap())

fun look(name: String) = categoryLooks[name.trim().lowercase()]

/** The icon picked for the category, else the one its name means. */
fun categoryIcon(name: String): ImageVector =
    CategoryIcons[look(name)?.icon] ?: preset(name)?.icon ?: PhosphorIcons.Fill.Receipt

/**
 * The colour picked for the category, else its name's own; a name not known keeps one steady
 * colour.
 */
fun categoryTint(name: String): Tint =
    Tints.getOrNull(look(name)?.tint ?: -1)
        ?: Tints[
            preset(name)?.tint ?: (name.trim().lowercase().hashCode().absoluteValue % Tints.size)]

/** A category for a shop or person seen for the first time, or null when nothing fits. */
fun guessCategory(who: String, kind: Kind): String? =
    when {
        who == ATM -> "Cash withdrawal"
        // Money back from a food app is a refund, not food.
        kind == Kind.IN -> preset(who)?.takeIf { it.offer == Kind.IN }?.name
        else -> preset(who)?.takeIf { it.offer != Kind.IN }?.name
    }

/**
 * The book's own categories for this side of the form, most used first, then ready-made ones it has
 * not used.
 */
fun categoryChoices(picks: List<QuickPick>, out: Boolean): List<QuickPick> {
    val own = picks.filter { (it.kind == Kind.IN) != out }
    val side = if (out) Kind.OUT else Kind.IN
    return own +
        Presets.filter { p ->
                p.offer == side && picks.none { it.name.equals(p.name, ignoreCase = true) }
            }
            .map { QuickPick(it.name, kind = side) }
}

/** A category's icon in its colour, or the [logo] of the shop. */
@Composable
fun CategoryDisc(name: String, size: Dp = 40.dp, logo: Int? = null) =
    categoryTint(name).let { IconDisc(categoryIcon(name), size, logo, it.ink, it.pale) }
