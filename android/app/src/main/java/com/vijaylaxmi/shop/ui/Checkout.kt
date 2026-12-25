package com.vijaylaxmi.shop.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.vijaylaxmi.shop.Address
import com.vijaylaxmi.shop.ApiError
import com.vijaylaxmi.shop.LOCATION_PERMISSIONS
import com.vijaylaxmi.shop.MAX_QTY
import com.vijaylaxmi.shop.OrderDraft
import com.vijaylaxmi.shop.Position
import com.vijaylaxmi.shop.Screen
import com.vijaylaxmi.shop.cartItems
import com.vijaylaxmi.shop.currentPosition
import com.vijaylaxmi.shop.lookUpArea
import com.vijaylaxmi.shop.rupees
import com.vijaylaxmi.shop.showAddress
import com.vijaylaxmi.shop.validName
import com.vijaylaxmi.shop.validPhone
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun CartScreen() {
    val store = LocalStore.current
    val items = cartItems(store.cart, store.products)
    Page {
        item { Title(t("cartTitle")) }
        when {
            !store.loaded && store.loadError.isNotEmpty() -> item { Empty(store.loadError, t("retry")) { store.loadProducts() } }
            !store.loaded -> item { Loading(t("loading")) }
            items.isEmpty() -> item { Empty(t("cartEmpty"), t("startShopping")) { store.tab(Screen.Shop) } }
            else -> {
                items(items, key = { it.first.id }) { (line, product) ->
                    val name = store.local(product.name, product.nameHi)
                    Panel {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ProductPicture(product.image, product.category, name, Modifier.width(68.dp).height(92.dp), 4.dp)
                            Column(Modifier.weight(1f)) {
                                Text(name, fontWeight = FontWeight.SemiBold)
                                Note("${product.weight} · ${rupees(product.price)}")
                                TextButton({ store.setCartQty(product.id, 0) }) { Text(t("remove")) }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Stepper(line.qty, minOf(product.stock, MAX_QTY), { store.setCartQty(product.id, it) })
                            Text(rupees(product.price * line.qty), fontWeight = FontWeight.Bold)
                        }
                    }
                }
                item {
                    // Shown as a delivery, which is what checkout starts with.
                    val subtotal = items.sumOf { it.first.qty * it.second.price }
                    val sum = store.content.fees.of(subtotal, delivery = true)
                    Panel {
                        if (sum.total != subtotal) SumRow(t("subtotal"), rupees(subtotal))
                        ChargeRows(sum.fee, sum.discount, t("deliveryFee"), t("discount"))
                        SumRow(t("total"), rupees(sum.total), bold = true)
                        store.content.fees.nudge(subtotal, delivery = true)?.let { (key, more) ->
                            Text(t(key).replace("{x}", rupees(more)), fontWeight = FontWeight.SemiBold)
                        }
                        Note(t("cartNote"))
                        GoButton(t("checkout"), Modifier.fillMaxWidth()) {
                            store.open(if (store.user == null) Screen.Auth(next = Screen.Checkout) else Screen.Checkout)
                        }
                    }
                }
            }
        }
    }
}

/** The address boxes, with a button that fills what it can from the phone's location. */
@Composable
fun AddressFields(address: Address, onChange: (Address) -> Unit, onPosition: (Position?) -> Unit = {}, status: @Composable (() -> Unit)? = null) {
    val store = LocalStore.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var finding by remember { mutableStateOf(false) }
    var tried by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }
    // The position arrives later, so the latest typed address is read then.
    val latest by androidx.compose.runtime.rememberUpdatedState(address)

    fun say(key: String, bad: Boolean) {
        message = key
        failed = bad
    }

    fun locate() = scope.launch {
        finding = true
        say("", false)
        onPosition(null)
        val position = currentPosition(context)
        if (position == null) {
            say("locationUnavailable", true)
        } else {
            onPosition(position)
            if (position.accuracy > store.content.mill.maxErrorMetres) {
                if (status == null) say("locationRough", true)
            } else {
                try {
                    val (area, pincode) = lookUpArea(position, store.hindi)
                    // What the customer typed stays; only empty boxes are filled.
                    onChange(latest.copy(area = latest.area.ifEmpty { area.take(120) }, pincode = latest.pincode.ifEmpty { pincode }))
                    say("filled", false)
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    say("lookupFailed", false)
                }
            }
        }
        finding = false
        tried = true
    }

    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) locate() else say("locationBlocked", true)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Heading(t("address"))
        LineButton(t(if (finding) "locating" else if (tried) "locateAgain" else "useLocation"), Modifier.fillMaxWidth(), enabled = !finding) {
            ask.launch(LOCATION_PERMISSIONS)
        }
        if (!failed) status?.invoke()
        if (message.isNotEmpty()) {
            if (failed) ErrorText(t(message)) else Note(t(message))
        }
        Field(t("house"), address.house, { onChange(address.copy(house = it)) }, 80)
        Field(t("area"), address.area, { onChange(address.copy(area = it)) }, 120)
        Field(t("landmark"), address.landmark, { onChange(address.copy(landmark = it)) }, 80)
        Field(t("pincode"), address.pincode, { onChange(address.copy(pincode = it.filter(Char::isDigit))) }, 6, KeyboardType.Number)
        Note("${t("lookupBy")} © OpenStreetMap")
    }
}

@Composable
private fun Choice(title: String, note: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) = Panel {
    Row(Modifier.fillMaxWidth().selectable(selected, enabled, onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, null, enabled = enabled)
        Column(Modifier.padding(start = 12.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            if (note.isNotEmpty()) Note(note)
        }
    }
}

private val STEPS = listOf("stepDetails", "payment", "stepConfirm")
private val NEXT = listOf("continuePay", "reviewOrder", "place")

@Composable
fun CheckoutScreen() {
    val store = LocalStore.current
    val scope = rememberCoroutineScope()
    val user = store.user
    if (user == null) {
        Page { item { Empty(t("signInFirst"), t("signIn")) { store.replace(Screen.Auth(next = Screen.Checkout)) } } }
        return
    }
    val items = cartItems(store.cart, store.products)

    var step by rememberSaveable { mutableStateOf(1) }
    var method by rememberSaveable { mutableStateOf("delivery") }
    var name by rememberSaveable { mutableStateOf(user.name) }
    var phone by rememberSaveable { mutableStateOf(user.phone) }
    var notes by rememberSaveable { mutableStateOf("") }
    var address by remember { mutableStateOf(Address.parse(user.address)) }
    var position by remember { mutableStateOf<Position?>(null) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    val mill = store.content.mill
    val rough = position?.let { it.accuracy > mill.maxErrorMetres } == true
    val metres = position?.let(mill::metresTo) ?: 0.0
    val inRange = position != null && !rough && metres <= mill.rangeMetres
    val delivery = method == "delivery"
    val payment = t(if (delivery) "cod" else "codPickup")

    fun go(to: Int) {
        step = to
        error = ""
    }
    BackHandler(enabled = step > 1) { go(step - 1) }

    fun next() {
        error = when {
            step == 1 && !validName(name) -> store.t("nameRule")
            step == 1 && !validPhone(phone) -> store.t("phoneRule")
            step == 1 && delivery && !address.complete ->
                "${store.t("address")}: ${store.t("house")}, ${store.t("area")}, ${store.t("pincode")}"
            delivery && !inRange -> store.t("locationNeeded")
            else -> ""
        }
        if (error.isNotEmpty()) return
        if (step < STEPS.size) return go(step + 1)
        busy = true
        scope.launch {
            try {
                val order = store.io {
                    placeOrder(OrderDraft(method, name, phone, address.join(), notes, position.takeIf { delivery }, items.map { it.first }))
                }
                store.tab(Screen.Account)
                store.clearCart()
                store.open(Screen.Orders)
                store.open(Screen.OrderDetail(order.number, placed = true))
            } catch (e: ApiError) {
                error = e.message.orEmpty()
            }
            store.loadProducts() // stock has changed
            busy = false
        }
    }

    Page {
        item { Title(t("checkoutTitle")) }
        if (items.isEmpty()) {
            item { Empty(t("cartEmpty"), t("startShopping")) { store.tab(Screen.Shop) } }
            return@Page
        }
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                STEPS.forEachIndexed { i, key ->
                    TextButton({ go(i + 1) }, enabled = i + 1 < step) {
                        Text(
                            "${if (i + 1 < step) "✓" else "${i + 1}"} ${t(key)}",
                            fontWeight = if (i + 1 == step) FontWeight.Bold else FontWeight.Normal,
                            color = if (i + 1 <= step) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        when (step) {
            1 -> item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(t("method"), fontWeight = FontWeight.SemiBold)
                    for (m in listOf("delivery", "pickup")) Choice(t(m), t("${m}Text"), method == m) { method = m }
                    Field(t("name"), name, { name = it }, 80)
                    Field(t("phone"), phone, { phone = phoneChars(it) }, 20, KeyboardType.Phone)
                    if (delivery) {
                        AddressFields(address, { address = it }, { position = it }) {
                            val km = String.format(Locale.US, "%.1f", metres / 1000)
                            when {
                                rough -> ErrorText(t("locationRough"))
                                position == null -> Note(t("locationWhy"))
                                inRange -> Text("✓ $km ${t("inRange")}", fontWeight = FontWeight.SemiBold)
                                else -> ErrorText("$km ${t("outOfRange")}")
                            }
                        }
                    }
                    Field(t("notes"), notes, { notes = it }, 300, lines = 3)
                }
            }
            2 -> item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Heading(t("payment"))
                    Choice(payment, "", true) {}
                    Choice(t("payOnline"), t("comingSoon"), false, enabled = false) {}
                }
            }
            else -> item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Panel {
                        Heading(t(method))
                        Text("$name · $phone")
                        Text(if (delivery) showAddress(address.join()) else t("pickupText"))
                        if (notes.isNotBlank()) Note(notes)
                        LinkButton(t("edit")) { go(1) }
                    }
                    Panel {
                        Heading(t("payment"))
                        Text(payment)
                        LinkButton(t("edit")) { go(2) }
                    }
                }
            }
        }
        item {
            Panel {
                for ((line, product) in items) {
                    SumRow("${store.local(product.name, product.nameHi)}, ${product.weight} × ${line.qty}", rupees(product.price * line.qty))
                }
                val subtotal = items.sumOf { it.first.qty * it.second.price }
                val sum = store.content.fees.of(subtotal, delivery)
                if (sum.total != subtotal) SumRow(t("subtotal"), rupees(subtotal))
                ChargeRows(sum.fee, sum.discount, t("deliveryFee"), t("discount"))
                SumRow(t("total"), rupees(sum.total), bold = true)
                ErrorText(error)
                GoButton(t(NEXT[step - 1]), Modifier.fillMaxWidth(), enabled = !busy) { next() }
                if (step > 1) LineButton(t("prevStep"), Modifier.fillMaxWidth(), enabled = !busy) { go(step - 1) }
            }
        }
    }
}
