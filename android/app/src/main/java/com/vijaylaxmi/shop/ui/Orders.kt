package com.vijaylaxmi.shop.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.vijaylaxmi.shop.ApiError
import com.vijaylaxmi.shop.BuildConfig
import com.vijaylaxmi.shop.Order
import com.vijaylaxmi.shop.OrderItem
import com.vijaylaxmi.shop.ReceiptText
import com.vijaylaxmi.shop.Screen
import com.vijaylaxmi.shop.dateOf
import com.vijaylaxmi.shop.day
import com.vijaylaxmi.shop.qrBitmap
import com.vijaylaxmi.shop.receiptBitmap
import com.vijaylaxmi.shop.rupees
import com.vijaylaxmi.shop.saveToPhotos
import com.vijaylaxmi.shop.showAddress
import com.vijaylaxmi.shop.stepsOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val PAGE = 10
const val MAP = "https://www.google.com/maps/search/?api=1&query=Vijay+Laxmi+Oil+and+Flour+Mill+New+Market+Patratu+829119"

/** The signed-in customer's orders; null while they load. */
private class Orders(val list: List<Order>?, val error: String, val reload: () -> Unit)

@Composable
private fun rememberOrders(): Orders {
    val store = LocalStore.current
    var list by remember { mutableStateOf<List<Order>?>(null) }
    var error by remember { mutableStateOf("") }
    var version by remember { mutableStateOf(0) }
    LaunchedEffect(store.user?.id, version) {
        if (store.user == null) return@LaunchedEffect
        try {
            list = store.io { orders() }
            error = ""
        } catch (e: ApiError) {
            error = e.message.orEmpty()
        }
    }
    return Orders(list, error) { version++ }
}

@Composable
fun OrdersScreen() {
    val store = LocalStore.current
    if (store.user == null) {
        Page { item { Empty(t("signInFirst"), t("signIn")) { store.open(Screen.Auth()) } } }
        return
    }
    val orders = rememberOrders()
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    var limit by rememberSaveable { mutableStateOf(PAGE) }
    val all = orders.list
    val (active, past) = all.orEmpty().partition { it.onTheWay }
    val tab = picked ?: if (active.isNotEmpty()) "activeOrders" else "pastOrders"
    val shown = if (tab == "activeOrders") active else past

    Page {
        item { Title(t("myOrders")) }
        if (orders.error.isNotEmpty()) item {
            ErrorText(orders.error)
            LineButton(t("retry")) { orders.reload() }
        }
        when {
            all == null -> if (orders.error.isEmpty()) item { Loading(t("loading")) }
            all.isEmpty() -> item { Empty(t("noOrders"), t("startShopping")) { store.tab(Screen.Shop) } }
            else -> {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for ((key, count) in listOf("activeOrders" to active.size, "pastOrders" to past.size)) {
                            FilterChip(tab == key, { picked = key; limit = PAGE }, { Text("${t(key)} ($count)") })
                        }
                    }
                }
                if (shown.isEmpty()) item { Empty(t("noneHere")) }
                // Under the date each was placed, newest first.
                for ((date, group) in shown.take(limit).groupBy { dateOf(it.created) }) {
                    item(key = "date-$date") { Heading(day(date, store.hindi)) }
                    items(group, key = { it.id }) { OrderRow(it) }
                }
                if (shown.size > limit) item { LineButton(t("showMore"), Modifier.fillMaxWidth()) { limit += PAGE } }
            }
        }
    }
}

@Composable
private fun OrderRow(order: Order) {
    val store = LocalStore.current
    val first = order.items.firstOrNull()
    val summary = first?.let {
        "${store.local(it.name, it.nameHi)} × ${it.qty}" + if (order.items.size > 1) " +${order.items.size - 1} ${t("more")}" else ""
    }.orEmpty()
    Panel(onClick = { store.open(Screen.OrderDetail(order.number)) }) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("#${order.number}", fontWeight = FontWeight.Bold)
                    Pill(t(order.status))
                }
                Note("${t(order.method)} · $summary")
            }
            Text(rupees(order.total), fontWeight = FontWeight.Bold)
            Note("›")
        }
    }
}

@Composable
fun OrderScreen(screen: Screen.OrderDetail) {
    val store = LocalStore.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val orders = rememberOrders()
    val order = orders.list?.find { it.number == screen.number }
    var asking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(false) }

    Page {
        item { Title(t("orderDetails")) }
        if (screen.placed) item { Panel { Text("✓ ${t("placed")}", fontWeight = FontWeight.Bold) } }
        if (orders.error.isNotEmpty()) item {
            ErrorText(orders.error)
            LineButton(t("retry")) { orders.reload() }
        }
        if (order == null) {
            if (orders.error.isEmpty()) item { if (orders.list == null) Loading(t("loading")) else Empty(t("noneHere")) }
            return@Page
        }

        val delivery = order.delivery
        val subtitle = "${store.t(order.method)} · ${day(order.created, store.hindi)}"
        val facts = buildList {
            if (!order.cancelled) {
                add(store.t("when") to if (delivery) "${day(order.deliveryDate, store.hindi)}, 7–8 PM" else store.t("hours"))
            }
            add(store.t("where") to if (delivery) showAddress(order.address) else store.t("atMill"))
            add(store.t("customer") to "${order.name} · ${order.phone}")
            add(store.t("payment") to store.t(if (delivery) "cod" else "codPickup"))
        }
        // The fee and discount are listed with the items, so the saved picture has them too.
        val lines = order.items.map { "${store.local(it.name, it.nameHi)}, ${it.weight} × ${it.qty}" to rupees(it.price * it.qty) } +
            listOfNotNull(
                (store.t("discount") to "−${rupees(order.discount)}").takeIf { order.discount > 0 },
                (store.t("deliveryFee") to rupees(order.fee)).takeIf { order.fee > 0 },
            )
        val total = store.t(if (order.status == "delivered" || order.cancelled) "total" else "toPay") to rupees(order.total)
        val code = "${BuildConfig.SHOP_URL}/admin?order=${order.number}"

        item {
            Panel {
                Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
                    Text("Vijay Laxmi Oil & Flour Mill", fontWeight = FontWeight.Bold)
                    Note(subtitle)
                    if (!order.cancelled) {
                        val qr = remember(code) { qrBitmap(code, 600).asImageBitmap() }
                        Image(qr, t("order") + " #${order.number}", Modifier.widthIn(max = 220.dp).fillMaxWidth().aspectRatio(1f))
                    }
                    Text("${t("order")} #${order.number}", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Pill(t(order.status))
                }
            }
        }
        item {
            Panel {
                if (!order.cancelled) {
                    val steps = stepsOf(order)
                    val reached = steps.indexOf(order.status)
                    LinearProgressIndicator(
                        { (reached + 1f) / steps.size }, Modifier.fillMaxWidth(),
                        color = Mustard, trackColor = MaterialTheme.colorScheme.outlineVariant,
                        drawStopIndicator = {},
                    )
                    Note(steps.joinToString("  →  ") { store.t(it) })
                }
                for ((label, value) in facts) {
                    Column {
                        Note(label)
                        Text(value)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                for ((name, amount) in lines) SumRow(name, amount)
                SumRow(total.first, total.second, bold = true)
                if (order.notes.isNotEmpty()) Note(order.notes)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                fun save() = scope.launch {
                    error = ""
                    saved = false
                    try {
                        withContext(Dispatchers.IO) {
                            val receipt = ReceiptText(subtitle, code.takeUnless { order.cancelled }, "${store.t("order")} #${order.number}", facts, lines, total)
                            saveToPhotos(context, receiptBitmap(receipt), "vijay-laxmi-order-${order.number}-${System.currentTimeMillis()}.png")
                        }
                        saved = true
                    } catch (e: Exception) {
                        error = store.t("imageFailed")
                    }
                }
                val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                    if (granted) save() else error = store.t("imageFailed")
                }
                if (!order.cancelled) GoButton(t("saveImage"), Modifier.fillMaxWidth()) {
                    val permission = Manifest.permission.WRITE_EXTERNAL_STORAGE
                    if (Build.VERSION.SDK_INT >= 29 || ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
                        save()
                    } else {
                        ask.launch(permission)
                    }
                }
                if (saved) Note(t("imageSaved"))
                if (!delivery && !order.cancelled) LineButton(t("directions"), Modifier.fillMaxWidth()) { context.view(MAP) }
                if (order.status == "pending") {
                    if (asking) Panel {
                        Text("${t("cancelAsk")} #${order.number}?", fontWeight = FontWeight.Bold)
                        Note(t("cancelNote"))
                        LineButton(t("yesCancel"), Modifier.fillMaxWidth(), danger = true) {
                            asking = false
                            error = ""
                            scope.launch {
                                try {
                                    store.io { cancelOrder(order.id) }
                                    store.loadProducts()
                                } catch (e: ApiError) {
                                    error = e.message.orEmpty()
                                }
                                orders.reload()
                            }
                        }
                        LineButton(t("keepOrder"), Modifier.fillMaxWidth()) { asking = false }
                    } else {
                        LineButton(t("cancelOrder"), Modifier.fillMaxWidth(), danger = true) { asking = true }
                    }
                }
                ErrorText(error)
            }
        }
        if (order.status == "delivered") items(order.items, key = { "review-${it.id}" }) { ItemReview(it) }
    }
}

/** Rating one item of a delivered order. Writing again replaces the earlier review. */
@Composable
private fun ItemReview(item: OrderItem) {
    val store = LocalStore.current
    val scope = rememberCoroutineScope()
    var open by rememberSaveable { mutableStateOf(false) }
    var posted by remember { mutableStateOf(false) }
    var rating by rememberSaveable { mutableStateOf(5) }
    var words by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun start() {
        open = !open
        posted = false
        error = ""
        if (!open) return
        busy = true
        scope.launch {
            try {
                store.io { reviews(item.id) }.find { it.mine }?.let {
                    rating = it.rating
                    words = it.text
                }
            } catch (e: ApiError) {
                error = e.message.orEmpty()
            }
            busy = false
        }
    }

    Panel {
        Text("${store.local(item.name, item.nameHi)}, ${item.weight}", fontWeight = FontWeight.SemiBold)
        LineButton(t("writeReview"), Modifier.fillMaxWidth()) { start() }
        if (posted) Text("✓ ${t("reviewPosted")}")
        if (open) {
            Note(t("yourRating"))
            Row {
                for (n in 1..5) LinkButton(if (n <= rating) "★" else "☆") { rating = n }
            }
            OutlinedTextField(words, { words = it.take(500) }, Modifier.fillMaxWidth(), label = { Text(t("yourReview")) }, minLines = 3, shape = Rounded)
            GoButton(t("postReview"), Modifier.fillMaxWidth(), enabled = !busy) {
                busy = true
                error = ""
                scope.launch {
                    try {
                        store.io { saveReview(item.id, rating, words) }
                        open = false
                        posted = true
                    } catch (e: ApiError) {
                        error = e.message.orEmpty()
                    }
                    busy = false
                }
            }
        }
        ErrorText(error)
    }
}
