package com.vijaylaxmi.shop

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.vijaylaxmi.shop.ui.ShopApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val store: Store by viewModels()
    private val notifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { ShopApp(store) }
        if (savedInstanceState == null) openTapped(intent)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { followOrders() }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openTapped(intent)
    }

    private fun openTapped(intent: Intent) {
        // A tapped notification carries the number; a tapped link has it as ?order=.
        val number = intent.getIntExtra(OPEN_ORDER, 0).takeIf { it != 0 }
            ?: intent.data?.getQueryParameter("order")?.toIntOrNull() ?: 0
        if (number == 0) return
        store.tab(Screen.Account)
        store.open(Screen.AdminOrders)
        store.open(Screen.AdminOrder(number))
    }

    /** While the app is open and the admin is signed in, looks for new orders. */
    private suspend fun followOrders() {
        // The store is made here: making it inside snapshotFlow, which may not write, would crash.
        val shop = store
        snapshotFlow { shop.user?.isAdmin == true }.collectLatest { admin ->
            if (!admin) return@collectLatest
            if (Build.VERSION.SDK_INT >= 33) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            watchOrders(this)
            while (true) {
                runCatching { shop.io { adminOrders() } }.onSuccess { orders ->
                    tellOfOrders(this, orders)
                    shop.newestOrder = orders.maxOfOrNull { it.number } ?: 0
                }
                delay(30_000)
            }
        }
    }
}
