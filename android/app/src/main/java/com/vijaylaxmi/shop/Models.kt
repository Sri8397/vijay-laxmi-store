package com.vijaylaxmi.shop

import org.json.JSONObject

data class Product(
    val id: String,
    val category: String,
    val name: String,
    val nameHi: String,
    val weight: String,
    val price: Int,
    val stock: Int,
    val image: String,
    val description: String,
    val descriptionHi: String,
    val active: Boolean = true, // only the admin ever sees a hidden one
    /** The admin's own nutrition and "good to know" text, box by box. */
    val info: Map<String, String> = emptyMap(),
    /** How many orders it is in, told to the admin only; an ordered product cannot be deleted. */
    val ordered: Int = 0,
)

data class Category(val id: String, val name: String, val nameHi: String)

data class User(val id: String, val name: String, val phone: String, val address: String, val role: String) {
    val isAdmin get() = role == "admin"
}

data class Customer(val id: String, val name: String, val phone: String)

data class CartLine(val id: String, val qty: Int)

data class Position(val lat: Double, val lng: Double, val accuracy: Double)

data class OrderDraft(
    val method: String,
    val name: String,
    val phone: String,
    val address: String,
    val notes: String,
    val location: Position?,
    val items: List<CartLine>,
)

data class OrderItem(val id: String, val qty: Int, val name: String, val nameHi: String, val weight: String, val price: Int)

data class Order(
    val id: String,
    val number: Int,
    val items: List<OrderItem>,
    val total: Int,
    val fee: Int,
    val discount: Int,
    val method: String,
    val name: String,
    val phone: String,
    val address: String,
    val notes: String,
    val deliveryDate: String,
    val status: String,
    val created: String,
) {
    val delivery get() = method == "delivery"
    val cancelled get() = status == "cancelled"
    val onTheWay get() = status != "delivered" && status != "cancelled"
}

data class Review(val id: String, val name: String, val rating: Int, val text: String, val created: String, val mine: Boolean)

// optString turns a JSON null into the word "null".
private fun JSONObject.text(key: String) = if (isNull(key)) "" else optString(key)

fun product(o: JSONObject) = Product(
    o.getString("id"), o.text("category"), o.text("name"), o.text("name_hi"), o.text("weight"),
    o.optInt("price"), o.optInt("stock"), o.text("image"), o.text("description"), o.text("description_hi"), o.optBoolean("active", true),
    o.optJSONObject("info")?.let { info -> info.keys().asSequence().associateWith { info.getString(it) } }.orEmpty(),
    o.optInt("ordered"),
)

fun category(o: JSONObject) = Category(o.getString("id"), o.text("name"), o.text("name_hi"))

fun user(o: JSONObject) = User(o.getString("id"), o.text("name"), o.text("phone"), o.text("address"), o.text("role"))

fun order(o: JSONObject): Order {
    val items = o.getJSONArray("items")
    return Order(
        id = o.getString("id"),
        number = o.getInt("number"),
        items = (0 until items.length()).map {
            val i = items.getJSONObject(it)
            OrderItem(i.text("id"), i.optInt("qty"), i.text("name"), i.text("name_hi"), i.text("weight"), i.optInt("price"))
        },
        total = o.optInt("total"),
        fee = o.optInt("fee"),
        discount = o.optInt("discount"),
        method = o.text("method"),
        name = o.text("name"),
        phone = o.text("phone"),
        address = o.text("address"),
        notes = o.text("notes"),
        deliveryDate = o.text("deliveryDate"),
        status = o.text("status"),
        created = o.text("created"),
    )
}

fun review(o: JSONObject) = Review(
    o.getString("id"), o.text("name"), o.optInt("rating"), o.text("text"), o.text("created"), o.optBoolean("mine"),
)
