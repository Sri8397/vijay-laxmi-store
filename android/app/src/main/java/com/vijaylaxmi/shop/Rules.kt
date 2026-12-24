package com.vijaylaxmi.shop

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min

const val PHONE = "+91 80840 22071"
const val TEL = "tel:+918084022071"
const val MAX_LINES = 30 // the server takes no more
const val MAX_QTY = 99

/** Rupees with Indian grouping: ₹1,00,000. */
fun rupees(n: Int): String {
    val s = n.toString()
    if (s.length <= 3) return "₹$s"
    val head = s.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
    return "₹$head,${s.takeLast(3)}"
}

/** The same test the server makes, so a mistake shows before anything is sent. */
fun validPhone(value: String) = Regex("(\\+91|0)?[6-9]\\d{9}").matches(value.replace(Regex("[ -]"), "").trim())

data class Address(val house: String = "", val area: String = "", val landmark: String = "", val pincode: String = "") {
    /** Saved as one piece of text, a line for each part, as the website does. */
    fun join(): String {
        val lines = listOf(house, area, landmark, pincode).map { it.trim() }
        return if (lines.any { it.isNotEmpty() }) lines.joinToString("\n") else ""
    }

    val complete get() = house.isNotBlank() && area.isNotBlank() && Regex("\\d{6}").matches(pincode)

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

    val ownRows = lines(typed("rows")).map { it.substringBefore(':').trim() to it.substringAfter(':').trim() }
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
        source = if (ownRows.isEmpty()) standard?.optString("source").orEmpty() else own["source"].orEmpty(),
        points = points,
        uses = typed("uses").ifEmpty { pick("uses") },
        note = typed("note").ifEmpty { pick("note") },
    )
    return facts.takeIf { rows.isNotEmpty() || points.isNotEmpty() || it.uses.isNotEmpty() || it.note.isNotEmpty() }
}

