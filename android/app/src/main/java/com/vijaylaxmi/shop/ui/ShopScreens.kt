package com.vijaylaxmi.shop.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vijaylaxmi.shop.Facts
import com.vijaylaxmi.shop.factsFor
import com.vijaylaxmi.shop.ApiError
import com.vijaylaxmi.shop.MAX_QTY
import com.vijaylaxmi.shop.PHONE
import com.vijaylaxmi.shop.Product
import com.vijaylaxmi.shop.Review
import com.vijaylaxmi.shop.Screen
import com.vijaylaxmi.shop.TEL
import com.vijaylaxmi.shop.day
import com.vijaylaxmi.shop.rupees
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun ShopScreen() {
    val store = LocalStore.current
    val context = LocalContext.current
    var category by rememberSaveable { mutableStateOf("all") }
    // Only categories with something to sell get a filter.
    val stocked = store.categories.filter { c -> store.products.any { it.category == c.id } }
    // One that has since gone, or emptied, shows everything instead.
    val picked = if (stocked.any { it.id == category }) category else "all"
    val shown = store.products.filter { picked == "all" || it.category == picked }

    Page {
        item {
            Surface(shape = Rounded, color = MaterialTheme.colorScheme.secondaryContainer) {
                Column(Modifier.fillMaxWidth()) {
                    MillScene(Modifier.fillMaxWidth().height(160.dp))
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SmallTitle(t("heroTitle"))
                        Line(t("heroSub"))
                        LineButton(PHONE) { context.view(TEL) }
                    }
                }
            }
        }
        item {
            Panel {
                Label(t("delivery"))
                Line(t("freeDelivery"))
                Note(t("cutoff"))
            }
        }
        if (stocked.size > 1) item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = picked == "all", onClick = { category = "all" }, label = { Text(t("all")) })
                for (c in stocked) {
                    FilterChip(selected = picked == c.id, onClick = { category = c.id }, label = { Text(store.local(c.name, c.nameHi)) })
                }
            }
        }
        when {
            !store.loaded && store.loadError.isNotEmpty() ->
                item { Empty(store.loadError, t("retry")) { store.loadProducts() } }
            !store.loaded -> item { Loading(t("loading")) }
            shown.isEmpty() -> item { Empty(t("noProducts")) }
            else -> items(shown.chunked(2), key = { it.first().id }) { pair ->
                // Both cards as tall as the taller, so their prices and buttons line up.
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (product in pair) ProductCard(product, Modifier.weight(1f).fillMaxHeight())
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ProductCard(product: Product, modifier: Modifier) {
    val store = LocalStore.current
    val name = store.local(product.name, product.nameHi)
    val open = { store.open(Screen.Detail(product.id)) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ProductPicture(product.image, product.category, name, Modifier.fillMaxWidth().aspectRatio(0.85f).clickable(onClick = open))
        Text(name, Modifier.clickable(onClick = open), fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
        Note(product.weight)
        Spacer(Modifier.weight(1f))
        Text(rupees(product.price), fontWeight = FontWeight.Bold, fontSize = 16.sp)
        AddButton(product, Modifier.fillMaxWidth())
    }
}

/** "Add to cart" until there is one in the cart, then a counter. The admin does not order. */
@Composable
private fun AddButton(product: Product, modifier: Modifier = Modifier) {
    val store = LocalStore.current
    if (store.user?.isAdmin == true) return
    val qty = store.cart.find { it.id == product.id }?.qty ?: 0
    val max = minOf(product.stock, MAX_QTY)
    if (qty > 0 && product.stock > 0) {
        Stepper(qty, max, { store.setCartQty(product.id, it, product.stock) }, modifier)
    } else {
        GoButton(t(if (product.stock > 0) "addToCart" else "outOfStock"), modifier, enabled = product.stock > 0) {
            store.setCartQty(product.id, 1, product.stock)
        }
    }
}

@Composable
fun DetailScreen(id: String) {
    val store = LocalStore.current
    val product = store.products.find { it.id == id }
    if (product == null) {
        Page { item { if (store.loaded) Empty(t("noProducts")) else Loading(t("loading")) } }
        return
    }
    val name = store.local(product.name, product.nameHi)
    val facts = factsFor(product.info, store.content.info(product.id), store.hindi)

    Page {
        item { ProductPicture(product.image, product.category, name, Modifier.fillMaxWidth().height(340.dp), 16.dp) }
        item { Title(name) }
        item { Text(store.local(product.description, product.descriptionHi)) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(product.weight)
                Pill(t(if (product.stock > 0) "inStock" else "outOfStock"))
            }
        }
        item { Text(rupees(product.price), fontSize = 28.sp, fontWeight = FontWeight.Bold) }
        if (store.user?.isAdmin != true) item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AddButton(product, Modifier.weight(1f))
                LineButton(t("cart"), Modifier.weight(1f)) { store.tab(Screen.Cart) }
            }
            Note(t("cartNote"), Modifier.padding(top = 6.dp))
        }
        if (facts != null) item { FactPanels(facts) }
        item { Reviews(product) }
    }
}

/** Nutrition and "good to know", as on the website. */
@Composable
private fun FactPanels(facts: Facts) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (facts.rows.isNotEmpty()) Panel {
            Heading(t("nutrition"))
            Note(facts.basis)
            for ((label, value) in facts.rows) {
                SumRow(label, value)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            if (facts.typical) Note(t("typical"))
            if (facts.source.isNotEmpty()) LinkButton(t("source")) { context.view(facts.source) }
        }
        if (facts.points.isNotEmpty() || facts.uses.isNotEmpty() || facts.note.isNotEmpty()) Panel {
            Heading(t("goodToKnow"))
            for (point in facts.points) Text("• $point")
            if (facts.uses.isNotEmpty()) {
                Text(t("bestFor"), fontWeight = FontWeight.Bold)
                Text(facts.uses)
            }
            if (facts.note.isNotEmpty()) {
                Text(t("please"), fontWeight = FontWeight.Bold)
                Text(facts.note)
            }
        }
    }
}

private fun stars(n: Int) = "★".repeat(n) + "☆".repeat(5 - n)

@Composable
private fun Reviews(product: Product) {
    val store = LocalStore.current
    val scope = rememberCoroutineScope()
    var reviews by remember { mutableStateOf<List<Review>?>(null) }
    var error by remember { mutableStateOf("") }
    var removing by remember { mutableStateOf<String?>(null) }
    var version by remember { mutableStateOf(0) }

    // Again once the sign-in is known, so people see "Remove" on their own review.
    LaunchedEffect(product.id, store.user?.id, version) {
        try {
            reviews = store.io { reviews(product.id) }
        } catch (e: ApiError) {
            error = e.message.orEmpty()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Heading(t("reviews"))
        val list = reviews
        if (list != null) {
            if (list.isEmpty()) Note(t("noReviews"))
            else {
                val average = list.sumOf { it.rating }.toDouble() / list.size
                Text("${stars(average.roundToInt())}  ${"%.1f".format(average)} / 5 · ${list.size}", fontWeight = FontWeight.SemiBold)
                for (review in list) Panel {
                    Text("${stars(review.rating)}  ${review.name}", fontWeight = FontWeight.SemiBold)
                    Note(day(review.created, store.hindi))
                    if (review.text.isNotEmpty()) Text(review.text)
                    if (review.mine || store.user?.isAdmin == true) LinkButton(t("remove")) { removing = review.id }
                }
            }
            Note(t("reviewRule"))
            LinkButton(t("myOrders")) {
                store.open(if (store.user == null) Screen.Auth(next = Screen.Orders) else Screen.Orders)
            }
        }
        ErrorText(error)
    }

    removing?.let { id ->
        AlertDialog(
            onDismissRequest = { removing = null },
            text = { Text(t("removeReview")) },
            confirmButton = {
                TextButton({
                    removing = null
                    scope.launch {
                        try {
                            store.io { removeReview(id) }
                            version++
                        } catch (e: ApiError) {
                            error = e.message.orEmpty()
                        }
                    }
                }) { Text(t("remove")) }
            },
            dismissButton = { TextButton({ removing = null }) { Text(t("prevStep")) } },
        )
    }
}
