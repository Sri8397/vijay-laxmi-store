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
import kotlinx.coroutines.async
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
    data object AdminCategories : Screen
    data object AdminCustomers : Screen
    data class AdminOrder(val number: Int) : Screen
    data class AdminProduct(val id: String) : Screen
    data class AdminPassword(val id: String) : Screen
    data class Detail(val id: String) : Screen
    data class OrderDetail(val number: Int, val placed: Boolean = false) : Screen
    /** A null phone fills in the one last signed out. */
    data class Auth(val joining: Boolean = false, val next: Screen? = null, val phone: String? = null) : Screen
}

/** The wording, product facts and delivery area copied from the website. */
class Content(json: JSONObject) {
    private val words = json.getJSONObject("text")
    private val privacyJson = json.getJSONArray("privacy")
    private val facts = json.getJSONObject("info")
    val mill = json.getJSONObject("mill").let {
        Mill(it.getDouble("lat"), it.getDouble("lng"), it.getDouble("rangeMetres"), it.getDouble("maxErrorMetres"))
    }

    val fees = json.getJSONObject("mill").let { mill ->
        val tiers = mill.getJSONArray("deliveryFees")
        val discount = mill.getJSONObject("discount")
        Fees(
            (0 until tiers.length()).map { tiers.getJSONObject(it).let { t -> t.getInt("below") to t.getInt("fee") } },
            discount.getInt("from"), discount.getInt("percent"),
        )
    }

    fun word(key: String, hi: Boolean): String = words.optJSONArray(key)?.optString(if (hi) 1 else 0) ?: key

    fun privacy(hi: Boolean): List<Pair<String, String>> = privacyJson.getJSONArray(if (hi) 1 else 0).let { list ->
        (0 until list.length()).map { list.getJSONArray(it).getString(0) to list.getJSONArray(it).getString(1) }
    }

    /** "sesame-oil-5l" and "sesame-oil-1l" are the same oil. Products added by the admin have none. */
    fun info(id: String): JSONObject? = facts.optJSONObject(id.replace(Regex("-\\d+(ml|l|kg|g)$"), ""))
}

/** What a shop that does not list its categories sells, and what shows until it has answered. */
private val FIRST_CATEGORIES = listOf(Category("oil", "Oils", "तेल"), Category("flour", "Flours", "आटा"), Category("spice", "Spices", "मसाले"))

class Store(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("shop", 0)
    val content = Content(JSONObject(app.assets.open("shop.json").bufferedReader().use { it.readText() }))

    /** The sign-in in use. */
    private var cookie: String?
        get() = prefs.getString("cookie", null)
        set(value) = prefs.edit { if (value == null) remove("cookie") else putString("cookie", value) }

    val api = Api(
        BuildConfig.SHOP_URL,
        object : SessionStore {
            override var cookie: String?
                get() = this@Store.cookie
                set(value) {
                    this@Store.cookie = value
                }
        },
    )

    /** The accounts kept on this phone, the one in use included. */
    var accounts by mutableStateOf(readAccounts(prefs.getString("accounts", "[]").orEmpty()))
        private set
    var switching by mutableStateOf(false)
        private set
    var switchError by mutableStateOf("")
        private set

    var hindi by mutableStateOf(prefs.getBoolean("hindi", Locale.getDefault().language == "hi"))
        private set

    /** Null follows the phone. */
    var dark by mutableStateOf(if (prefs.contains("dark")) prefs.getBoolean("dark", false) else null)
        private set

    var products by mutableStateOf(emptyList<Product>())
        private set
    var categories by mutableStateOf(FIRST_CATEGORIES)
        private set
    var loaded by mutableStateOf(false)
        private set
    var loadError by mutableStateOf("")
        private set
    var user by mutableStateOf<User?>(null)
    /** The newest order the admin's screens have heard of, so they know to look again. */
    var newestOrder by mutableStateOf(0)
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

    /** The products and the categories they are in. */
    fun loadProducts() = viewModelScope.launch {
        // Without the list, the categories already known will do.
        val latest = async { runCatching { io { categories() } }.getOrNull() }
        try {
            products = io { products() }
            latest.await()?.takeIf { it.isNotEmpty() }?.let { categories = it }
            loadError = ""
            loaded = true
        } catch (e: ApiError) {
            loadError = e.message.orEmpty()
        }
    }

    private fun loadSession() = viewModelScope.launch {
        val asked = cookie
        // Offline at start keeps the cookie; the next call that works settles it.
        runCatching { io { me() } }.onSuccess {
            if (cookie != asked) return@onSuccess // signed in or switched meanwhile
            user = it
            it?.let(::remember)
        }
    }

    private fun keepAccounts(list: List<Account>) {
        accounts = list
        prefs.edit { putString("accounts", accountsText(list)) }
    }

    private fun remember(who: User, kept: String? = null) =
        keepAccounts(withAccount(accounts, Account(who.id, who.name, who.phone, who.isAdmin, kept.orEmpty())))

    private suspend fun end(kept: String?) {
        if (!kept.isNullOrEmpty()) runCatching { io { endSession(kept) } }
    }

    /** Keeps the person being switched away from; the admin is signed out instead. */
    private suspend fun leave(who: User, held: String?) {
        remember(who, held)
        if (who.isAdmin) end(held)
    }

    /** Signs in or creates an account, keeping whoever was signed in before. */
    suspend fun signIn(call: Api.() -> User) {
        val before = user
        val held = cookie
        val next = io(call)
        val was = accounts
        if (before != null && before.id != next.id) leave(before, held)
        remember(next)
        user = next
        switchError = ""
        was.filter { old -> accounts.none { it.id == old.id } }.forEach { end(it.cookie) }
    }

    /** Changes account, asking for the password where the sign-in was not kept or has ended. */
    fun switchTo(to: Account) = viewModelScope.launch {
        if (switching) return@launch
        switching = true
        switchError = ""
        val before = user
        val held = cookie
        try {
            val found = if (to.cookie.isEmpty()) null else {
                cookie = to.cookie
                io { me() }
            }
            if (found == null) {
                cookie = held
                keepAccounts(accounts.map { if (it.id == to.id) it.copy(cookie = "") else it })
                open(Screen.Auth(phone = to.phone))
            } else {
                if (before != null && before.id != found.id) leave(before, held)
                remember(found)
                user = found
                tab(Screen.Account)
            }
        } catch (e: ApiError) {
            cookie = held
            switchError = e.message.orEmpty()
        }
        switching = false
    }

    fun removeAccount(account: Account) = viewModelScope.launch {
        forgetAccount(account.id)
        end(account.cookie)
    }

    fun forgetAccount(id: String) = keepAccounts(accounts.filter { it.id != id })

    /** The number last signed out here, so only the password has to be typed again. */
    val lastPhone get() = prefs.getString("phone", "").orEmpty()

    fun forgetPhone() = prefs.edit { remove("phone") }

    fun signOut() = viewModelScope.launch {
        user?.let {
            prefs.edit { putString("phone", it.phone) }
            forgetAccount(it.id)
        }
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
