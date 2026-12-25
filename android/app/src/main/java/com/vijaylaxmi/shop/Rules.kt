package com.vijaylaxmi.shop

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min

const val PHONE = "+91 80840 22071"
const val TEL = "tel:+918084022071"
const val MAX_LINES = 30 // the server takes no more
const val MAX_QTY = 99

const val MAX_ACCOUNTS = 3

/** A sign-in kept on this phone, so switching needs no password. An empty cookie asks for it. */
data class Account(val id: String, val name: String, val phone: String, val admin: Boolean, val cookie: String = "")

/**
 * The list with `account` in it, in its old place if it was there. The admin's
 * cookie is never kept. Past the limit the oldest other one goes.
 */
fun withAccount(list: List<Account>, account: Account): List<Account> {
    val safe = if (account.admin) account.copy(cookie = "") else account
    val kept = if (list.any { it.id == safe.id }) list.map { if (it.id == safe.id) safe else it } else list + safe
    return if (kept.size <= MAX_ACCOUNTS) kept else kept - kept.first { it.id != safe.id }
}

fun accountsText(list: List<Account>): String = JSONArray(
    list.map { JSONObject().put("id", it.id).put("name", it.name).put("phone", it.phone).put("admin", it.admin).put("cookie", it.cookie) },
).toString()

fun readAccounts(text: String): List<Account> = runCatching {
    val saved = JSONArray(text)
    (0 until saved.length()).map {
        val o = saved.getJSONObject(it)
        Account(o.getString("id"), o.getString("name"), o.getString("phone"), o.getBoolean("admin"), o.getString("cookie"))
    }
}.getOrDefault(emptyList())

/** Rupees with Indian grouping: ₹1,00,000. */
fun rupees(n: Int): String {
    val s = n.toString()
    if (s.length <= 3) return "₹$s"
    val head = s.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
    return "₹$head,${s.takeLast(3)}"
}

/** The same test the server makes, so a mistake shows before anything is sent. */
fun validPhone(value: String) = Regex("(\\+91|0)?[6-9]\\d{9}").matches(value.replace(Regex("[ -]"), "").trim())

private val NAME = Regex("\\p{L}[\\p{L}\\p{M}\u200C\u200D .'’()-]*")
private val PIN = Regex("[1-9]\\d{5}")

private fun words(value: String) = value.any { it.isLetterOrDigit() }

/** A person's name, as the server takes it: letters, two at least. */
fun validName(value: String) = value.trim().let { name -> NAME.matches(name) && name.count { it.isLetter() } >= 2 }

/** A product or category is named in words, not only numbers or symbols. */
fun namedInWords(english: String, hindi: String) =
    english.count { it.isLetter() } >= 2 && (hindi.isBlank() || hindi.any { it.isLetter() })

/** Some number above zero, in any script, and no minus in front. */
fun validSize(value: String) =
    value.any { it.isDigit() && it.digitToInt() != 0 } && !value.trim().startsWith("-") && !value.trim().startsWith("−")

/** An amount is not negative and not only symbols.  "Nil" is an amount. */
fun validAmount(value: String) = words(value) && !value.trim().startsWith("-") && !value.trim().startsWith("−")

data class Address(val house: String = "", val area: String = "", val landmark: String = "", val pincode: String = "") {
    /** Saved as one piece of text, a line for each part, as the website does. */
    fun join(): String {
        val lines = listOf(house, area, landmark, pincode).map { it.trim() }
        return if (lines.any { it.isNotEmpty() }) lines.joinToString("\n") else ""
    }

    val complete get() = words(house) && words(area) && (landmark.isBlank() || words(landmark)) && PIN.matches(pincode)

    companion object {
        fun parse(saved: String): Address {
            val lines = saved.split("\n")
            if (lines.size == 4 && Regex("\\d{6}").matches(lines[3])) return Address(lines[0], lines[1], lines[2], lines[3])
            return Address(area = lines.filter { it.isNotEmpty() }.joinToString(", "))
        }
    }
}

fun showAddress(saved: String) = saved.split("\n").filter { it.isNotEmpty() }.joinToString(", ")

data class Mill(val lat: Double, val lng: Double, val rangeMetres: Double, val maxErrorMetres: Double) {
    /** Straight-line distance, worked out as the server does it. */
    fun metresTo(p: Position): Double {
        val degree = 111320.0
        return hypot((p.lat - lat) * degree, (p.lng - lng) * degree * cos(lat * PI / 180))
    }
}

data class Charges(val fee: Int, val discount: Int, val total: Int)

/** Delivery fee and discount, worked out as the server does it.  Each tier is "below this many rupees" to fee. */
data class Fees(val tiers: List<Pair<Int, Int>>, val discountFrom: Int, val discountPercent: Int) {
    fun of(subtotal: Int, delivery: Boolean): Charges {
        val fee = if (delivery) tiers.firstOrNull { subtotal < it.first }?.second ?: 0 else 0
        val discount = if (subtotal >= discountFrom) (subtotal * discountPercent + 99) / 100 else 0
        return Charges(fee, discount, subtotal + fee - discount)
    }

    /** What a little more in the basket would get: first free delivery, then the discount. */
    fun nudge(subtotal: Int, delivery: Boolean): Pair<String, Int>? = when {
        of(subtotal, delivery).fee > 0 -> "addForFree" to tiers.last().first - subtotal
        subtotal < discountFrom -> "addForOff" to discountFrom - subtotal
        else -> null
    }
}

/** Orders still waiting that have not been seen. The first look, with nothing seen, only notes where things stand. */
fun newOrders(orders: List<Order>, seen: Int): List<Order> =
    if (seen < 0) emptyList() else orders.filter { it.number > seen && it.status == "pending" }.sortedBy { it.number }

/** Looking keeps the free server awake, so a closed app does not ask between 9 PM and 6 AM. */
fun alertHours(now: Instant): Boolean = now.atZone(INDIA).hour in 6..20

/** Cart lines that still match a product on sale; no line asks for more than there is. */
fun cartItems(lines: List<CartLine>, products: List<Product>): List<Pair<CartLine, Product>> =
    lines.mapNotNull { line -> products.find { it.id == line.id }?.let { line to it } }

fun setQty(lines: List<CartLine>, id: String, qty: Int, max: Int = MAX_QTY): List<CartLine> {
    val next = min(qty, min(max, MAX_QTY))
    val at = lines.indexOfFirst { it.id == id }
    return when {
        next < 1 -> lines.filterNot { it.id == id }
        at >= 0 -> lines.toMutableList().also { it[at] = CartLine(id, next) }
        lines.size < MAX_LINES -> lines + CartLine(id, next)
        else -> lines
    }
}

private val INDIA = ZoneId.of("Asia/Kolkata")

private fun locale(hi: Boolean) = Locale.forLanguageTag(if (hi) "hi-IN" else "en-IN")

fun dateOf(created: String): LocalDate? = runCatching { Instant.parse(created).atZone(INDIA).toLocalDate() }.getOrNull()

/** "Fri, 25 Dec", with the year only for earlier years. */
fun day(date: LocalDate?, hi: Boolean): String {
    if (date == null) return ""
    val pattern = if (date.year == LocalDate.now(INDIA).year) "EEE, d MMM" else "EEE, d MMM yyyy"
    return date.format(DateTimeFormatter.ofPattern(pattern, locale(hi)))
}

fun day(value: String, hi: Boolean): String =
    day(dateOf(value) ?: runCatching { LocalDate.parse(value) }.getOrNull(), hi)

/** The steps an order goes through, as keys into the wording. */
fun stepsOf(order: Order) =
    listOf("pending", "confirmed", if (order.delivery) "out_for_delivery" else "ready", "delivered")

/** What the admin does next with an order; null once it is finished or cancelled. */
fun nextStatus(order: Order) = when (order.status) {
    "pending" -> "confirmed"
    "confirmed" -> if (order.delivery) "out_for_delivery" else "ready"
    "out_for_delivery", "ready" -> "delivered"
    else -> null
}

/** For reading out over the phone: no 0 and o, or 1 and l.  The server refuses numbers only. */
fun suggestPassword(): String {
    val letters = "abcdefghjkmnpqrstuvwxyz23456789"
    val random = java.security.SecureRandom()
    while (true) {
        val made = String(CharArray(8) { letters[random.nextInt(letters.length)] })
        if (made.any(Char::isLetter)) return made
    }
}

/** Nutrition is kept as "name: amount" lines of text. */
fun nutritionLines(text: String): List<Pair<String, String>> = text.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
    .map { it.substringBefore(':').trim() to it.substringAfter(':', "").trim() }

/** Empty lines are left out. */
fun nutritionText(rows: List<Pair<String, String>>) = rows.filter { it.first.isNotBlank() || it.second.isNotBlank() }
    .joinToString("\n") { "${it.first.trim()}: ${it.second.trim()}" }

/** The two lists as one, line by line: (English name, Hindi name, single amount). */
fun joinNutrition(english: String, hindi: String): List<Triple<String, String, String>> {
    val en = nutritionLines(english)
    val hi = nutritionLines(hindi)
    return (0 until maxOf(en.size, hi.size)).map {
        val amount = en.getOrNull(it)?.second.orEmpty().ifEmpty { hi.getOrNull(it)?.second.orEmpty() }
        Triple(en.getOrNull(it)?.first.orEmpty(), hi.getOrNull(it)?.first.orEmpty(), amount)
    }
}

/** Back to the two lists.  A language with no names at all gets none; one missing name borrows the other. */
fun splitNutrition(rows: List<Triple<String, String, String>>): Pair<String, String> {
    val used = rows.filter { it.first.isNotBlank() || it.second.isNotBlank() || it.third.isNotBlank() }
    fun list(own: (Triple<String, String, String>) -> String, other: (Triple<String, String, String>) -> String) =
        if (used.none { own(it).isNotBlank() }) "" else nutritionText(used.map { own(it).ifBlank { other(it) } to it.third })
    return list({ it.first }, { it.second }) to list({ it.second }, { it.first })
}

/** The standard text for one oil, box by box, as the admin's form holds it. */
fun standardBoxes(standard: JSONObject?): Map<String, String> {
    if (standard == null) return emptyMap()
    return listOf("" to 0, "_hi" to 1).flatMap { (end, i) ->
        val rows = standard.getJSONArray("rows")
        val points = standard.getJSONArray("points")
        listOf(
            "rows$end" to (0 until rows.length()).joinToString("\n") { rows.getJSONArray(it).let { r -> "${r.getJSONArray(0).getString(i)}: ${r.getString(1)}" } },
            "basis$end" to standard.getJSONArray("basis").getString(i),
            "points$end" to (0 until points.length()).joinToString("\n") { points.getJSONArray(it).getString(i) },
            "uses$end" to standard.getJSONArray("uses").getString(i),
            "note$end" to standard.getJSONArray("note").getString(i),
        )
    }.toMap() + listOf("source" to standard.optString("source")).filter { it.second.isNotEmpty() }
}

/** What the form opens with: the admin's own text, and the standard text in the rest. */
fun filledBoxes(own: Map<String, String>, standard: Map<String, String>): Map<String, String> = own + standard.filterKeys { key ->
    // Where only the English is the admin's own, the Hindi page shows that, so leave the box empty.
    // The two nutrition lists share their amounts, so neither is filled beside the admin's own.
    own[key].isNullOrEmpty() && !(key.endsWith("_hi") && !own[key.removeSuffix("_hi")].isNullOrEmpty()) &&
        !(key == "rows" && !own["rows_hi"].isNullOrEmpty())
}

/** What to save: standard text left as it was is not the admin's own, so it is left out. */
fun typedBoxes(boxes: Map<String, String>, standard: Map<String, String>): Map<String, String> {
    val typed = boxes.filter { (key, value) -> value.isNotBlank() && value.trim() != standard[key] }
    // The two nutrition lists go together, as they share amounts.  Figures of the
    // admin's own also keep their "per", which would otherwise read "Per 100 g".
    if ("rows" !in typed && "rows_hi" !in typed) return typed
    return typed + boxes.filter { (key, value) -> (key.startsWith("rows") || key.startsWith("basis")) && value.isNotBlank() }
}

data class Facts(
    val rows: List<Pair<String, String>>,
    val basis: String,
    val typical: Boolean, // the footnote is about the standard figures only
    val source: String,
    val points: List<String>,
    val uses: String,
    val note: String,
)

/**
 * The panels for one product, as on the website: what the admin typed, and the
 * standard text for that kind of oil in any box left empty.
 */
fun factsFor(own: Map<String, String>, standard: JSONObject?, hindi: Boolean): Facts? {
    val i = if (hindi) 1 else 0
    fun pick(key: String) = standard?.optJSONArray(key)?.optString(i).orEmpty()
    fun typed(key: String) = (if (hindi) own["${key}_hi"] else null) ?: own[key].orEmpty()
    fun lines(value: String) = value.split("\n").map { it.trim() }.filter { it.isNotEmpty() }

    val ownRows = nutritionLines(typed("rows"))
    val rows = ownRows.ifEmpty {
        val list = standard?.optJSONArray("rows")
        (0 until (list?.length() ?: 0)).map { list!!.getJSONArray(it).let { row -> row.getJSONArray(0).getString(i) to row.getString(1) } }
    }
    val points = lines(typed("points")).ifEmpty {
        val list = standard?.optJSONArray("points")
        (0 until (list?.length() ?: 0)).map { list!!.getJSONArray(it).getString(i) }
    }
    val facts = Facts(
        rows = rows,
        basis = typed("basis").ifEmpty {
            if (ownRows.isEmpty()) pick("basis") else if (hindi) "प्रति 100 ग्राम" else "Per 100 g"
        },
        typical = ownRows.isEmpty() && rows.isNotEmpty(),
        // The standard link says nothing about other figures.
        source = own["source"].orEmpty().ifEmpty { if (ownRows.isEmpty()) standard?.optString("source").orEmpty() else "" },
        points = points,
        uses = typed("uses").ifEmpty { pick("uses") },
        note = typed("note").ifEmpty { pick("note") },
    )
    return facts.takeIf { rows.isNotEmpty() || points.isNotEmpty() || it.uses.isNotEmpty() || it.note.isNotEmpty() }
}

