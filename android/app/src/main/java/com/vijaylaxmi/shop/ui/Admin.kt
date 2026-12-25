package com.vijaylaxmi.shop.ui

import java.util.Locale
import java.util.Date
import java.text.SimpleDateFormat
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vijaylaxmi.shop.Api
import com.vijaylaxmi.shop.ApiError
import com.vijaylaxmi.shop.Category
import com.vijaylaxmi.shop.Customer
import com.vijaylaxmi.shop.Order
import com.vijaylaxmi.shop.Product
import com.vijaylaxmi.shop.Screen
import com.vijaylaxmi.shop.dateOf
import com.vijaylaxmi.shop.day
import com.vijaylaxmi.shop.nextStatus
import com.vijaylaxmi.shop.rupees
import com.vijaylaxmi.shop.showAddress
import com.vijaylaxmi.shop.stepsOf
import com.vijaylaxmi.shop.suggestPassword
import kotlinx.coroutines.launch

// The mill's own screens, in English like the website's.

private const val PAGE = 20
const val LOW_STOCK = 10

/** What the server last sent; `value` is null while it loads. */
class Loaded<T>(val value: T?, val error: String, val reload: () -> Unit, val updated: Long = 0)

@Composable
fun <T> rememberLoaded(load: Api.() -> T): Loaded<T> {
    val store = LocalStore.current
    var value by remember { mutableStateOf<T?>(null) }
    var error by remember { mutableStateOf("") }
    var version by remember { mutableStateOf(0) }
    var updated by remember { mutableStateOf(0L) }
    LaunchedEffect(store.user?.id, version) {
        if (store.user?.isAdmin != true) return@LaunchedEffect
        try {
            value = store.io(load)
            error = ""
            updated = System.currentTimeMillis()
        } catch (e: ApiError) {
            error = e.message.orEmpty()
        }
    }
    return Loaded(value, error, { version++ }, updated)
}

/** A title with Refresh beside it, then the screen; only the admin gets past. */
@Composable
fun AdminPage(title: String, reload: (() -> Unit)? = null, error: String = "", updated: Long = 0, content: LazyListScope.() -> Unit) {
    val store = LocalStore.current
    Page {
        if (store.user?.isAdmin != true) {
            item { Empty(t("signInFirst"), t("signIn")) { store.open(Screen.Auth()) } }
            return@Page
        }
        item {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Title(title, Modifier.weight(1f))
                    if (reload != null) OutlinedIconButton(reload, Modifier.size(40.dp), shape = Rounded) {
                        Icon(RefreshArrow, "Refresh", Modifier.size(20.dp))
                    }
                }
                if (updated > 0) Note("Updated " + SimpleDateFormat("h:mm:ss a", Locale("en", "IN")).format(Date(updated)))
            }
        }
        if (error.isNotEmpty()) item {
            ErrorText(error)
            if (reload != null) LineButton("Try again", onClick = reload)
        }
        content()
    }
}

/* ── Orders ────────────────────────────────────────────────────────── */

@Composable
fun AdminOrdersScreen() {
    val store = LocalStore.current
    val orders = rememberLoaded { adminOrders() }
    LaunchedEffect(store.newestOrder) { if (store.newestOrder > 0) orders.reload() }
    var picked by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var limit by rememberSaveable { mutableStateOf(PAGE) }
    val all = orders.value
    val (active, past) = all.orEmpty().partition { it.onTheWay }
    val showActive = picked ?: active.isNotEmpty()
    val shown = if (showActive) active else past

    AdminPage("Orders", orders.reload, orders.error, orders.updated) {
        when {
            all == null -> if (orders.error.isEmpty()) item { Loading("Loading") }
            all.isEmpty() -> item { Empty("No orders yet.") }
            else -> {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(showActive, { picked = true; limit = PAGE }, { Text("Active (${active.size})") })
                        FilterChip(!showActive, { picked = false; limit = PAGE }, { Text("Past (${past.size})") })
                    }
                }
                if (shown.isEmpty()) item { Empty("No orders here.") }
                for ((date, group) in shown.take(limit).groupBy { dateOf(it.created) }) {
                    item(key = "date-$date") { Heading(day(date, store.hindi)) }
                    items(group, key = { it.id }) { AdminOrderRow(it) }
                }
                if (shown.size > limit) item { LineButton("Show more", Modifier.fillMaxWidth()) { limit += PAGE } }
            }
        }
    }
}

@Composable
private fun AdminOrderRow(order: Order) {
    val store = LocalStore.current
    val first = order.items.firstOrNull()
    val more = if (order.items.size > 1) " +${order.items.size - 1} more" else ""
    Panel(onClick = { store.open(Screen.AdminOrder(order.number)) }) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("#${order.number}", fontWeight = FontWeight.Bold)
                    Pill(t(order.status))
                }
                Note("${order.name} · ${t(order.method)}")
                if (first != null) Note("${first.name} × ${first.qty}$more")
            }
            Text(rupees(order.total), fontWeight = FontWeight.Bold)
            Note("›")
        }
    }
}

@Composable
private fun Named(label: String, value: String) = Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Note(label, Modifier.width(104.dp).alignByBaseline())
    Text(value, Modifier.weight(1f).alignByBaseline())
}

private val MOVE = mapOf(
    "confirmed" to "Confirm", "out_for_delivery" to "Send out",
    "ready" to "Ready for pickup", "delivered" to "Mark completed",
)

@Composable
fun AdminOrderScreen(number: Int) {
    val store = LocalStore.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val orders = rememberLoaded { adminOrders() }
    val order = orders.value?.find { it.number == number }
    var asking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun move(status: String) {
        asking = false
        error = ""
        busy = true
        scope.launch {
            try {
                store.io { setStatus(order!!.id, status) }
                store.loadProducts() // cancelling puts stock back
            } catch (e: ApiError) {
                error = e.message.orEmpty()
            }
            orders.reload()
            busy = false
        }
    }

    AdminPage("Order #$number", orders.reload, orders.error, orders.updated) {
        if (order == null) {
            if (orders.error.isEmpty()) item { if (orders.value == null) Loading("Loading") else Empty("No order #$number.") }
            return@AdminPage
        }
        item {
            Panel {
                Pill(t(order.status))
                if (!order.cancelled) Note(stepsOf(order).joinToString("  →  ") { store.t(it) })
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                for (item in order.items) SumRow("${item.name}, ${item.weight} ×\u00a0${item.qty}", rupees(item.price * item.qty))
                ChargeRows(order.fee, order.discount, "Delivery fee", "Discount")
                SumRow("Total", rupees(order.total), bold = true)
                Note("${day(order.created, store.hindi)} · ${t(order.method)}")
                if (order.delivery && order.deliveryDate.isNotEmpty()) Note("Deliver ${day(order.deliveryDate, store.hindi)}, 7–8 PM")
            }
        }
        item {
            Panel {
                Heading("Customer details")
                Named("Full name", order.name)
                Named("Phone number", order.phone)
                if (order.delivery) Named("Address", showAddress(order.address))
                if (order.notes.isNotEmpty()) Note(order.notes)
                LineButton("Call ${order.phone}", Modifier.fillMaxWidth()) { context.view("tel:${order.phone}") }
            }
        }
        val next = nextStatus(order)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ErrorText(error)
                if (next != null) {
                    if (asking) Panel {
                        Text("Cancel order #$number?", fontWeight = FontWeight.Bold)
                        Note("This cannot be undone.")
                        LineButton("Yes, cancel it", Modifier.fillMaxWidth(), enabled = !busy, danger = true) { move("cancelled") }
                        LineButton("Keep order", Modifier.fillMaxWidth()) { asking = false }
                    } else {
                        GoButton(MOVE.getValue(next), Modifier.fillMaxWidth(), enabled = !busy) { move(next) }
                        LineButton("Cancel order", Modifier.fillMaxWidth(), enabled = !busy, danger = true) { asking = true }
                    }
                }
            }
        }
    }
}

/* ── Products ──────────────────────────────────────────────────────── */

private class Filter(val id: String, val label: String, val matches: (Product) -> Boolean)

private fun filtersFor(categories: List<Category>) = listOf(Filter("all", "All") { true }) +
    categories.map { c -> Filter(c.id, c.name) { it.category == c.id } } +
    Filter("low", "Low stock") { it.stock <= LOW_STOCK } +
    Filter("hidden", "Hidden") { !it.active }

@Composable
fun AdminProductsScreen() {
    val store = LocalStore.current
    val scope = rememberCoroutineScope()
    val products = rememberLoaded { adminProducts() }
    var filter by rememberSaveable { mutableStateOf("all") }
    var search by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf("") }
    val filters = filtersFor(store.categories)
    val chosen = filters.find { it.id == filter } ?: filters.first()
    val all = products.value
    val listed = all.orEmpty().filter {
        chosen.matches(it) && "${it.name} ${it.nameHi} ${it.weight}".contains(search.trim(), ignoreCase = true)
    }

    fun show(product: Product) {
        busy = product.id
        error = ""
        scope.launch {
            try {
                store.io { saveProduct(product.copy(active = !product.active)) }
                store.loadProducts()
            } catch (e: ApiError) {
                error = e.message.orEmpty()
            }
            products.reload()
            busy = ""
        }
    }

    AdminPage("Products", { products.reload(); store.loadProducts() }, products.error, products.updated) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LineButton("Categories", Modifier.height(40.dp)) { store.open(Screen.AdminCategories) }
                GoButton("+ Add product", Modifier.height(40.dp)) { store.open(Screen.AdminProduct("")) }
            }
        }
        if (all == null) {
            if (products.error.isEmpty()) item { Loading("Loading") }
            return@AdminPage
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (f in filters) {
                    FilterChip(chosen.id == f.id, { filter = f.id }, { Text("${f.label} (${all.count(f.matches)})") })
                }
            }
        }
        item { Field("Search products", search, { search = it }, 80) }
        item { ErrorText(error) }
        if (listed.isEmpty()) item { Empty("No products match.") }
        items(listed, key = { it.id }) { product ->
            Panel(onClick = { store.open(Screen.AdminProduct(product.id)) }) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    ProductPicture(product.image, product.category, product.name, Modifier.size(64.dp), padding = 4.dp)
                    Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                        Text(product.name, fontWeight = FontWeight.SemiBold, maxLines = 2)
                        Note("${product.weight} · ${rupees(product.price)}")
                        Text(
                            when {
                                product.stock == 0 -> "Out of stock"
                                product.stock <= LOW_STOCK -> "Only ${product.stock} left"
                                else -> "${product.stock} in stock"
                            },
                            fontSize = 14.sp,
                            color = if (product.stock <= LOW_STOCK) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        product.active, { show(product) },
                        Modifier.semantics { contentDescription = "Show ${product.name} ${product.weight} in the shop" },
                        enabled = busy != product.id,
                    )
                }
            }
        }
    }
}

/* ── Customers ─────────────────────────────────────────────────────── */

@Composable
fun AdminCustomersScreen() {
    val store = LocalStore.current
    val customers = rememberLoaded { customers() }
    var search by rememberSaveable { mutableStateOf("") }
    var limit by rememberSaveable { mutableStateOf(PAGE) }
    val all = customers.value
    val listed = all.orEmpty().filter { "${it.name} ${it.phone}".contains(search.trim(), ignoreCase = true) }

    AdminPage("Customers", customers.reload, customers.error, customers.updated) {
        when {
            all == null -> if (customers.error.isEmpty()) item { Loading("Loading") }
            all.isEmpty() -> item { Empty("No customers yet.") }
            else -> {
                item { Field("Search name or phone", search, { search = it; limit = PAGE }, 120) }
                if (listed.isEmpty()) item { Empty("No customers match.") }
                items(listed.take(limit), key = { it.id }) { CustomerRow(it) }
                if (listed.size > limit) item { LineButton("Show more", Modifier.fillMaxWidth()) { limit += PAGE } }
            }
        }
    }
}

@Composable
private fun CustomerRow(customer: Customer) {
    val store = LocalStore.current
    Panel(onClick = { store.open(Screen.AdminPassword(customer.id)) }) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(customer.name, fontWeight = FontWeight.SemiBold)
                Note(customer.phone)
            }
            Note("New password ›")
        }
    }
}

/** A customer who forgot theirs calls the mill, and the admin sets a new one. */
@Composable
fun AdminPasswordScreen(id: String) {
    val store = LocalStore.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val customers = rememberLoaded { customers() }
    val person = customers.value?.find { it.id == id }
    var password by rememberSaveable { mutableStateOf(suggestPassword()) }
    var done by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun save() {
        error = if (password.length < 8) "At least 8 characters." else ""
        if (error.isNotEmpty()) return
        busy = true
        scope.launch {
            try {
                store.io { resetPassword(id, password) }
                done = true
            } catch (e: ApiError) {
                error = e.message.orEmpty()
            }
            busy = false
        }
    }

    AdminPage(if (done) "Password changed" else "New password", error = customers.error) {
        if (person == null) {
            if (customers.error.isEmpty()) item { if (customers.value == null) Loading("Loading") else Empty("No such customer.") }
            return@AdminPage
        }
        item {
            Column {
                Heading(person.name)
                Note(person.phone)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (done) {
                    Text("Tell them this password. It is not shown again.")
                    Text(password, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Note("They are signed out on all devices, and can change this on their Account page.")
                    GoButton("Done", Modifier.fillMaxWidth()) { store.back() }
                } else {
                    Note("Check it is really them: call back on the number on their account.")
                    LineButton("Call ${person.phone}", Modifier.fillMaxWidth()) { context.view("tel:${person.phone}") }
                    Field("New password", password, { password = it }, 200)
                    LinkButton("Suggest another") { password = suggestPassword() }
                    ErrorText(error)
                    GoButton("Set password", Modifier.fillMaxWidth(), enabled = !busy) { save() }
                }
            }
        }
    }
}
