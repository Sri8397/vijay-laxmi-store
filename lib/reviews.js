"use strict";

/** Product reviews.  Only someone who has received the product can write one. */

const crypto = require("crypto");
const { InvalidInput, text, whole } = require("./catalog");
const { listOrders } = require("./orders");

const hasReceived = async (db, user, productId) =>
  (await listOrders(db, user.id)).some((o) => o.status === "delivered" && o.items.some((i) => i.id === productId));

/** The reviews of a product, marking the visitor's own. */
async function productReviews(db, productId, user) {
  const rows = await db.query("SELECT * FROM reviews WHERE product_id = ? ORDER BY created DESC", [productId]);
  return {
    reviews: rows.map((r) => ({
      id: r.id,
      name: r.name,
      rating: r.rating,
      text: r.text,
      created: r.created,
      mine: r.user_id === user?.id,
    })),
  };
}

/** One review per person per product; writing again replaces it. */
async function saveReview(db, productId, user, input, now = new Date()) {
  const rating = whole(input.rating, "Rating", 1, 5);
  const words = text(input.text, "Review", 500, false, true);
  if (!(await hasReceived(db, user, productId))) {
    throw new InvalidInput("You can review this after your order is delivered.");
  }
  await db.run(
    "INSERT OR REPLACE INTO reviews (id, product_id, user_id, name, rating, text, created) VALUES (?, ?, ?, ?, ?, ?, ?)",
    // Only the first name is shown to other people.
    [crypto.randomUUID(), productId, user.id, user.name.split(/\s+/)[0], rating, words, now.toISOString()]
  );
}

/** Its writer or the admin may remove a review. */
const removeReview = (db, id, user) =>
  user.role === "admin"
    ? db.run("DELETE FROM reviews WHERE id = ?", [id])
    : db.run("DELETE FROM reviews WHERE id = ? AND user_id = ?", [id, user.id]);

module.exports = { productReviews, saveReview, removeReview };
