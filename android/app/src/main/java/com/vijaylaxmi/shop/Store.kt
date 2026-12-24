package com.vijaylaxmi.shop

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

sealed interface Screen {
    data object Shop : Screen
    data object Cart : Screen
    data object Contact : Screen
    data object Account : Screen
    data object Checkout : Screen
    data object Orders : Screen
    data object Privacy : Screen
    data object Details : Screen
    data object Password : Screen
    data object DeleteAccount : Screen
    data object AdminOrders : Screen
    data object AdminProducts : Screen
    data object AdminCustomers : Screen
    data class AdminOrder(val number: Int) : Screen
    data class AdminProduct(val id: String) : Screen
    data class AdminPassword(val id: String) : Screen
    data class Detail(val id: String) : Screen
    data class OrderDetail(val number: Int, val placed: Boolean = false) : Screen
    data class Auth(val joining: Boolean = false, val next: Screen? = null) : Screen
}

/** The wording, product facts and delivery area copied from the website. */
class Content(json: JSONObject) {
    private val words = json.getJSONObject("text")
    private val privacyJson = json.getJSONArray("privacy")
    private val facts = json.getJSONObject("info")
    val mill = json.getJSONObject("mill").let {
        Mill(it.getDouble("lat"), it.getDouble("lng"), it.getDouble("rangeMetres"), it.getDouble("maxErrorMetres"))
    }

    fun word(key: String, hi: Boolean): String = words.optJSONArray(key)?.optString(if (hi) 1 else 0) ?: key

    fun privacy(hi: Boolean): List<Pair<String, String>> = privacyJson.getJSONArray(if (hi) 1 else 0).let { list ->
        (0 until list.length()).map { list.getJSONArray(it).getString(0) to list.getJSONArray(it).getString(1) }
    }

    /** "sesame-oil-5l" and "sesame-oil-1l" are the same oil. Products added by the admin have none. */
    fun info(id: String): JSONObject? = facts.optJSONObject(id.replace(Regex("-\\d+(ml|l|kg|g)$"), ""))
}

class Store(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("shop", 0)
    val content = Content(JSONObject(app.assets.open("shop.json").bufferedReader().use { it.readText() }))

    val api = Api(
        BuildConfig.SHOP_URL,
        object : SessionStore {
            override var cookie: String?
                get() = prefs.getString("cookie", null)
                set(value) = prefs.edit { if (value == null) remove("cookie") else putString("cookie", value) }
        },
    )

    var hindi by mutableStateOf(prefs.getBoolean("hindi", Locale.getDefault().language == "hi"))
        private set

    /** Null follows the phone. */
    var dark by mutableStateOf(if (prefs.contains("dark")) prefs.getBoolean("dark", false) else null)
        private set

    var products by mutableStateOf(emptyList<Product>())
        private set
    var loaded by mutableStateOf(false)
        private set
    var loadError by mutableStateOf("")
        private set
    var user by mutableStateOf<User?>(null)
    var cart by mutableStateOf(readCart())
        private set

    val stack = mutableStateListOf<Screen>(Screen.Shop)
    val screen get() = stack.last()

    fun t(key: String) = content.word(key, hindi)
    fun local(name: String, nameHi: String) = if (hindi && nameHi.isNotEmpty()) nameHi else name

    fun toggleLanguage() {
        hindi = !hindi
        prefs.edit { putBoolean("hindi", hindi) }
    }

    fun toggleDark(now: Boolean) {
        dark = !now
        prefs.edit { putBoolean("dark", !now) }
    }

    fun open(to: Screen) {
        if (screen != to) stack.add(to)
    }

    /** A bottom tab starts over. */
    fun tab(to: Screen) {
        stack.clear()
        stack.add(Screen.Shop)
        if (to != Screen.Shop) stack.add(to)
    }

    fun back() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    fun replace(to: Screen) {
        back()
        open(to)
    }

    /** Runs a call off the main thread. */
    suspend fun <T> io(call: Api.() -> T): T = withContext(Dispatchers.IO) { api.call() }

    fun loadProducts() = viewModelScope.launch {
        try {
            products = io { products() }
            loadError = ""
            loaded = true
        } catch (e: ApiError) {
            loadError = e.message.orEmpty()
        }
    }

    private fun loadSession() = viewModelScope.launch {
        // Offline at start keeps the cookie; the next call that works settles it.
        runCatching { io { me() } }.onSuccess { user = it }
    }

    fun signOut() = viewModelScope.launch {
        runCatching { io { logout() } }
        tab(Screen.Shop)
        user = null
    }

    fun setCartQty(id: String, qty: Int, max: Int = MAX_QTY) = keep(setQty(cart, id, qty, max))

    fun clearCart() = keep(emptyList())

    private fun keep(lines: List<CartLine>) {
        cart = lines
        val saved = JSONArray(lines.map { JSONObject().put("id", it.id).put("qty", it.qty) })
        prefs.edit { putString("cart", saved.toString()) }
    }

    private fun readCart(): List<CartLine> = runCatching {
        val saved = JSONArray(prefs.getString("cart", "[]"))
        (0 until saved.length()).map { saved.getJSONObject(it).let { o -> CartLine(o.getString("id"), o.getInt("qty")) } }
    }.getOrDefault(emptyList())

    init {
        api.onSignedOut = { viewModelScope.launch { user = null } }
        loadProducts()
        loadSession()
    }
}
