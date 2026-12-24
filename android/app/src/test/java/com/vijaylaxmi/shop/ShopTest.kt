package com.vijaylaxmi.shop

import java.io.File
import java.net.ServerSocket
import java.net.URL
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ShopTest {
    @Test
    fun rules() {
        assertEquals("₹90", rupees(90))
        assertEquals("₹1,125", rupees(1125))
        assertEquals("₹12,34,567", rupees(1234567))
        assertTrue(validPhone("+91 98765-43210"))
        assertTrue(!validPhone("5876543210") && !validPhone("98765"))

        val address = Address("12", "New Market", "", "829119")
        assertEquals(address, Address.parse(address.join()))
        assertEquals(Address(area = "Old, address"), Address.parse("Old\naddress"))
        assertEquals("", Address().join())

        assertEquals(listOf(CartLine("a", 3)), setQty(listOf(CartLine("a", 1)), "a", 5, max = 3))
        assertEquals(emptyList<CartLine>(), setQty(listOf(CartLine("a", 1)), "a", 0))
        assertEquals(MAX_LINES, (1..40).fold(emptyList<CartLine>()) { cart, n -> setQty(cart, "p$n", 1) }.size)

        val mill = Mill(23.634816, 85.2778234, 2000.0, 500.0)
        assertTrue(mill.metresTo(Position(23.6348, 85.2778, 10.0)) < 10)
        assertTrue(mill.metresTo(Position(23.66, 85.2778, 10.0)) > 2000)
    }

    /** The app's calls against the real server, started here on an empty database. */
    @Test
    fun server() {
        var root = File("").absoluteFile
        while (!File(root, "server.js").exists()) root = root.parentFile
        val port = ServerSocket(0).use { it.localPort }
        val saved = kotlin.io.path.createTempDirectory("shop-app-test").toFile()
        val process = ProcessBuilder("node", "server.js").directory(root).redirectErrorStream(true)
            .redirectOutput(File(saved, "server.log"))
        process.environment().apply {
            keys.removeAll { it.startsWith("TURSO_") || it.startsWith("ADMIN_") || it == "RENDER" || it == "SITE_URL" }
            put("PORT", "$port")
            put("SAVED_DIR", saved.path)
            put("ADMIN_PHONE", "9999900000")
            put("ADMIN_PASSWORD", "throwaway-list-check")
        }
        val server = process.start()
        try {
            val base = "http://127.0.0.1:$port"
            repeat(100) {
                if (runCatching { URL("$base/api/products").readText() }.isSuccess) return@repeat
                Thread.sleep(100)
            }
            walkThrough(base)
        } finally {
            server.destroy()
            server.waitFor(10, TimeUnit.SECONDS)
            saved.deleteRecursively()
        }
    }

    private fun walkThrough(base: String) {
        val store = object : SessionStore {
            override var cookie: String? = null
        }
        val api = Api(base, store)
        var signedOut = 0
        api.onSignedOut = { signedOut++ }
        val password = "mustard-kolhu-42"

        val products = api.products()
        assertTrue(products.isNotEmpty())
        assertNull(api.me())

        val user = api.register("Ravi Kumar", "+91 98765 00001", password)
        assertEquals("9876500001", user.phone)
        assertEquals(user, api.me())
        api.logout()
        assertNull(store.cookie)

        refused(401, "Wrong phone number or password.") { api.login("9876500001", "not-the-one") }
        api.login("9876500001", password)

        val address = Address("12", "New Market", "Near SBI", "829119")
        assertEquals(address, Address.parse(api.saveProfile("Ravi Kumar", "9876500001", address.join()).address))

        val items = listOf(CartLine(products.first().id, 2))
        fun draft(method: String, location: Position?) =
            OrderDraft(method, "Ravi Kumar", "9876500001", address.join(), "Ring the bell", location, items)

        refused(400, "Share your location to order home delivery.") { api.placeOrder(draft("delivery", null)) }
        refused(400, "Home delivery is only within 2 km of the mill.") {
            api.placeOrder(draft("delivery", Position(23.70, 85.27, 20.0)))
        }
        val delivery = api.placeOrder(draft("delivery", Position(23.6348, 85.2778, 20.0)))
        assertEquals(products.first().price * 2, delivery.total)
        assertEquals("pending", delivery.status)
        assertTrue(delivery.deliveryDate.isNotEmpty())

        val pickup = api.placeOrder(draft("pickup", null))
        assertEquals("", pickup.address)
        assertEquals(listOf(pickup.number, delivery.number), api.orders().map { it.number })
        // The server drops a quiet connection after 5 s; the next request must not fail on it.
        Thread.sleep(7000)
        assertEquals(2, api.orders().size)

        refused(400, "You can review this after your order is delivered.") { api.saveReview(products.first().id, 5, "Good") }
        assertEquals(emptyList<Review>(), api.reviews(products.first().id))

        refused(400, "You have an order in progress. Wait for it to finish, or cancel it first.") { api.deleteAccount(password) }
        api.cancelOrder(delivery.id)
        api.cancelOrder(pickup.id)

        api.changePassword(password, "groundnut-kolhu-77")
        assertEquals("Ravi Kumar", api.me()?.name) // still signed in here, with the new cookie

        // A sign-in the server no longer knows shows as signed out.
        store.cookie = "vl_session=stale"
        refused(401, "Sign in first.") { api.orders() }
        assertEquals(1, signedOut)
        assertNull(store.cookie)

        api.login("9876500001", "groundnut-kolhu-77")
        val order = api.placeOrder(draft("pickup", null))
        refused(403, "Only the mill admin can do that.") { api.adminOrders() }
        asAdmin(base, order)

        // The admin finished the order, so the customer may review it and leave.
        api.login("9876500001", "new-kolhu-password")
        assertEquals("delivered", api.orders().first().status)
        api.deleteAccount("new-kolhu-password")
        assertNull(api.me())
    }

    /** What the admin screens do, one call at a time. */
    private fun asAdmin(base: String, order: Order) {
        val admin = Api(base, object : SessionStore {
            override var cookie: String? = null
        })
        assertTrue(admin.login("9999900000", "throwaway-list-check").isAdmin)

        assertTrue(admin.adminOrders().any { it.id == order.id })
        var seen = order
        while (true) {
            val next = nextStatus(seen) ?: break
            admin.setStatus(seen.id, next)
            seen = admin.adminOrders().first { it.id == order.id }
            assertEquals(next, seen.status)
        }
        assertEquals("delivered", seen.status)

        // A new product with a photo, hidden, then removed.
        val jpeg = "data:image/jpeg;base64," + java.util.Base64.getEncoder()
            .encodeToString(byteArrayOf(-1, -40, -1, -32, 0, 0, -1, -39))
        val facts = mapOf("rows" to "Energy: 884 kcal\nTotal fat: 100 g", "uses" to "Frying", "uses_hi" to "तलने के लिए")
        admin.saveProduct(Product("", "oil", "Test Oil", "", "1 L", 100, 5, "", "", "", info = facts), jpeg)
        val made = admin.adminProducts().first { it.name == "Test Oil" }
        assertTrue(made.active)
        assertTrue(made.image.startsWith("/photos/"))
        admin.saveProduct(made.copy(active = false, price = 120))
        val hidden = admin.adminProducts().first { it.id == made.id }
        assertEquals(made.image, hidden.image)
        assertEquals(120, hidden.price)
        assertTrue(!hidden.active)
        assertEquals(facts, hidden.info)
        assertEquals("Energy" to "884 kcal", factsFor(hidden.info, null, false)!!.rows.first())
        assertEquals("तलने के लिए", factsFor(hidden.info, null, true)!!.uses)
        assertEquals(null, factsFor(emptyMap(), null, false))
        assertTrue(admin.products().none { it.id == made.id })
        admin.deleteProduct(made.id)
        assertTrue(admin.adminProducts().none { it.id == made.id })

        val customer = admin.customers().single()
        assertEquals("9876500001", customer.phone)
        admin.resetPassword(customer.id, "new-kolhu-password")
        val suggested = suggestPassword()
        assertTrue(suggested.length == 8 && suggested.any(Char::isLetter))
    }

    private fun refused(status: Int, message: String, call: () -> Unit) {
        try {
            call()
            fail("Expected: $message")
        } catch (e: ApiError) {
            assertEquals(message, e.message)
            assertEquals(status, e.status)
        }
    }
}
