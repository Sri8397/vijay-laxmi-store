"use strict";

/**
 * Orders.  Prices and stock always come from the shop's own products; what the
 * browser says an item costs is ignored.
 */

const crypto = require("crypto");
const { InvalidInput, text, whole } = require("./catalog");
const { cleanProfile } = require("./auth");
const MILL = require("./mill.json");

const CUTOFF_HOUR = 17; // Order by 5 PM for delivery the same evening.
const MAX_LINES = 30;
const MAX_QTY = 99;
// Cash is paid later, so one account may not hold the whole stock in unpaid orders.
const MAX_OPEN = 5;

/** The next status an order may move to. */
const NEXT = {
  delivery: { pending: "confirmed", confirmed: "out_for_delivery", out_for_delivery: "delivered" },
  pickup: { pending: "confirmed", confirmed: "ready", ready: "delivered" },
};

const istParts = (date) => {
  const shifted = new Date(date.getTime() + 330 * 60000); // India is UTC+5:30 all year.
  return { day: shifted.toISOString().slice(0, 10), hour: shifted.getUTCHours(), weekday: shifted.getUTCDay() };
};

/** The evening a delivery goes out.  The mill is closed on Sundays. */
function deliveryDate(now = new Date()) {
  let date = now;
  let { hour, weekday, day } = istParts(date);
  if (hour >= CUTOFF_HOUR || weekday === 0) {
    do {
      date = new Date(date.getTime() + 864e5);
      ({ weekday, day } = istParts(date));
    } while (weekday === 0);
  }
  return day;
}

/** Straight-line distance; a flat map is accurate enough over a few kilometres. */
function metresFromMill({ lat, lng }) {
  const degree = 111320; // metres in one degree of latitude
  return Math.hypot((lat - MILL.lat) * degree, (lng - MILL.lng) * degree * Math.cos((MILL.lat * Math.PI) / 180));
}

/** Home delivery needs the customer's location, sent by their browser.  It is checked, not saved. */
function checkLocation(location) {
  const { lat, lng, accuracy } = location ?? {};
  if (![lat, lng, accuracy].every(Number.isFinite) || accuracy < 0) throw new InvalidInput("Share your location to order home delivery.");
  if (accuracy > MILL.maxErrorMetres) {
    throw new InvalidInput("Your location is not exact enough. Turn on precise location and try again.");
  }
  if (metresFromMill({ lat, lng }) > MILL.rangeMetres) throw new InvalidInput("Home delivery is only within 2 km of the mill.");
}

/**
 * The delivery fee and discount for a basket, worked out from what its items cost.
 * The numbers are in mill.json; the website and app follow the same rule.
 */
function charges(subtotal, method) {
  const fee = method === "delivery" ? (MILL.deliveryFees.find((tier) => subtotal < tier.below)?.fee ?? 0) : 0;
  const discount = subtotal >= MILL.discount.from ? Math.ceil((subtotal * MILL.discount.percent) / 100) : 0;
  return { fee, discount, total: subtotal + fee - discount };
}

const parse = (row) => row && JSON.parse(row.data);

const listOrders = async (db, userId) =>
  (
    await db.query(
      `SELECT data FROM orders ${userId ? "WHERE user_id = ?" : ""} ORDER BY number DESC LIMIT 500`,
      userId ? [userId] : []
    )
  ).map(parse);

async function placeOrder(db, user, input, now = new Date()) {
  const method = input.method === "pickup" ? "pickup" : input.method === "delivery" ? "delivery" : null;
  if (!method) throw new InvalidInput("Choose home delivery or store pickup.");

  const lines = Array.isArray(input.items) ? input.items : [];
  if (!lines.length) throw new InvalidInput("Your cart is empty.");
  if (lines.length > MAX_LINES) throw new InvalidInput("Your cart has too many lines.");
  const wanted = new Map();
  for (const line of lines) {
    if (typeof line?.id !== "string" || !line.id || line.id.length > 64) throw new InvalidInput("Something in your cart is not valid. Remove it and try again.");
    const qty = (wanted.get(line.id) || 0) + whole(line.qty, "Quantity", 1, MAX_QTY);
    wanted.set(line.id, whole(qty, "Quantity", 1, MAX_QTY));
  }

  const contact = cleanProfile({ name: input.name, phone: input.phone, address: input.address });
  if (method === "delivery") {
    if (!contact.address) throw new InvalidInput("Address is required for home delivery.");
    if (contact.address.length < 10) throw new InvalidInput("Enter your full address.");
    checkLocation(input.location);
  }
  const notes = text(input.notes, "Notes", 300, false, true);

  // Stock and the order change together or not at all.
  return db.tx(async (tx) => {
    const mine = (await tx.query("SELECT data FROM orders WHERE user_id = ?", [user.id])).map(parse);
    if (mine.filter((o) => o.status !== "delivered" && o.status !== "cancelled").length >= MAX_OPEN) {
      throw new InvalidInput(`You have ${MAX_OPEN} orders in progress. Wait for one to finish, or call the mill.`);
    }
    const items = [];
    for (const [id, qty] of wanted) {
      const product = await tx.get("SELECT * FROM products WHERE id = ? AND active = 1", [id]);
      if (!product) throw new InvalidInput("Something in your cart is no longer sold. Remove it and try again.");
      if (product.stock < qty) {
        throw new InvalidInput(product.stock ? `Only ${product.stock} of ${product.name} left.` : `${product.name} is out of stock.`);
      }
      await tx.run("UPDATE products SET stock = stock - ? WHERE id = ?", [qty, id]);
      const { name, name_hi, weight, price } = product;
      items.push({ id, qty, name, name_hi, weight, price });
    }
    const { last } = await tx.get("SELECT MAX(number) AS last FROM orders");
    const order = {
      id: crypto.randomUUID(),
      number: (last || 1000) + 1,
      userId: user.id,
      items,
      ...charges(items.reduce((sum, i) => sum + i.price * i.qty, 0), method),
      method,
      ...contact,
      address: method === "delivery" ? contact.address : "",
      notes,
      deliveryDate: method === "delivery" ? deliveryDate(now) : "",
      status: "pending",
      created: now.toISOString(),
    };
    await tx.run("INSERT INTO orders (number, id, user_id, data) VALUES (?, ?, ?, ?)", [
      order.number,
      order.id,
      order.userId,
      JSON.stringify(order),
    ]);
    return order;
  });
}

/** `check` may refuse the order before it changes, inside the same transaction. */
function setStatus(db, id, status, check) {
  return db.tx(async (tx) => {
    const order = parse(await tx.get("SELECT data FROM orders WHERE id = ?", [id]));
    check?.(order);
    if (!order) throw new InvalidInput("Order not found.");
    const open = order.status !== "delivered" && order.status !== "cancelled";
    if (status === "cancelled" && open) {
      for (const item of order.items) {
        await tx.run("UPDATE products SET stock = stock + ? WHERE id = ?", [item.qty, item.id]);
      }
    } else if (NEXT[order.method][order.status] !== status) {
      throw new InvalidInput("This order cannot change to that status.");
    }
    order.status = status;
    await tx.run("UPDATE orders SET data = ? WHERE id = ?", [JSON.stringify(order), id]);
    return order;
  });
}

module.exports = { placeOrder, setStatus, listOrders, deliveryDate, charges };
