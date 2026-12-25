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
import java.time.Instant

class ShopTest {
    @Test
    fun boxesRefuseWhatTheServerWould() {
        assertTrue(validName("Asha Devi") && validName("आशा") && !validName("a.") && !validName("12"))
        assertTrue(namedInWords("Ghee", "घी") && !namedInWords("123", "") && !namedInWords("Ghee", "123"))
        assertTrue(validSize("0.5 L") && validSize("१ लीटर") && !validSize("-1 L") && !validSize("0 kg") && !validSize("abc"))
        assertTrue(validAmount("884 kcal") && validAmount("Nil") && !validAmount("-1 g") && !validAmount("??"))
        assertTrue(!Address("12", "New Market", "", "000000").complete && !Address("!!", "New Market", "", "829119").complete)
    }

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

        assertEquals(listOf("Energy" to "884 kcal", "Salt" to ""), nutritionLines(" Energy: 884 kcal \n\nSalt"))
        assertEquals("Energy: 884 kcal", nutritionText(listOf("Energy" to "884 kcal", "" to "")))

        // Two lists, one amount a line.
        val joined = joinNutrition("Energy: 884 kcal\nSalt: 1 g", "ऊर्जा: 884 kcal")
        assertEquals(listOf(Triple("Energy", "ऊर्जा", "884 kcal"), Triple("Salt", "", "1 g")), joined)
        assertEquals("Energy: 884 kcal\nSalt: 1 g" to "ऊर्जा: 884 kcal\nSalt: 1 g", splitNutrition(joined))
        assertEquals("Salt: 1 g" to "", splitNutrition(listOf(Triple("Salt", "", "1 g"), Triple("", "", ""))))

        // The form opens with the standard text, and saves only what was changed.
        val standard = mapOf("rows" to "Energy: 884 kcal", "rows_hi" to "ऊर्जा: 884 kcal", "basis" to "Per 100 g", "uses" to "Frying", "uses_hi" to "तलना")
        val filled = filledBoxes(emptyMap(), standard)
        assertEquals(standard, filled)
        assertEquals(emptyMap<String, String>(), typedBoxes(filled, standard))
        assertEquals(mapOf("uses" to "Pickles"), typedBoxes(filled + ("uses" to "Pickles"), standard))
        // Changing either nutrition list keeps both, as they share amounts.
        assertEquals(
            mapOf("rows" to "Energy: 900 kcal", "rows_hi" to "ऊर्जा: 884 kcal", "basis" to "Per 100 g"),
            typedBoxes(filled + ("rows" to "Energy: 900 kcal"), standard),
        )
        assertEquals(
            mapOf("rows" to "Energy: 884 kcal", "rows_hi" to "ताक़त: 884 kcal", "basis" to "Per 100 g"),
            typedBoxes(filled + ("rows_hi" to "ताक़त: 884 kcal"), standard),
        )
        assertEquals(null, filledBoxes(mapOf("uses" to "Pickles"), standard)["uses_hi"])

        assertEquals(listOf(CartLine("a", 3)), setQty(listOf(CartLine("a", 1)), "a", 5, max = 3))
        assertEquals(emptyList<CartLine>(), setQty(listOf(CartLine("a", 1)), "a", 0))
        assertEquals(MAX_LINES, (1..40).fold(emptyList<CartLine>()) { cart, n -> setQty(cart, "p$n", 1) }.size)

        val mill = Mill(23.634816, 85.2778234, 2000.0, 500.0)
        assertTrue(mill.metresTo(Position(23.6348, 85.2778, 10.0)) < 10)
        assertTrue(mill.metresTo(Position(23.66, 85.2778, 10.0)) > 2000)
    }

    /** The app's calls against the real server, started here on an empty database. */
    @Test
    fun feesAndAlerts() {
        val fees = Fees(listOf(100 to 50, 200 to 20), 1000, 5)
        assertEquals(Charges(50, 0, 149), fees.of(99, delivery = true))
        assertEquals(Charges(20, 0, 120), fees.of(100, delivery = true))
        assertEquals(Charges(0, 0, 200), fees.of(200, delivery = true))
        assertEquals(Charges(0, 63, 1187), fees.of(1250, delivery = true))
        assertEquals(Charges(0, 0, 60), fees.of(60, delivery = false))
        assertEquals("addForFree" to 40, fees.nudge(160, delivery = true))
        assertEquals("addForOff" to 40, fees.nudge(960, delivery = true))
        assertNull(fees.nudge(1000, delivery = true))

        fun order(number: Int, status: String) =
            Order("o$number", number, emptyList(), 100, 0, 0, "pickup", "", "", "", "", "", status, "")
        val orders = listOf(order(1003, "pending"), order(1002, "cancelled"), order(1001, "pending"))
        assertEquals(emptyList<Order>(), newOrders(orders, -1)) // the first look only notes where things stand
        assertEquals(listOf(1003), newOrders(orders, 1001).map { it.number })
        assertEquals(listOf(1001, 1003), newOrders(orders, 0).map { it.number })
        assertEquals(true, alertHours(Instant.parse("2026-12-25T00:30:00Z"))) // 6 AM in India
        assertEquals(false, alertHours(Instant.parse("2026-12-25T15:30:00Z"))) // 9 PM
    }

    @Test
    fun keepsAccounts() {
        fun account(id: String, admin: Boolean = false) = Account(id, "Name $id", "987650000$id", admin, "vl_session=$id")

        var list = withAccount(emptyList(), account("1"))
        list = withAccount(list, account("2", admin = true))
        assertEquals("", list[1].cookie) // the admin's sign-in is never kept
        list = withAccount(list, account("3"))
        list = withAccount(list, account("1").copy(name = "Ravi"))
        assertEquals(listOf("1", "2", "3"), list.map { it.id }) // in its old place
        assertEquals("Ravi", list.first().name)
        assertEquals(listOf("2", "3", "4"), withAccount(list, account("4")).map { it.id })

        assertEquals(list, readAccounts(accountsText(list)))
        assertEquals(emptyList<Account>(), readAccounts("not a list"))
    }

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

        // Ending another account's sign-in leaves the one in use alone.
        val other = store.cookie!!
        api.login("9876500001", "groundnut-kolhu-77")
        val mine = store.cookie
        api.endSession(other)
        assertEquals(mine, store.cookie)
        assertEquals("Ravi Kumar", api.me()?.name)
        store.cookie = other
        assertNull(api.me())
        store.cookie = mine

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

        // A category of the admin's own, which goes once nothing is in it.
        assertEquals(listOf("oil", "flour", "spice"), admin.categories().map { it.id })
        val dry = admin.addCategory("Dry Fruits", "मेवे")
        assertEquals(dry, admin.categories().last())
        admin.saveCategory(dry.id, "Nuts", "")
        assertEquals("Nuts", admin.categories().last().name)
        admin.deleteCategory(dry.id)
        val flours = admin.adminProducts().count { it.category == "flour" }
        refused(409, "Move its $flours products to another category first.") {
            admin.deleteCategory("flour")
        }

        // What has been ordered stays, and can only be hidden.
        val sold = admin.adminProducts().first { it.id == order.items.first().id }
        assertEquals(3, sold.ordered)
        refused(409, "It is in 3 orders, so it cannot be deleted. Hide it instead.") { admin.deleteProduct(sold.id) }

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
