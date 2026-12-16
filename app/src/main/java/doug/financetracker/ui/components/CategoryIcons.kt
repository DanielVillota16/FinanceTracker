package doug.financetracker.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import doug.financetracker.R
import doug.financetracker.domain.model.Tag
import java.text.Normalizer

// Persistent keys are independent of locale, resource IDs and grid ordering.
internal data class Symbol(val key: String, val label: Int, val image: () -> ImageVector)

internal val symbols = listOf(
    Symbol("LocalCafe", R.string.symbol_localcafe) { Icons.Outlined.LocalCafe },
    Symbol("DirectionsCar", R.string.symbol_directionscar) { Icons.Outlined.DirectionsCar },
    Symbol("Restaurant", R.string.symbol_restaurant) { Icons.Outlined.Restaurant },
    Symbol("LocalGroceryStore", R.string.symbol_localgrocerystore) { Icons.Outlined.LocalGroceryStore },
    Symbol("Home", R.string.symbol_home) { Icons.Outlined.Home },
    Symbol("Payments", R.string.symbol_payments) { Icons.Outlined.Payments },
    Symbol("LocalPizza", R.string.symbol_localpizza) { Icons.Outlined.LocalPizza },
    Symbol("LunchDining", R.string.symbol_lunchdining) { Icons.Outlined.LunchDining },
    Symbol("BakeryDining", R.string.symbol_bakerydining) { Icons.Outlined.BakeryDining },
    Symbol("Icecream", R.string.symbol_icecream) { Icons.Outlined.Icecream },
    Symbol("LocalBar", R.string.symbol_localbar) { Icons.Outlined.LocalBar },
    Symbol("Fastfood", R.string.symbol_fastfood) { Icons.Outlined.Fastfood },
    Symbol("RamenDining", R.string.symbol_ramendining) { Icons.Outlined.RamenDining },
    Symbol("BreakfastDining", R.string.symbol_breakfastdining) { Icons.Outlined.BreakfastDining },
    Symbol("KebabDining", R.string.symbol_kebabdining) { Icons.Outlined.KebabDining },
    Symbol("Cake", R.string.symbol_cake) { Icons.Outlined.Cake },
    Symbol("LocalDrink", R.string.symbol_localdrink) { Icons.Outlined.LocalDrink },
    Symbol("WineBar", R.string.symbol_winebar) { Icons.Outlined.WineBar },
    Symbol("LocalDining", R.string.symbol_localdining) { Icons.Outlined.LocalDining },
    Symbol("DeliveryDining", R.string.symbol_deliverydining) { Icons.Outlined.DeliveryDining },
    Symbol("DirectionsBus", R.string.symbol_directionsbus) { Icons.Outlined.DirectionsBus },
    Symbol("Train", R.string.symbol_train) { Icons.Outlined.Train },
    Symbol("Subway", R.string.symbol_subway) { Icons.Outlined.Subway },
    Symbol("LocalTaxi", R.string.symbol_localtaxi) { Icons.Outlined.LocalTaxi },
    Symbol("Flight", R.string.symbol_flight) { Icons.Outlined.Flight },
    Symbol("TwoWheeler", R.string.symbol_twowheeler) { Icons.Outlined.TwoWheeler },
    Symbol("DirectionsBike", R.string.symbol_directionsbike) { Icons.Outlined.DirectionsBike },
    Symbol("ElectricScooter", R.string.symbol_electricscooter) { Icons.Outlined.ElectricScooter },
    Symbol("LocalGasStation", R.string.symbol_localgasstation) { Icons.Outlined.LocalGasStation },
    Symbol("LocalParking", R.string.symbol_localparking) { Icons.Outlined.LocalParking },
    Symbol("DirectionsBoat", R.string.symbol_directionsboat) { Icons.Outlined.DirectionsBoat },
    Symbol("LocalShipping", R.string.symbol_localshipping) { Icons.Outlined.LocalShipping },
    Symbol("CarRepair", R.string.symbol_carrepair) { Icons.Outlined.CarRepair },
    Symbol("Toll", R.string.symbol_toll) { Icons.Outlined.Toll },
    Symbol("Luggage", R.string.symbol_luggage) { Icons.Outlined.Luggage },
    Symbol("Hotel", R.string.symbol_hotel) { Icons.Outlined.Hotel },
    Symbol("BeachAccess", R.string.symbol_beachaccess) { Icons.Outlined.BeachAccess },
    Symbol("Landscape", R.string.symbol_landscape) { Icons.Outlined.Landscape },
    Symbol("Hiking", R.string.symbol_hiking) { Icons.Outlined.Hiking },
    Symbol("Apartment", R.string.symbol_apartment) { Icons.Outlined.Apartment },
    Symbol("Bed", R.string.symbol_bed) { Icons.Outlined.Bed },
    Symbol("Chair", R.string.symbol_chair) { Icons.Outlined.Chair },
    Symbol("Kitchen", R.string.symbol_kitchen) { Icons.Outlined.Kitchen },
    Symbol("Bathroom", R.string.symbol_bathroom) { Icons.Outlined.Bathroom },
    Symbol("LocalLaundryService", R.string.symbol_locallaundryservice) { Icons.Outlined.LocalLaundryService },
    Symbol("CleaningServices", R.string.symbol_cleaningservices) { Icons.Outlined.CleaningServices },
    Symbol("Construction", R.string.symbol_construction) { Icons.Outlined.Construction },
    Symbol("Handyman", R.string.symbol_handyman) { Icons.Outlined.Handyman },
    Symbol("Lightbulb", R.string.symbol_lightbulb) { Icons.Outlined.Lightbulb },
    Symbol("WaterDrop", R.string.symbol_waterdrop) { Icons.Outlined.WaterDrop },
    Symbol("LocalFireDepartment", R.string.symbol_localfiredepartment) { Icons.Outlined.LocalFireDepartment },
    Symbol("Wifi", R.string.symbol_wifi) { Icons.Outlined.Wifi },
    Symbol("Phone", R.string.symbol_phone) { Icons.Outlined.Phone },
    Symbol("Smartphone", R.string.symbol_smartphone) { Icons.Outlined.Smartphone },
    Symbol("Computer", R.string.symbol_computer) { Icons.Outlined.Computer },
    Symbol("Tv", R.string.symbol_tv) { Icons.Outlined.Tv },
    Symbol("Headphones", R.string.symbol_headphones) { Icons.Outlined.Headphones },
    Symbol("CameraAlt", R.string.symbol_cameraalt) { Icons.Outlined.CameraAlt },
    Symbol("Watch", R.string.symbol_watch) { Icons.Outlined.Watch },
    Symbol("Cloud", R.string.symbol_cloud) { Icons.Outlined.Cloud },
    Symbol("Print", R.string.symbol_print) { Icons.Outlined.Print },
    Symbol("ShoppingBag", R.string.symbol_shoppingbag) { Icons.Outlined.ShoppingBag },
    Symbol("Storefront", R.string.symbol_storefront) { Icons.Outlined.Storefront },
    Symbol("Checkroom", R.string.symbol_checkroom) { Icons.Outlined.Checkroom },
    Symbol("Diamond", R.string.symbol_diamond) { Icons.Outlined.Diamond },
    Symbol("CardGiftcard", R.string.symbol_cardgiftcard) { Icons.Outlined.CardGiftcard },
    Symbol("LocalOffer", R.string.symbol_localoffer) { Icons.Outlined.LocalOffer },
    Symbol("ContentCut", R.string.symbol_contentcut) { Icons.Outlined.ContentCut },
    Symbol("Spa", R.string.symbol_spa) { Icons.Outlined.Spa },
    Symbol("Soap", R.string.symbol_soap) { Icons.Outlined.Soap },
    Symbol("LocalHospital", R.string.symbol_localhospital) { Icons.Outlined.LocalHospital },
    Symbol("MedicalServices", R.string.symbol_medicalservices) { Icons.Outlined.MedicalServices },
    Symbol("Medication", R.string.symbol_medication) { Icons.Outlined.Medication },
    Symbol("Healing", R.string.symbol_healing) { Icons.Outlined.Healing },
    Symbol("Visibility", R.string.symbol_visibility) { Icons.Outlined.Visibility },
    Symbol("Psychology", R.string.symbol_psychology) { Icons.Outlined.Psychology },
    Symbol("FitnessCenter", R.string.symbol_fitnesscenter) { Icons.Outlined.FitnessCenter },
    Symbol("SportsSoccer", R.string.symbol_sportssoccer) { Icons.Outlined.SportsSoccer },
    Symbol("SportsBasketball", R.string.symbol_sportsbasketball) { Icons.Outlined.SportsBasketball },
    Symbol("SportsTennis", R.string.symbol_sportstennis) { Icons.Outlined.SportsTennis },
    Symbol("Pool", R.string.symbol_pool) { Icons.Outlined.Pool },
    Symbol("DirectionsRun", R.string.symbol_directionsrun) { Icons.Outlined.DirectionsRun },
    Symbol("SelfImprovement", R.string.symbol_selfimprovement) { Icons.Outlined.SelfImprovement },
    Symbol("Pets", R.string.symbol_pets) { Icons.Outlined.Pets },
    Symbol("ChildCare", R.string.symbol_childcare) { Icons.Outlined.ChildCare },
    Symbol("FamilyRestroom", R.string.symbol_familyrestroom) { Icons.Outlined.FamilyRestroom },
    Symbol("Favorite", R.string.symbol_favorite) { Icons.Outlined.Favorite },
    Symbol("People", R.string.symbol_people) { Icons.Outlined.People },
    Symbol("Celebration", R.string.symbol_celebration) { Icons.Outlined.Celebration },
    Symbol("VolunteerActivism", R.string.symbol_volunteeractivism) { Icons.Outlined.VolunteerActivism },
    Symbol("LocalFlorist", R.string.symbol_localflorist) { Icons.Outlined.LocalFlorist },
    Symbol("Park", R.string.symbol_park) { Icons.Outlined.Park },
    Symbol("School", R.string.symbol_school) { Icons.Outlined.School },
    Symbol("MenuBook", R.string.symbol_menubook) { Icons.Outlined.MenuBook },
    Symbol("Science", R.string.symbol_science) { Icons.Outlined.Science },
    Symbol("Translate", R.string.symbol_translate) { Icons.Outlined.Translate },
    Symbol("Work", R.string.symbol_work) { Icons.Outlined.Work },
    Symbol("Business", R.string.symbol_business) { Icons.Outlined.Business },
    Symbol("DesignServices", R.string.symbol_designservices) { Icons.Outlined.DesignServices },
    Symbol("Code", R.string.symbol_code) { Icons.Outlined.Code },
    Symbol("MusicNote", R.string.symbol_musicnote) { Icons.Outlined.MusicNote },
    Symbol("Movie", R.string.symbol_movie) { Icons.Outlined.Movie },
    Symbol("Theaters", R.string.symbol_theaters) { Icons.Outlined.Theaters },
    Symbol("SportsEsports", R.string.symbol_sportsesports) { Icons.Outlined.SportsEsports },
    Symbol("Casino", R.string.symbol_casino) { Icons.Outlined.Casino },
    Symbol("Palette", R.string.symbol_palette) { Icons.Outlined.Palette },
    Symbol("ConfirmationNumber", R.string.symbol_confirmationnumber) { Icons.Outlined.ConfirmationNumber },
    Symbol("Subscriptions", R.string.symbol_subscriptions) { Icons.Outlined.Subscriptions },
    Symbol("AccountBalance", R.string.symbol_accountbalance) { Icons.Outlined.AccountBalance },
    Symbol("CreditCard", R.string.symbol_creditcard) { Icons.Outlined.CreditCard },
    Symbol("AccountBalanceWallet", R.string.symbol_accountbalancewallet) { Icons.Outlined.AccountBalanceWallet },
    Symbol("Savings", R.string.symbol_savings) { Icons.Outlined.Savings },
    Symbol("CurrencyExchange", R.string.symbol_currencyexchange) { Icons.Outlined.CurrencyExchange },
    Symbol("TrendingUp", R.string.symbol_trendingup) { Icons.Outlined.TrendingUp },
    Symbol("AttachMoney", R.string.symbol_attachmoney) { Icons.Outlined.AttachMoney },
    Symbol("ReceiptLong", R.string.symbol_receiptlong) { Icons.Outlined.ReceiptLong },
    Symbol("Calculate", R.string.symbol_calculate) { Icons.Outlined.Calculate },
    Symbol("Shield", R.string.symbol_shield) { Icons.Outlined.Shield },
    Symbol("Key", R.string.symbol_key) { Icons.Outlined.Key },
    Symbol("Event", R.string.symbol_event) { Icons.Outlined.Event },
    Symbol("Schedule", R.string.symbol_schedule) { Icons.Outlined.Schedule },
    Symbol("Star", R.string.symbol_star) { Icons.Outlined.Star },
    Symbol("Category", R.string.symbol_category) { Icons.Outlined.Category },
)

private val byKey = symbols.associateBy { it.key }
internal val LocalCategoryIcons = compositionLocalOf<Map<Long, String>> { emptyMap() }

internal fun String.foldName() = Normalizer.normalize(lowercase().trim(), Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"), "")

internal fun suggestedIcon(name: String) = when (name.foldName()) {
    "comida", "comidas", "alimentacion", "cafeteria", "cafe", "food", "coffee", "restaurantes", "meals" -> "LocalCafe"
    "car", "carro", "transporte", "transport", "transportation", "uber", "didi" -> "DirectionsCar"
    "house", "home", "hogar", "casa", "arriendo", "rent" -> "Home"
    "mercado", "groceries", "supermercado" -> "LocalGroceryStore"
    "shopping", "compras" -> "ShoppingBag"
    "pets", "mascotas" -> "Pets"
    "salary", "sueldo", "salario", "nomina" -> "AttachMoney"
    "health", "salud" -> "MedicalServices"
    "music", "musica" -> "MusicNote"
    "viajes", "travel" -> "Flight"
    "servicios", "utilities" -> "ReceiptLong"
    else -> "Category"
}

@Composable
internal fun Tag.symbol() = byKey[LocalCategoryIcons.current[id]] ?: byKey.getValue(suggestedIcon(name))

@Composable
internal fun CategoryIcon(tag: Tag) {
    val symbol = tag.symbol()
    Icon(symbol.image(), stringResource(symbol.label), Modifier.size(19.dp))
}
