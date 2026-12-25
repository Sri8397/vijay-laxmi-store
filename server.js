"use strict";

const http = require("http");
const fs = require("fs");
const path = require("path");
const zlib = require("zlib");
const { openDb, insertProduct, updateProduct, listProducts, listCategories, orderCounts } = require("./lib/db");
const { createAuth, publicUser, phoneOf } = require("./lib/auth");
const { cleanProduct, cleanCategory, categoryId, MAX_CATEGORIES, InvalidInput } = require("./lib/catalog");
const { placeOrder, setStatus, listOrders } = require("./lib/orders");
const { cleanPhoto, savePhoto, readPhoto, dropPhoto } = require("./lib/photos");
const { productReviews, saveReview, removeReview } = require("./lib/reviews");
const { pageInfo, withPageInfo, sitemap, robots } = require("./lib/page-info");
const { createOrderAlert } = require("./lib/telegram");

const PORT = Number(process.env.PORT) || 3600;
// A hosted copy needs HOST=0.0.0.0; on its own the server is for this computer only.
const HOST = process.env.HOST || "127.0.0.1";
const SITE_URL = (process.env.SITE_URL || process.env.RENDER_EXTERNAL_URL || `http://${HOST}:${PORT}`).replace(/\/+$/, "");
const SECURE = SITE_URL.startsWith("https://");
const orderAlert = createOrderAlert({
  token: process.env.TELEGRAM_BOT_TOKEN,
  chatId: process.env.TELEGRAM_CHAT_ID,
  api: process.env.TELEGRAM_API_URL, // only the tests point this elsewhere
  siteUrl: SITE_URL,
});
const DIST_DIR = path.join(__dirname, "dist");
const SAVED_DIR = path.resolve(__dirname, process.env.SAVED_DIR || "saved");

const TURSO_URL = process.env.TURSO_DATABASE_URL;

// A free host forgets its own files when it sleeps, and the orders with them.
if (process.env.RENDER && !TURSO_URL) {
  console.error("Set TURSO_DATABASE_URL and TURSO_AUTH_TOKEN: a database file here would be lost.");
  process.exit(1);
}

// Proves the Play Store app and this site belong together, so the app opens
// without a browser bar.  Both values come from Play Console.
const { ANDROID_PACKAGE, ANDROID_CERT_SHA256 } = process.env;
const ANDROID_APP =
  ANDROID_PACKAGE && ANDROID_CERT_SHA256
    ? [
        {
          relation: ["delegate_permission/common.handle_all_urls"],
          target: {
            namespace: "android_app",
            package_name: ANDROID_PACKAGE,
            sha256_cert_fingerprints: ANDROID_CERT_SHA256.split(",").map((f) => f.trim()),
          },
        },
      ]
    : [];

let db;
let auth;

class HttpError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

/* ── Limits on guessing passwords and making accounts ─────────────── */

const attempts = new Map();
const MAX_TRACKED = 5000;
function limit(key, max, minutes) {
  const now = Date.now();
  if (attempts.size >= MAX_TRACKED) {
    // Old ones go first; flooding it must not clear everyone's limit at once.
    for (const [old, entry] of attempts) if (entry.until < now || attempts.size >= MAX_TRACKED) attempts.delete(old);
  }
  const entry = attempts.get(key);
  if (!entry || entry.until < now) return attempts.set(key, { count: 1, until: now + minutes * 60000 });
  if (++entry.count > max) throw new HttpError(429, "Too many tries. Wait a few minutes and try again.");
}

// Render sits behind several proxies, so the end of X-Forwarded-For is one of theirs; the visitor's own
// address is in CF-Connecting-IP, which Cloudflare writes over whatever was sent.  Elsewhere, the last
// address in the list is the one the proxy saw.  On your own computer anyone could write either header.
const ON_RENDER = Boolean(process.env.RENDER);
const clientIp = (req) =>
  String(
    (ON_RENDER && req.headers["cf-connecting-ip"]) || (SECURE && req.headers["x-forwarded-for"]) || req.socket.remoteAddress
  )
    .split(",")
    .pop()
    .trim();

/* ── API ──────────────────────────────────────────────────────────── */

function readJson(req, maxBytes) {
  // Another site cannot send this content type without the browser asking first.
  if (!/^application\/json\b/i.test(req.headers["content-type"] || "")) {
    throw new HttpError(415, "Send JSON.");
  }
  return new Promise((resolve, reject) => {
    const chunks = [];
    let size = 0;
    req.on("data", (chunk) => {
      size += chunk.length;
      if (size > maxBytes) return reject(new HttpError(413, "Too much data."));
      chunks.push(chunk);
    });
    req.on("end", () => {
      try {
        const body = JSON.parse(Buffer.concat(chunks).toString("utf8") || "{}");
        if (!body || typeof body !== "object" || Array.isArray(body)) throw new Error();
        resolve(body);
      } catch {
        reject(new HttpError(400, "That is not valid JSON."));
      }
    });
    req.on("error", reject);
  });
}

const routes = [];
/** `access` is "anyone", "user" or "admin". */
const on = (method, pattern, access, handler, maxBytes = 32 * 1024) =>
  routes.push({ method, access, handler, maxBytes, pattern: new RegExp(`^/api${pattern.replace(/:id/g, "([^/]+)")}$`) });

const found = (value) => {
  if (!value) throw new HttpError(404, "Not found.");
  return value;
};

on("GET", "/products", "anyone", () => listProducts(db, { onlyActive: true }));

on("GET", "/products/:id/reviews", "anyone", ({ user, id }) => productReviews(db, id, user));

on("POST", "/products/:id/reviews", "user", async ({ body, user, id }) => {
  limit(`review ${user.id}`, 20, 60);
  await saveReview(db, id, user, body);
  return { ok: true };
});

on("DELETE", "/reviews/:id", "user", async ({ user, id }) => {
  if (!(await removeReview(db, id, user))) throw new HttpError(404, "Not found.");
  return { ok: true };
});

on("GET", "/auth/me", "anyone", ({ user }) => ({ user: user ? publicUser(user) : null }));

on("POST", "/auth/register", "anyone", async ({ body, req, res }) => {
  limit(`register ${clientIp(req)}`, 30, 60);
  const user = await auth.addUser(body);
  res.setHeader("Set-Cookie", await auth.startSession(user, SECURE));
  return { user: publicUser(user) };
});

on("POST", "/auth/login", "anyone", async ({ body, req, res }) => {
  const phone = phoneOf(body.phone); // so writing a number another way gives no extra guesses
  limit(`login-from ${clientIp(req)}`, 40, 10); // many accounts from one place
  limit(`login ${clientIp(req)} ${phone}`, 8, 10); // many guesses at one account
  const user = await auth.signIn(body.phone, body.password);
  if (!user) throw new HttpError(401, "Wrong phone number or password.");
  res.setHeader("Set-Cookie", await auth.startSession(user, SECURE));
  return { user: publicUser(user) };
});

on("POST", "/auth/logout", "anyone", async ({ req, res }) => {
  res.setHeader("Set-Cookie", await auth.signOut(req, SECURE));
  return { user: null };
});

on("PUT", "/profile", "user", async ({ body, user }) => ({ user: publicUser(await auth.updateProfile(user, body)) }));

on("PUT", "/password", "user", async ({ body, res, user }) => {
  limit(`password ${user.id}`, 5, 10);
  await auth.changePassword(user, body.current, body.password);
  res.setHeader("Set-Cookie", await auth.startSession(user, SECURE));
  return { ok: true };
});

on("DELETE", "/account", "user", async ({ body, req, res, user }) => {
  limit(`delete ${user.id}`, 5, 10);
  await auth.deleteAccount(user, body.password);
  res.setHeader("Set-Cookie", await auth.signOut(req, SECURE));
  return { user: null };
});

on("GET", "/orders", "user", ({ user }) => listOrders(db, user.id));

on("POST", "/orders", "user", async ({ body, user }) => {
  if (user.role === "admin") throw new HttpError(403, "The admin account cannot place orders.");
  limit(`order ${user.id}`, 20, 60);
  const order = await placeOrder(db, user, body);
  orderAlert.send(order); // not awaited: the customer does not wait for Telegram
  return order;
});

on("POST", "/orders/:id/cancel", "user", ({ user, id }) =>
  setStatus(db, id, "cancelled", (order) => {
    if (!order || order.userId !== user.id) throw new HttpError(404, "Not found.");
    if (order.status !== "pending") throw new HttpError(409, "The mill has already taken this order. Call to cancel it.");
  })
);

// `ordered` says how many orders a product is in, which decides whether it can be deleted.
on("GET", "/admin/products", "admin", async () => {
  const counts = await orderCounts(db);
  return (await listProducts(db)).map((product) => ({ ...product, ordered: counts.get(product.id) ?? 0 }));
});

// A product may arrive with a new photo inside it, so it can be much bigger.
const WITH_PHOTO = 1536 * 1024;

/** The product is checked before its photo is saved, so a refused one leaves nothing behind. */
async function readProduct(body, id) {
  const photo = body.photo ? cleanPhoto(body.photo) : null;
  const categories = (await listCategories(db)).map((c) => c.id);
  return { product: cleanProduct(photo ? { ...body, image: "" } : body, categories, id), photo };
}
const savedOf = (id) => db.get("SELECT image, info FROM products WHERE id = ?", [id]);

on("POST", "/admin/products", "admin", async ({ body }) => {
  const { product, photo } = await readProduct(body);
  if (photo) product.image = await savePhoto(db, photo);
  await insertProduct(db, product);
  return product;
}, WITH_PHOTO);

on("PUT", "/admin/products/:id", "admin", async ({ body, id }) => {
  const { product, photo } = await readProduct(body, id);
  const before = found(await savedOf(id));
  // An older app or page does not know about these panels; saving from it must not wipe them.
  if (body.info === undefined && before.info) product.info = JSON.parse(before.info);
  if (photo) product.image = await savePhoto(db, photo);
  await updateProduct(db, product);
  if (before.image !== product.image) await dropPhoto(db, before.image);
  return product;
}, WITH_PHOTO);

on("DELETE", "/admin/products/:id", "admin", async ({ id }) => {
  const before = found(await savedOf(id));
  // In one turn with ordering, so an order cannot arrive between the check and the delete.
  await db.tx(async (tx) => {
    const n = (await orderCounts(tx)).get(id);
    if (n) throw new HttpError(409, `It is in ${n} order${n === 1 ? "" : "s"}, so it cannot be deleted. Hide it instead.`);
    await tx.run("DELETE FROM products WHERE id = ?", [id]);
  });
  await db.run("DELETE FROM reviews WHERE product_id = ?", [id]);
  await dropPhoto(db, before.image);
  return { ok: true };
});

on("GET", "/categories", "anyone", () => listCategories(db));

on("POST", "/admin/categories", "admin", async ({ body }) => {
  const all = await listCategories(db);
  if (all.length >= MAX_CATEGORIES) throw new InvalidInput(`The shop can have ${MAX_CATEGORIES} categories at most.`);
  const names = cleanCategory(body, all);
  const category = { id: categoryId(names.name, all.map((c) => c.id)), ...names };
  await db.run("INSERT INTO categories (id, name, name_hi) VALUES (?, ?, ?)", [category.id, category.name, category.name_hi]);
  return category;
});

on("PUT", "/admin/categories/:id", "admin", async ({ body, id }) => {
  const all = await listCategories(db);
  found(all.find((c) => c.id === id));
  const names = cleanCategory(body, all.filter((c) => c.id !== id));
  await db.run("UPDATE categories SET name = ?, name_hi = ? WHERE id = ?", [names.name, names.name_hi, id]);
  return { id, ...names };
});

// Only an empty one goes, so no product is left without a category.
on("DELETE", "/admin/categories/:id", "admin", async ({ id }) => {
  const all = await listCategories(db);
  found(all.find((c) => c.id === id));
  const { n } = await db.get("SELECT COUNT(*) AS n FROM products WHERE category = ?", [id]);
  if (Number(n)) throw new HttpError(409, `Move its ${n} product${Number(n) === 1 ? "" : "s"} to another category first.`);
  if (all.length === 1) throw new HttpError(409, "The shop needs at least one category.");
  await db.run("DELETE FROM categories WHERE id = ?", [id]);
  return { ok: true };
});

// Never the password, not even its hash.
on("GET", "/admin/customers", "admin", () =>
  db.query("SELECT id, name, phone FROM users WHERE role = 'customer' ORDER BY name COLLATE NOCASE"));

on("PUT", "/admin/customers/:id/password", "admin", async ({ body, id }) => {
  const phone = found(await auth.resetPassword(id, body.password));
  // Wrong guesses made before calling the mill must not keep them waiting.
  for (const key of attempts.keys()) if (key.startsWith("login ") && key.endsWith(` ${phone}`)) attempts.delete(key);
  return { ok: true };
});

on("GET", "/admin/orders", "admin", () => listOrders(db));

on("PUT", "/admin/orders/:id", "admin", ({ body, id }) =>
  setStatus(db, id, typeof body.status === "string" ? body.status : "", (order) => {
    if (!order) throw new HttpError(404, "Not found.");
  })
);

function sendJson(res, status, value) {
  res.writeHead(status, { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store" });
  res.end(JSON.stringify(value));
}

async function api(req, res, pathname) {
  try {
    for (const route of routes) {
      const match = route.method === req.method && route.pattern.exec(pathname);
      if (!match) continue;
      const user = await auth.userFor(req);
      if (route.access !== "anyone" && !user) throw new HttpError(401, "Sign in first.");
      if (route.access === "admin" && user.role !== "admin") throw new HttpError(403, "Only the mill admin can do that.");
      // Every change needs a JSON body, even an empty one.
      const body = req.method === "GET" ? {} : await readJson(req, route.maxBytes);
      return sendJson(res, 200, await route.handler({ req, res, user, body, id: match[1] }));
    }
    throw new HttpError(404, "Not found.");
  } catch (error) {
    const status = error instanceof InvalidInput ? 400 : error.status || 500;
    if (status === 500) console.error(error);
    sendJson(res, status, { error: status === 500 ? "Something went wrong. Please try again." : error.message });
  }
}

/* ── Pages and files ──────────────────────────────────────────────── */

const TYPES = {
  ".html": "text/html; charset=utf-8",
  ".js": "text/javascript; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".svg": "image/svg+xml",
  ".png": "image/png",
  ".jpg": "image/jpeg",
  ".webmanifest": "application/manifest+json",
};

function send(req, res, status, type, body, cache = "no-cache") {
  const headers = {
    "Content-Type": type,
    "Cache-Control": cache,
    "X-Content-Type-Options": "nosniff",
    "X-Frame-Options": "DENY",
    "Referrer-Policy": "strict-origin-when-cross-origin",
  };
  if (body.length > 1400 && /\bgzip\b/.test(req.headers["accept-encoding"] || "") && !/^image\/(png|jpeg)/.test(type)) {
    body = zlib.gzipSync(body);
    headers["Content-Encoding"] = "gzip";
    headers.Vary = "Accept-Encoding";
  }
  res.writeHead(status, headers);
  res.end(req.method === "HEAD" ? undefined : body);
}

// Pages still open when the database cannot be reached; the shop inside them says so.
const activeProducts = () => listProducts(db, { onlyActive: true }).catch(() => []);

const APP_PATHS = /^\/(|shop|cart|contact|privacy|login|register|checkout|orders|profile|admin|admin\/orders|admin\/products|admin\/customers|products\/[^/]+)$/;

/**
 * Where the alert's "Open in app" button lands if the phone has not already opened the app:
 * a link that asks for the app by name, and goes to the website when it is not there.
 */
function openPage(number) {
  const website = `${SITE_URL}/admin/orders?order=${number}`;
  const app = `intent://${new URL(SITE_URL).host}/open?order=${number}#Intent;scheme=https;package=in.vijaylaxmi.shop;S.browser_fallback_url=${encodeURIComponent(website)};end`;
  return `<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><meta name="robots" content="noindex"><title>Order #${number}</title>
<style>body{font:18px system-ui,sans-serif;max-width:22rem;margin:3rem auto;padding:0 1rem;text-align:center}a{display:block;margin:1rem 0;padding:.9rem;border-radius:10px;border:2px solid #221b16;color:#221b16;text-decoration:none;font-weight:600}a.app{background:#f2b705;border-color:#f2b705}</style>
<h1>Order #${number}</h1><a class="app" href="${app}">Open in app</a><a href="${website}">Open website</a></html>`;
}

async function pages(req, res, pathname) {
  if (req.method !== "GET" && req.method !== "HEAD") return send(req, res, 405, "text/plain", Buffer.from("Method not allowed"));
  if (pathname === "/.well-known/assetlinks.json" && ANDROID_APP.length) {
    return send(req, res, 200, "application/json", Buffer.from(JSON.stringify(ANDROID_APP)));
  }
  if (pathname === "/open") {
    // Digits only: the number is written into the page.
    const number = /[?&]order=(\d{1,9})(?:&|$)/.exec(req.url)?.[1];
    if (number) return send(req, res, 200, TYPES[".html"], Buffer.from(openPage(number)));
  }
  if (pathname.startsWith("/photos/")) {
    const photo = await readPhoto(db, pathname);
    // A changed photo gets a new name, so each can be kept for good.
    return photo
      ? send(req, res, 200, "image/jpeg", photo, "public, max-age=31536000, immutable")
      : send(req, res, 404, "text/plain", Buffer.from("Not found"));
  }
  if (pathname === "/robots.txt") return send(req, res, 200, "text/plain", Buffer.from(robots(SITE_URL)));
  if (pathname === "/sitemap.xml") {
    return send(req, res, 200, "application/xml", Buffer.from(sitemap(SITE_URL, await activeProducts())));
  }

  const file = path.join(DIST_DIR, path.normalize(pathname));
  if (file.startsWith(DIST_DIR + path.sep) && pathname !== "/index.html" && fs.existsSync(file) && fs.statSync(file).isFile()) {
    // Built assets have a hash in their names, so they never change.
    const cache = pathname.startsWith("/assets/") ? "public, max-age=31536000, immutable" : "no-cache";
    return send(req, res, 200, TYPES[path.extname(file)] || "application/octet-stream", fs.readFileSync(file), cache);
  }

  const index = path.join(DIST_DIR, "index.html");
  if (!fs.existsSync(index)) return send(req, res, 500, "text/plain", Buffer.from("Run npm run build first."));
  const products = pathname.startsWith("/products/") ? await activeProducts() : [];
  const info = pageInfo(pathname, products);
  const html = withPageInfo(fs.readFileSync(index, "utf8"), info, SITE_URL, pathname);
  send(req, res, APP_PATHS.test(pathname) ? 200 : 404, TYPES[".html"], Buffer.from(html));
}

const server = http.createServer((req, res) => {
  let pathname;
  try {
    pathname = new URL(req.url, "http://localhost").pathname;
    if (!pathname.startsWith("/api/")) pathname = decodeURIComponent(pathname);
    if (pathname.includes("\0")) throw new Error();
  } catch {
    res.writeHead(400);
    return res.end("Bad request");
  }
  if (pathname.startsWith("/api/")) return api(req, res, pathname);
  pages(req, res, pathname).catch((error) => {
    console.error(error);
    if (!res.headersSent) res.writeHead(500);
    res.end();
  });
});

// A request that never finishes is dropped.
server.requestTimeout = 60000;

async function start() {
  db = await openDb({ url: TURSO_URL, token: process.env.TURSO_AUTH_TOKEN, file: path.join(SAVED_DIR, "shop.db") });
  auth = createAuth(db);
  const { ADMIN_PHONE, ADMIN_PASSWORD, ADMIN_EMAIL } = process.env;
  if (ADMIN_PHONE && ADMIN_PASSWORD) {
    await auth.ensureAdmin(ADMIN_PHONE, ADMIN_PASSWORD);
  } else if (!(await db.get("SELECT id FROM users WHERE role = 'admin'"))) {
    console.log("No admin yet: set ADMIN_PHONE and ADMIN_PASSWORD to use the dashboard.");
  }
  if (ADMIN_EMAIL && !ADMIN_PHONE) console.log("ADMIN_EMAIL is no longer used: put ADMIN_PHONE in its place.");
  if (orderAlert.on) console.log("New orders are sent to the mill on Telegram.");
  server.listen(PORT, HOST, () =>
    console.log(`Vijay Laxmi shop on http://${HOST}:${PORT}, ${TURSO_URL ? "Turso database" : "local database file"}`)
  );
}

start().catch((error) => {
  console.error(error.message);
  process.exit(1);
});
