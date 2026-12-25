"use strict";

/**
 * Tells the mill about a new order on Telegram.  It is off unless both settings are there,
 * and it never holds up or fails an order.
 *
 * The alert is the customer's Order details picture, which carries their name, phone and
 * address, with the items and money as its caption and buttons that open the order in the app
 * or on the website.  If the
 * picture cannot be made or sent, the words go alone, without the customer's details.
 */

const { receiptPicture } = require("./receipt-picture");

function orderMessage(order) {
  const how = order.method === "delivery" ? `Home delivery on ${order.deliveryDate}` : "Store pickup";
  const extras = [order.fee && `delivery fee ₹${order.fee}`, order.discount && `discount ₹${order.discount}`].filter(Boolean);
  const items = order.items.map((i) => `${i.qty} × ${i.name} ${i.weight}`);
  const total = `Total ₹${order.total}, cash${extras.length ? ` (${extras.join(", ")})` : ""}`;
  const words = [`New order #${order.number}`, how, ...items, total].join("\n");
  // A picture's caption holds 1024 characters; a long order's items are in the picture anyway.
  return words.length <= 1024 ? words : [`New order #${order.number}`, how, total].join("\n");
}

function createOrderAlert({ token, chatId, api = "https://api.telegram.org", siteUrl }) {
  const on = Boolean(token && chatId);

  // Only the status or kind of error is logged: the address of a request has the bot's token in it.
  const post = async (method, options, what) => {
    try {
      const res = await fetch(`${api}/bot${token}/${method}`, { method: "POST", signal: AbortSignal.timeout(15000), ...options });
      if (res.ok) return true;
      console.warn(`${what} was refused (${res.status}).`);
    } catch (error) {
      console.warn(`${what} could not be sent (${error.name}).`);
    }
    return false;
  };

  const send = async (order) => {
    if (!on) return;
    const text = orderMessage(order);
    // Telegram refuses a button that does not lead to a public https address.
    const buttons = siteUrl.startsWith("https://")
      ? {
          inline_keyboard: [
            [
              { text: "Open in app", url: `${siteUrl}/open?order=${order.number}` },
              { text: "Open website", url: `${siteUrl}/admin/orders?order=${order.number}` },
            ],
          ],
        }
      : undefined;

    let png;
    try {
      png = await receiptPicture(order, siteUrl);
    } catch (error) {
      console.warn(`The picture for order #${order.number} could not be drawn: ${error.message}`);
    }
    if (png) {
      const form = new FormData();
      form.set("chat_id", chatId);
      form.set("caption", text);
      if (buttons) form.set("reply_markup", JSON.stringify(buttons));
      form.set("photo", new Blob([png], { type: "image/png" }), `order-${order.number}.png`);
      if (await post("sendPhoto", { body: form }, `Telegram picture for order #${order.number}`)) return;
    }
    await post(
      "sendMessage",
      {
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ chat_id: chatId, text, reply_markup: buttons, link_preview_options: { is_disabled: true } }),
      },
      `Telegram alert for order #${order.number}`
    );
  };
  return { on, send };
}

module.exports = { createOrderAlert };
