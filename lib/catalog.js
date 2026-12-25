"use strict";

/**
 * Products: what a new shop starts with, and what counts as a valid product.
 *
 * The oils come from the mill: mustard oil's ₹220 from its preview site, the
 * other four from the price labels in a photo of its shelf.  Bottle size (1 L)
 * and stock are assumed.  Hidden products have sample prices: set the real ones
 * in the admin dashboard before showing them.
 */

const crypto = require("crypto");

// What a new shop starts with, as id, name and Hindi name.  The admin adds, renames and removes them.
const CATEGORIES = [["oil", "Oils", "तेल"], ["flour", "Flours", "आटा"], ["spice", "Spices", "मसाले"]];
const MAX_CATEGORIES = 12;

const PHOTO = (id) =>
  `https://images.pexels.com/photos/${id}/pexels-photo-${id}.jpeg?auto=compress&cs=tinysrgb&dpr=2&h=650&w=940`;
const BOTTLE =
  "https://customer-assets-m6fa6gv7.emergentagent.net/job_vijya-groceries/artifacts/liiriref_IMG-20260207-WA0008.jpg";

const SEED = [
  ["mustard-oil-1l", "oil", "Kacchi Ghani Mustard Oil", "कच्ची घानी सरसों तेल", "1 L", 220, BOTTLE,
    "Cold-pressed mustard oil with its natural sharpness and aroma.", "प्राकृतिक झाँस और ख़ुशबू वाला कोल्ड-प्रेस्ड सरसों तेल।"],
  ["groundnut-oil-1l", "oil", "Groundnut Oil", "मूंगफली तेल", "1 L", 200, "/products/groundnut-oil.jpg",
    "Oil pressed from groundnuts.", "मूंगफली से निकाला तेल।"],
  ["flaxseed-oil-1l", "oil", "Flaxseed Oil", "तीसी तेल", "1 L", 200, "/products/flaxseed-oil.jpg",
    "Oil pressed from flaxseed (tisi).", "तीसी से निकाला तेल।"],
  ["yellow-mustard-oil-1l", "oil", "Yellow Mustard Oil", "पीला सरसों तेल", "1 L", 210, "/products/yellow-mustard-oil.jpg",
    "Oil pressed from yellow mustard.", "पीली सरसों से निकाला तेल।"],
  ["sesame-oil-1l", "oil", "Sesame Oil", "तिल तेल", "1 L", 235, "/products/sesame-oil.jpg",
    "Oil pressed from sesame (til).", "तिल से निकाला तेल।"],
];

// Waiting for the mill's sizes and prices, so not shown to customers yet.
const HIDDEN = [
  ["coconut-oil-500ml", "oil", "Coconut Oil", "नारियल तेल", "500 ml", 180, PHOTO(15020644),
    "Pure pressed coconut oil.", "शुद्ध नारियल तेल।"],
  ["wheat-flour-5kg", "flour", "Stone-ground Wheat Atta", "चक्की गेहूँ आटा", "5 kg", 240, PHOTO(6294374),
    "Whole wheat flour, stone-ground.", "पत्थर की चक्की में पिसा गेहूँ का आटा।"],
  ["multigrain-flour-2kg", "flour", "Multigrain Atta", "मल्टीग्रेन आटा", "2 kg", 150, PHOTO(6294374),
    "Wheat milled together with other grains.", "गेहूँ और दूसरे अनाजों का आटा।"],
  ["sattu-1kg", "flour", "Sattu", "सत्तू", "1 kg", 160, PHOTO(6294374),
    "Roasted gram flour for sharbat and litti.", "शरबत और लिट्टी के लिए भुने चने का सत्तू।"],
  ["sabji-masala-200g", "spice", "Sabji Masala", "सब्ज़ी मसाला", "200 g", 90, PHOTO(30296301),
    "A freshly blended masala for everyday vegetables.", "रोज़ की सब्ज़ी के लिए ताज़ा मिश्रित मसाला।"],
];

// Higher-priced sizes and speciality oils.  Every price here is a sample, and
// the 5 L ones borrow the 1 L photo: correct them in the admin dashboard.
const PREMIUM = [
  ["mustard-oil-5l", "oil", "Kacchi Ghani Mustard Oil", "कच्ची घानी सरसों तेल", "5 L", 1050, BOTTLE,
    "Cold-pressed mustard oil in the family size.", "परिवार के लिए बड़े पैक में कोल्ड-प्रेस्ड सरसों तेल।"],
  ["groundnut-oil-5l", "oil", "Groundnut Oil", "मूंगफली तेल", "5 L", 950, "/products/groundnut-oil.jpg",
    "Groundnut oil in the family size.", "परिवार के लिए बड़े पैक में मूंगफली तेल।"],
  ["flaxseed-oil-5l", "oil", "Flaxseed Oil", "तीसी तेल", "5 L", 950, "/products/flaxseed-oil.jpg",
    "Flaxseed (tisi) oil in the family size.", "परिवार के लिए बड़े पैक में तीसी तेल।"],
  ["yellow-mustard-oil-5l", "oil", "Yellow Mustard Oil", "पीला सरसों तेल", "5 L", 1000, "/products/yellow-mustard-oil.jpg",
    "Yellow mustard oil in the family size.", "परिवार के लिए बड़े पैक में पीला सरसों तेल।"],
  ["sesame-oil-5l", "oil", "Sesame Oil", "तिल तेल", "5 L", 1125, "/products/sesame-oil.jpg",
    "Sesame (til) oil in the family size.", "परिवार के लिए बड़े पैक में तिल तेल।"],
  ["virgin-coconut-oil-1l", "oil", "Virgin Coconut Oil", "वर्जिन नारियल तेल", "1 L", 650, PHOTO(15020644),
    "Unrefined coconut oil.", "बिना रिफ़ाइन किया नारियल तेल।"],
  ["almond-oil-250ml", "oil", "Almond Oil", "बादाम तेल", "250 ml", 550, "",
    "Oil pressed from almonds.", "बादाम से निकाला तेल।"],
];

const rows = (list, active) =>
  list.map(([id, category, name, name_hi, weight, price, image, description, description_hi]) => ({
    id, category, name, name_hi, weight, price, image, description, description_hi, stock: 50, active,
  }));

/** Each batch is added to a shop once, so a later batch also reaches shops that already exist. */
const BATCHES = [
  ["seeded", [...rows(SEED, true), ...rows(HIDDEN, false)]],
  ["seeded_premium", rows(PREMIUM, true)],
];

class InvalidInput extends Error {}

// Invisible control characters, and the marks that make text read backwards.
const CONTROL = /[\u0000-\u0008\u000B-\u001F\u007F-\u009F\u202A-\u202E\u2066-\u2069]/;

/**
 * Takes text only: a number, list or object is refused, never turned into words.
 * `lines` allows more than one line.
 */
const text = (value, label, max, required = true, lines = false) => {
  if (value !== undefined && value !== null && typeof value !== "string") throw new InvalidInput(`${label} is not valid.`);
  const out = (value ?? "").replace(/\r\n?/g, "\n").trim();
  if (required && !out) throw new InvalidInput(`${label} is required.`);
  if (out.length > max) throw new InvalidInput(`${label} is too long.`);
  if (CONTROL.test(out) || (!lines && /[\t\n]/.test(out))) throw new InvalidInput(`${label} has characters that are not allowed.`);
  return out;
};

/** How many letters, in any script.  Numbers and symbols alone do not name anything. */
const letters = (value) => value.match(/\p{L}/gu)?.length ?? 0;

/** A number, or plain digits: not true, [5], "1e3" or "0x10". */
const whole = (value, label, min, max) => {
  const out = typeof value === "number" || (typeof value === "string" && /^\d{1,9}$/.test(value)) ? Number(value) : NaN;
  if (!Number.isInteger(out) || out < min || out > max) {
    throw new InvalidInput(`${label} must be a whole number from ${min} to ${max}.`);
  }
  return out;
};

const isWebAddress = (value) => {
  if (!/^https:\/\/[^\s"'<>\\]+$/i.test(value)) return false;
  try {
    return new URL(value).hostname.includes(".");
  } catch {
    return false;
  }
};

// The optional panels on a product page: what each box is called, how long it may be,
// and whether it may run over several lines.
const FACTS = [
  ["basis", "Nutrition is per", 40],
  ["rows", "Nutrition", 900, true],
  ["points", "Good to know", 600, true],
  ["uses", "Best for", 200],
  ["note", "Please note", 400, true],
];

/** Returns only the boxes that were filled in. */
function cleanFacts(input) {
  if (input === undefined || input === null) return {};
  if (typeof input !== "object" || Array.isArray(input)) throw new InvalidInput("Nutrition and good to know are not valid.");
  const out = {};
  for (const suffix of ["", "_hi"]) {
    for (const [key, label, max, lines] of FACTS) {
      const value = text(input[key + suffix], suffix ? `${label} (Hindi)` : label, max, false, lines);
      if (value) out[key + suffix] = value;
    }
    const rows = (out[`rows${suffix}`] ?? "").split("\n").filter((line) => line.trim());
    if (rows.length > 12) throw new InvalidInput("Nutrition can have 12 lines at most.");
    if (rows.some((line) => !/^[^:]{1,40}:\s*\S.{0,29}$/.test(line.trim()))) {
      throw new InvalidInput("Write each nutrition line as name: amount, such as Energy: 884 kcal.");
    }
    for (const line of rows) {
      const [name, ...rest] = line.split(":");
      const amount = rest.join(":").trim();
      if (!letters(name)) throw new InvalidInput("Name each nutrient in words, such as Energy.");
      if (/^[-−]/.test(amount) || !/[\p{L}\p{N}]/u.test(amount)) {
        throw new InvalidInput(`The amount of ${name.trim()} cannot be negative or only symbols.`);
      }
    }
    if ((out[`points${suffix}`] ?? "").split("\n").filter((line) => line.trim()).length > 6) {
      throw new InvalidInput("Good to know can have 6 lines at most.");
    }
  }
  const source = text(input.source, "Source link", 300, false);
  if (source && !isWebAddress(source)) throw new InvalidInput("Source link must start with https://.");
  if (source) out.source = source;
  return out;
}

/** Checks a category's two names.  `others` are the ones it must not be confused with. */
function cleanCategory(input, others) {
  const name = text(input.name, "Category name", 30);
  const name_hi = text(input.name_hi, "Category name in Hindi", 30, false);
  if (letters(name) < 2 || (name_hi && !letters(name_hi))) throw new InvalidInput("Name the category in words.");
  if (others.some((c) => c.name.toLowerCase() === name.toLowerCase())) {
    throw new InvalidInput("There is already a category with that name.");
  }
  return { name, name_hi };
}

/** A short id for the address bar, such as "dry-fruits".  "all", "low" and "hidden" already mean something. */
function categoryId(name, taken) {
  const base = name.toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-+|-+$/g, "") || "category";
  let id = base;
  for (let n = 2; [...taken, "all", "low", "hidden"].includes(id); n++) id = `${base}-${n}`;
  return id;
}

/** Checks a product sent by the admin and returns only the fields a product has. */
function cleanProduct(input, categories, id = crypto.randomUUID()) {
  if (!categories.includes(input.category)) throw new InvalidInput("Choose a category.");
  const image = text(input.image, "Image URL", 600, false);
  // A web address, a photo kept in web/static/products, or one the admin added.
  if (image && !isWebAddress(image) && !/^\/(products\/[\w-]+\.(jpg|png)|photos\/[\w-]+\.jpg)$/i.test(image)) {
    throw new InvalidInput("Image must start with https:// or be a /products/ photo.");
  }
  if (input.active !== undefined && typeof input.active !== "boolean") throw new InvalidInput("Show in the shop must be on or off.");
  const name = text(input.name, "Name", 80);
  const name_hi = text(input.name_hi, "Hindi name", 80, false);
  if (letters(name) < 2 || (name_hi && !letters(name_hi))) throw new InvalidInput("Name the product in words.");
  const weight = text(input.weight, "Size", 30);
  // Some number above zero, in any script, and no minus in front.
  if (!/(?![0०])\p{Nd}/u.test(weight) || /^[-−]/.test(weight)) {
    throw new InvalidInput("Give the size as a number above zero, such as 1 L or 500 g.");
  }
  return {
    id,
    category: input.category,
    name,
    name_hi,
    weight,
    price: whole(input.price, "Price", 1, 100000),
    stock: whole(input.stock, "Stock", 0, 100000),
    image,
    description: text(input.description, "Description", 600, false, true),
    description_hi: text(input.description_hi, "Hindi description", 600, false, true),
    active: input.active ?? true,
    info: cleanFacts(input.info),
  };
}

module.exports = { BATCHES, CATEGORIES, MAX_CATEGORIES, cleanCategory, categoryId, cleanProduct, InvalidInput, text, whole };
