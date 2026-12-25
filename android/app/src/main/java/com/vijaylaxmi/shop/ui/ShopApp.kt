package com.vijaylaxmi.shop.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Column
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.vijaylaxmi.shop.Screen
import com.vijaylaxmi.shop.Store

private const val LOGO =
    "https://customer-assets-m6fa6gv7.emergentagent.net/job_vijya-groceries/artifacts/9qe1o27z_abc94c6a-1f3a-4b84-8052-a38f734c0a0e.png"

@Composable
fun ShopApp(store: Store) = CompositionLocalProvider(LocalStore provides store) {
    ShopTheme {
        // Status bar icons must stay readable on the header's colour.
        val view = LocalView.current
        val dark = isDark()
        SideEffect {
            (view.context as? android.app.Activity)?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = true // over the mustard offer strip
                    isAppearanceLightNavigationBars = !dark
                }
            }
        }
        BackHandler(enabled = store.stack.size > 1) { store.back() }
        Scaffold(topBar = { Column { Offer(); Header() } }, bottomBar = { Tabs() }) { inside ->
            Box(Modifier.fillMaxSize().padding(inside).consumeWindowInsets(inside).imePadding()) {
                // Each screen keeps its scroll position while another is on top of it.
                val kept = rememberSaveableStateHolder()
                // A closed screen is forgotten, so the next person does not find a form filled in.
                val known = remember { mutableSetOf<String>() }
                val open = store.stack.map { it.toString() }
                LaunchedEffect(open) {
                    (known - open.toSet()).forEach(kept::removeState)
                    known.clear()
                    known.addAll(open)
                }
                val screen = store.screen
                kept.SaveableStateProvider(screen.toString()) { Show(screen) }
            }
        }
    }
}

@Composable
private fun Show(screen: Screen) = when (screen) {
    Screen.Shop -> ShopScreen()
    is Screen.Detail -> DetailScreen(screen.id)
    Screen.Cart -> CartScreen()
    Screen.Checkout -> CheckoutScreen()
    is Screen.Auth -> AuthScreen(screen)
    Screen.Account -> AccountScreen()
    Screen.Orders -> OrdersScreen()
    is Screen.OrderDetail -> OrderScreen(screen)
    Screen.Contact -> ContactScreen()
    Screen.Privacy -> PrivacyScreen()
    Screen.Details -> DetailsScreen()
    Screen.Password -> PasswordScreen()
    Screen.DeleteAccount -> DeleteAccountScreen()
    Screen.AdminOrders -> AdminOrdersScreen()
    Screen.AdminProducts -> AdminProductsScreen()
    Screen.AdminCategories -> AdminCategoriesScreen()
    Screen.AdminCustomers -> AdminCustomersScreen()
    is Screen.AdminOrder -> AdminOrderScreen(screen.number)
    is Screen.AdminProduct -> AdminProductScreen(screen.id)
    is Screen.AdminPassword -> AdminPasswordScreen(screen.id)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Header() {
    val store = LocalStore.current
    val dark = isDark()
    TopAppBar(
        windowInsets = WindowInsets(0), // the offer above keeps clear of the status bar
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        navigationIcon = {
            if (store.stack.size > 1) {
                IconButton({ store.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, t("prevStep")) }
            }
        },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                rememberPicture(LOGO)?.let {
                    Image(it.asImageBitmap(), null, Modifier.height(38.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(t("brand"), fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }
        },
        actions = {
            TextButton({ store.toggleLanguage() }) { Text(if (store.hindi) "EN" else "हि", fontWeight = FontWeight.Bold) }
            TextButton({ store.toggleDark(dark) }, Modifier.semantics { contentDescription = if (dark) "Light" else "Dark" }) {
                Text(if (dark) "☀" else "☾", fontSize = 20.sp)
            }
        },
    )
}

@Composable
private fun Tabs() {
    val store = LocalStore.current
    // The tab under a screen is the first one above the shop.
    val current = store.stack.getOrNull(1) ?: Screen.Shop
    val count = store.cart.sumOf { it.qty }
    NavigationBar {
        @Composable
        fun item(to: Screen, key: String, icon: @Composable () -> Unit) = NavigationBarItem(
            selected = current == to || (to == Screen.Cart && current == Screen.Checkout) ||
                (to == Screen.Account && (current is Screen.Auth || current == Screen.Orders ||
                    current == Screen.Details || current == Screen.Password || current == Screen.DeleteAccount ||
                    current == Screen.AdminOrders || current == Screen.AdminProducts || current == Screen.AdminCustomers || current == Screen.AdminCategories ||
                    current is Screen.AdminOrder || current is Screen.AdminProduct || current is Screen.AdminPassword)),
            onClick = { store.tab(to) },
            icon = icon,
            label = { Text(t(key), maxLines = 1) },
        )
        item(Screen.Shop, "shop") { Icon(Icons.Filled.Home, null) }
        if (store.user?.isAdmin != true) {
            item(Screen.Cart, "cart") {
                BadgedBox({ if (count > 0) Badge { Text("$count") } }) { Icon(Icons.Filled.ShoppingCart, null) }
            }
        }
        item(Screen.Contact, "contact") { Icon(Icons.Filled.Call, null) }
        item(Screen.Account, if (store.user == null) "signIn" else "account") { Icon(Icons.Filled.Person, null) }
    }
}
