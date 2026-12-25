package com.vijaylaxmi.shop

import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class ApiError(message: String, val status: Int) : Exception(message)

/** Where the sign-in cookie is kept between launches. */
interface SessionStore {
    var cookie: String?
}

/**
 * The website's own API, called the way the website calls it.  Calls block, so
 * make them off the main thread.  Errors carry the server's wording.
 */
class Api(private val base: String, private val session: SessionStore) {
    var onSignedOut: () -> Unit = {}

    // A sleeping free host can take most of a minute to wake.
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(70, TimeUnit.SECONDS)
        .followRedirects(false) // the cookie must not travel elsewhere
        // The server closes a quiet connection after 5 s, so let ours go first.
        .connectionPool(ConnectionPool(2, 4, TimeUnit.SECONDS))
        .retryOnConnectionFailure(false) // an order must not be sent twice
        .build()

    private fun call(method: String, path: String, body: JSONObject? = null): String {
        val request = Request.Builder().url("$base/api$path")
        val sent = session.cookie
        sent?.let { request.header("Cookie", it) }
        if (method != "GET") {
            request.method(method, (body ?: JSONObject()).toString().toRequestBody("application/json".toMediaType()))
        }
        val status: Int
        val text: String
        try {
            client.newCall(request.build()).execute().use { response ->
                status = response.code
                text = response.body.string()
                // A late answer must not touch an account switched to since it was asked.
                response.headers("Set-Cookie").firstOrNull { it.startsWith("vl_session=") && session.cookie == sent }?.let {
                    val pair = it.substringBefore(';')
                    session.cookie = pair.takeIf { p -> p.substringAfter('=').isNotEmpty() }
                }
            }
        } catch (e: IOException) {
            throw ApiError("Cannot reach the shop. Check your connection and try again.", 0)
        }
        // 401 from sign-in only means a wrong password.
        if (status == 401 && path != "/auth/login" && session.cookie == sent) {
            session.cookie = null
            onSignedOut()
        }
        if (status !in 200..299) {
            val said = runCatching { JSONObject(text).optString("error") }.getOrNull()
            throw ApiError(said?.ifEmpty { null } ?: WRONG, status)
        }
        return text
    }

    private fun obj(method: String, path: String, body: JSONObject? = null) =
        parse { JSONObject(call(method, path, body)) }

    private fun list(path: String) = parse { JSONArray(call("GET", path)) }

    private fun <T> parse(read: () -> T): T = try {
        read()
    } catch (e: org.json.JSONException) {
        throw ApiError(WRONG, 0)
    }

    fun products(): List<Product> = list("/products").objects().map(::product)

    fun categories(): List<Category> = list("/categories").objects().map(::category)

    fun me(): User? = obj("GET", "/auth/me").optJSONObject("user")?.let(::user)

    fun login(phone: String, password: String): User =
        user(obj("POST", "/auth/login", json("phone" to phone, "password" to password)).getJSONObject("user"))

    fun register(name: String, phone: String, password: String): User =
        user(obj("POST", "/auth/register", json("name" to name, "phone" to phone, "password" to password)).getJSONObject("user"))

    fun logout() {
        try {
            call("POST", "/auth/logout")
        } finally {
            session.cookie = null // signed out on this phone even with no network
        }
    }

    /** Ends a sign-in other than the one in use, which stays as it is. */
    fun endSession(cookie: String) {
        val request = Request.Builder().url("$base/api/auth/logout").header("Cookie", cookie)
            .post("{}".toRequestBody("application/json".toMediaType())).build()
        try {
            client.newCall(request).execute().close()
        } catch (e: IOException) {
            throw ApiError("Cannot reach the shop. Check your connection and try again.", 0)
        }
    }

    fun saveProfile(name: String, phone: String, address: String): User =
        user(obj("PUT", "/profile", json("name" to name, "phone" to phone, "address" to address)).getJSONObject("user"))

    fun changePassword(current: String, password: String) {
        call("PUT", "/password", json("current" to current, "password" to password))
    }

    fun deleteAccount(password: String) {
        call("DELETE", "/account", json("password" to password))
        session.cookie = null
    }

    fun orders(): List<Order> = list("/orders").objects().map(::order)

    fun placeOrder(draft: OrderDraft): Order {
        val body = json(
            "method" to draft.method,
            "name" to draft.name,
            "phone" to draft.phone,
            "address" to draft.address,
            "notes" to draft.notes,
            "items" to JSONArray(draft.items.map { json("id" to it.id, "qty" to it.qty) }),
        )
        draft.location?.let { body.put("location", json("lat" to it.lat, "lng" to it.lng, "accuracy" to it.accuracy)) }
        return order(obj("POST", "/orders", body))
    }

    fun cancelOrder(id: String) {
        call("POST", "/orders/${segment(id)}/cancel")
    }

    fun reviews(productId: String): List<Review> =
        obj("GET", "/products/${segment(productId)}/reviews").getJSONArray("reviews").objects().map(::review)

    fun saveReview(productId: String, rating: Int, text: String) {
        call("POST", "/products/${segment(productId)}/reviews", json("rating" to rating, "text" to text))
    }

    fun removeReview(id: String) {
        call("DELETE", "/reviews/${segment(id)}")
    }

    /* The admin's own calls; the server refuses them from anyone else. */

    fun adminOrders(): List<Order> = list("/admin/orders").objects().map(::order)

    fun setStatus(id: String, status: String) {
        call("PUT", "/admin/orders/${segment(id)}", json("status" to status))
    }

    fun adminProducts(): List<Product> = list("/admin/products").objects().map(::product)

    /** An empty id adds a new one.  `photo` is a new picture, as a data address. */
    fun saveProduct(p: Product, photo: String? = null) {
        val body = json(
            "category" to p.category, "name" to p.name, "name_hi" to p.nameHi, "weight" to p.weight,
            "price" to p.price, "stock" to p.stock, "image" to p.image,
            "description" to p.description, "description_hi" to p.descriptionHi, "active" to p.active, "info" to JSONObject(p.info),
        )
        photo?.let { body.put("photo", it) }
        if (p.id.isEmpty()) call("POST", "/admin/products", body) else call("PUT", "/admin/products/${segment(p.id)}", body)
    }

    fun deleteProduct(id: String) {
        call("DELETE", "/admin/products/${segment(id)}")
    }

    fun addCategory(name: String, nameHi: String): Category =
        category(obj("POST", "/admin/categories", json("name" to name, "name_hi" to nameHi)))

    fun saveCategory(id: String, name: String, nameHi: String) {
        call("PUT", "/admin/categories/${segment(id)}", json("name" to name, "name_hi" to nameHi))
    }

    fun deleteCategory(id: String) {
        call("DELETE", "/admin/categories/${segment(id)}")
    }

    fun customers(): List<Customer> =
        list("/admin/customers").objects().map { Customer(it.getString("id"), it.optString("name"), it.optString("phone")) }

    fun resetPassword(id: String, password: String) {
        call("PUT", "/admin/customers/${segment(id)}/password", json("password" to password))
    }

    private companion object {
        const val WRONG = "Something went wrong. Please try again."
    }
}

/** Ids are letters, digits and dashes; anything else must not change the path. */
private fun segment(id: String) = id.filter { it.isLetterOrDigit() || it == '-' || it == '_' }

private fun json(vararg pairs: Pair<String, Any>) = JSONObject().apply { pairs.forEach { put(it.first, it.second) } }

private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
