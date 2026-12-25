"use strict";

/**
 * The customer's Order details picture, drawn on the server for the mill's Telegram alert.
 * The drawing, the QR code and the sums come from the website's own files.
 */

const path = require("path");
const { pathToFileURL } = require("url");

// The website's English words for what is on the receipt.
const WORDS = {
  order: "Order",
  delivery: "Home Delivery",
  pickup: "Store Pickup",
  when: "When",
  where: "Where",
  customer: "Customer",
  payment: "Payment",
  atMill: "Collect at the mill",
  hours: "Mon–Sat · 8:00 AM – 8:00 PM",
  cod: "Cash on Delivery (COD)",
  codPickup: "Pay at pickup",
  deliveryFee: "Delivery fee",
  discount: "Discount",
  toPay: "To pay in cash",
};

const rupees = (n) => `₹${n.toLocaleString("en-IN")}`;
const day = (value) =>
  new Date(value).toLocaleDateString("en-IN", { weekday: "short", day: "numeric", month: "short", timeZone: "Asia/Kolkata" });

let loaded;
function load() {
  loaded ??= (async () => {
    const { createCanvas, GlobalFonts, Path2D } = require("@napi-rs/canvas");
    // The website's fonts, so the picture looks the same and the server needs none of its own.
    const families = [
      ["anek-latin", "latin"],
      ["anek-latin", "latin-ext"],
      ["anek-devanagari", "devanagari"],
    ].map(([name, subset]) => {
      const file = require.resolve(`@fontsource-variable/${name}/files/${name}-${subset}-wght-normal.woff2`);
      GlobalFonts.registerFromPath(file, `shop-${subset}`);
      return `"shop-${subset}"`;
    });
    const web = (file) => import(pathToFileURL(path.join(__dirname, "..", "web", "src", "lib", file)).href);
    const [{ drawReceipt }, { qrArt }, { chargeRows }, { showAddress }] = await Promise.all(
      ["receipt-draw.js", "qr.js", "charges.js", "address.js"].map(web)
    );
    return { createCanvas, Path2D, family: families.join(", "), drawReceipt, qrArt, chargeRows, showAddress };
  })();
  return loaded;
}

/** A PNG of a newly placed order. */
async function receiptPicture(order, siteUrl) {
  const { createCanvas, Path2D, family, drawReceipt, qrArt, chargeRows, showAddress } = await load();
  const delivery = order.method === "delivery";
  const spec = {
    title: "Vijay Laxmi Oil & Flour Mill",
    subtitle: `${WORDS[order.method]} · ${day(order.created)}`,
    code: qrArt(`${siteUrl}/admin?order=${order.number}`),
    heading: `${WORDS.order} #${order.number}`,
    facts: [
      [WORDS.when, delivery ? `${day(order.deliveryDate)}, 7–8 PM` : WORDS.hours],
      [WORDS.where, delivery ? showAddress(order.address) : WORDS.atMill],
      [WORDS.customer, `${order.name} · ${order.phone}`],
      [WORDS.payment, delivery ? WORDS.cod : WORDS.codPickup],
    ],
    items: [
      ...order.items.map((i) => [`${i.name}, ${i.weight} × ${i.qty}`, rupees(i.price * i.qty)]),
      ...chargeRows(order, (key) => WORDS[key], rupees),
    ],
    total: [WORDS.toPay, rupees(order.total)],
  };
  const canvas = createCanvas(1, 1);
  drawReceipt(canvas, spec, { Path2D, family });
  return canvas.toBuffer("image/png");
}

module.exports = { receiptPicture };
