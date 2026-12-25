"use strict";

/**
 * Orders, accounts and the admin, end to end against a running server: once on a
 * database file and once through the Turso client, against a stand-in that
 * speaks the same HTTP protocol.  Needs no network.
 */

const assert = require("assert/strict");
const crypto = require("crypto");
const fs = require("fs");
const http = require("http");
const os = require("os");
const path = require("path");
const { spawn } = require("child_process");
const { DatabaseSync } = require("node:sqlite");
const { deliveryDate } = require("../lib/orders");

/** Just enough of Turso's /v2/pipeline: one connection, batons, execute and close. */
function fakeTurso(token) {
  const sqlite = new DatabaseSync(":memory:");
  let holder = null; // The baton of the open transaction.
  const cell = (v) => (v === null ? { type: "null" } : typeof v === "number" ? { type: "integer", value: String(v) } : { type: "text", value: v });
  return http.createServer((req, res) => {
    let raw = "";
    req.on("data", (c) => (raw += c));
    req.on("end", () => {
      if (req.headers.authorization !== `Bearer ${token}`) return res.writeHead(401).end();
      const { baton, requests } = JSON.parse(raw);
      const stream = baton || crypto.randomUUID();
      let open = true;
      const results = requests.map(({ type, stmt }) => {
        if (type === "close") {
          open = false;
          return { type: "ok", response: { type: "close" } };
        }
        try {
          if (holder && holder !== stream && !/^\s*select/i.test(stmt.sql)) throw new Error("database is locked");
          const args = stmt.args.map((a) => (a.type === "null" ? null : a.type === "text" ? a.value : Number(a.value)));
          const statement = sqlite.prepare(stmt.sql);
          let rows = [];
          let cols = [];
          let changes = 0;
          if (/^\s*select/i.test(stmt.sql)) {
            const found = statement.all(...args);
            cols = Object.keys(found[0] || {}).map((name) => ({ name }));
            rows = found.map((row) => Object.values(row).map(cell));
          } else changes = Number(statement.run(...args).changes);
          if (/^BEGIN/i.test(stmt.sql)) holder = stream;
          if (/^(COMMIT|ROLLBACK)/i.test(stmt.sql)) holder = null;
          return { type: "ok", response: { type: "execute", result: { cols, rows, affected_row_count: changes } } };
        } catch (error) {
          return { type: "error", error: { message: error.message } };
        }
      });
      res.writeHead(200, { "Content-Type": "application/json" });
      res.end(JSON.stringify({ baton: open ? stream : null, base_url: null, results }));
    });
  });
}

const listen = (server) => new Promise((done) => server.listen(0, "127.0.0.1", () => done(server.address().port)));

async function freePort() {
  const server = http.createServer();
  const port = await listen(server);
  server.close();
  return port;
}

async function startShop(env) {
  const port = await freePort();
  const child = spawn(process.execPath, [path.join(__dirname, "..", "server.js")], {
    env: { PATH: process.env.PATH, PORT: String(port), ...env },
    stdio: ["ignore", "pipe", "inherit"],
  });
  await new Promise((done, fail) => {
    child.stdout.on("data", (d) => String(d).includes("shop on") && done());
    child.on("exit", (code) => fail(new Error(`server stopped with ${code}`)));
  });
  return { child, base: `http://127.0.0.1:${port}` };
}

function visitor(base) {
  let cookie = "";
  return async (method, url, body, expected = 200, type = "application/json") => {
    const response = await fetch(base + url, {
      method,
      headers: { cookie, ...(method === "GET" ? {} : { "Content-Type": type }) },
      body: method === "GET" ? undefined : JSON.stringify(body || {}),
    });
    const set = response.headers.get("set-cookie");
    if (set) cookie = set.split(";")[0];
    const text = await response.text();
    assert.equal(response.status, expected, `${method} ${url}: ${text}`);
    return url.startsWith("/api/") ? JSON.parse(text) : text;
  };
}

async function run(name, env) {
  const adminPassword = crypto.randomBytes(12).toString("hex");
  const settings = { ADMIN_PHONE: "9999900000", ADMIN_PASSWORD: adminPassword, ANDROID_PACKAGE: "com.example.shop", ANDROID_CERT_SHA256: "AA:BB", ...env };
  const { child, base } = await startShop(settings);
  try {
    const guest = visitor(base);
    const customer = visitor(base);
    const other = visitor(base);
    const admin = visitor(base);

    const products = await guest("GET", "/api/products");
    assert.equal(products.length, 12, "hidden products are not sold");
    const oil = products.find((p) => p.id === "mustard-oil-1l");
    assert.equal(oil.price, 220);

    await guest("GET", "/api/orders", null, 401);
    await guest("GET", "/api/admin/orders", null, 401);
    await guest("POST", "/api/auth/register", { phone: "9876543210" }, 415, "text/plain");

    const password = crypto.randomBytes(9).toString("hex");
    const account = { name: "Test Buyer", phone: "98765 43210", password, role: "admin" };
    const { user } = await customer("POST", "/api/auth/register", account);
    assert.equal(user.role, "customer", "signing up never makes an admin");
    assert.ok(!("password" in user));
    await customer("POST", "/api/auth/register", account, 400);
    await customer("GET", "/api/admin/orders", null, 403);
    await guest("POST", "/api/auth/login", { phone: account.phone, password: "wrong-password" }, 401);

    const order = {
      method: "delivery", name: "Test Buyer", phone: "9876543210", address: "New Market, Patratu",
      location: { lat: 23.6358, lng: 85.2785, accuracy: 30 }, items: [{ id: oil.id, qty: 2, price: 1 }],
    };
    await customer("POST", "/api/orders", { ...order, location: undefined }, 400);
    await customer("POST", "/api/orders", { ...order, location: { lat: 23.6648, lng: 85.2778, accuracy: 30 } }, 400); // 3.3 km north
    await customer("POST", "/api/orders", { ...order, location: { ...order.location, accuracy: 5000 } }, 400);
    await customer("POST", "/api/orders", { ...order, items: [{ id: oil.id, qty: -1 }] }, 400);
    await customer("POST", "/api/orders", { ...order, items: [] }, 400);
    // One item too many: nothing at all is taken from stock.
    await customer("POST", "/api/orders", { ...order, items: [{ id: oil.id, qty: 1 }, { id: "sesame-oil-1l", qty: 99 }] }, 400);
    const stock = async () => (await guest("GET", "/api/products")).find((p) => p.id === oil.id).stock;
    assert.equal(await stock(), 50);

    const placed = await customer("POST", "/api/orders", order);
    assert.equal(placed.number, 1001);
    assert.equal(placed.total, 440, "the shop's price counts, not the browser's");
    assert.equal(await stock(), 48);

    await other("POST", "/api/auth/register", { ...account, phone: "9876500001" });
    assert.deepEqual(await other("GET", "/api/orders"), []);
    await other("POST", `/api/orders/${placed.id}/cancel`, null, 404);

    await admin("POST", "/api/auth/login", { phone: "9999900000", password: adminPassword });
    await admin("POST", "/api/orders", { ...order, method: "pickup" }, 403); // the admin does not order
    assert.equal((await admin("GET", "/api/admin/orders")).length, 1);
    await admin("PUT", `/api/admin/orders/${placed.id}`, { status: "delivered" }, 400);
    await admin("PUT", `/api/admin/orders/${placed.id}`, { status: "confirmed" });
    await customer("POST", `/api/orders/${placed.id}/cancel`, null, 409);
    await admin("PUT", `/api/admin/orders/${placed.id}`, { status: "cancelled" });
    assert.equal(await stock(), 50, "cancelling puts the stock back");

    const second = await customer("POST", "/api/orders", { ...order, method: "pickup" });
    assert.equal(second.number, 1002);
    await customer("POST", `/api/orders/${second.id}/cancel`);
    assert.equal(await stock(), 50);

    // A product in an order stays, even once the order is cancelled; it can only be hidden.
    const ordered = order.items[0].id;
    const counted = (await admin("GET", "/api/admin/products")).find((p) => p.id === ordered).ordered;
    assert.equal(counted, 2);
    await admin("DELETE", `/api/admin/products/${ordered}`, null, 409);
    assert.ok((await guest("GET", "/api/products")).some((p) => p.id === ordered));

    const added = await admin("POST", "/api/admin/products", {
      category: "spice", name: "Haldi <b>", price: "60", weight: "100 g", stock: "5", active: true,
    });
    await admin("POST", "/api/admin/products", { ...added, image: "javascript:alert(1)" }, 400);
    const sesame = products.find((p) => p.id === "sesame-oil-1l");
    await admin("PUT", `/api/admin/products/${sesame.id}`, sesame); // a local photo is accepted
    // Optional nutrition and "good to know": saved, kept by a save that leaves them out, and cleared by an empty one.
    const facts = { rows: "Energy: 884 kcal\nTotal fat: 100 g", uses: "Frying", note_hi: "ठंडी जगह रखें।" };
    const stored = async () => (await admin("GET", "/api/admin/products")).find((p) => p.id === added.id).info;
    await admin("PUT", `/api/admin/products/${added.id}`, { ...added, info: { ...facts, basis: "", extra: "dropped" } });
    assert.deepEqual(await stored(), facts);
    await admin("PUT", `/api/admin/products/${added.id}`, { ...added, info: undefined });
    assert.deepEqual(await stored(), facts);
    await admin("PUT", `/api/admin/products/${added.id}`, { ...added, info: {} });
    assert.deepEqual(await stored(), {});
    await admin("PUT", `/api/admin/products/${added.id}`, { ...added, active: false });
    assert.ok(!(await guest("GET", "/api/products")).some((p) => p.id === added.id));
    // Categories: a new shop has three; the admin adds, renames, and deletes the empty ones.
    const ids = async () => (await guest("GET", "/api/categories")).map((c) => c.id);
    assert.deepEqual(await ids(), ["oil", "flour", "spice"]);
    await customer("POST", "/api/admin/categories", { name: "Mine" }, 403);
    const dry = await admin("POST", "/api/admin/categories", { name: "Dry Fruits", name_hi: "मेवे" });
    assert.deepEqual(dry, { id: "dry-fruits", name: "Dry Fruits", name_hi: "मेवे" });
    await admin("POST", "/api/admin/categories", { name: "dry fruits" }, 400);
    assert.equal((await admin("POST", "/api/admin/categories", { name: "All" })).id, "all-2", "\"all\" means every product");
    assert.equal((await admin("POST", "/api/admin/categories", { name: "शहद" })).id, "category");
    await admin("PUT", `/api/admin/products/${added.id}`, { ...added, category: dry.id });
    await admin("DELETE", `/api/admin/categories/${dry.id}`, null, 409);
    await admin("PUT", `/api/admin/categories/${dry.id}`, { name: "Nuts", name_hi: "" });
    assert.equal((await guest("GET", "/api/categories")).find((c) => c.id === dry.id).name, "Nuts");
    await admin("PUT", `/api/admin/products/${added.id}`, added);
    for (const id of [dry.id, "all-2", "category"]) await admin("DELETE", `/api/admin/categories/${id}`);
    await admin("DELETE", `/api/admin/categories/${dry.id}`, null, 404);
    await admin("DELETE", "/api/admin/categories/flour", null, 409); // the sample flours are in it
    assert.deepEqual(await ids(), ["oil", "flour", "spice"]);
    // Photos from the admin's phone: JPEG only, and gone once nothing shows them.
    const jpeg = (size) => `data:image/jpeg;base64,${Buffer.concat([Buffer.from([0xff, 0xd8, 0xff]), Buffer.alloc(size), Buffer.from([0xff, 0xd9])]).toString("base64")}`;
    const product = `/api/admin/products/${added.id}`;
    await customer("PUT", product, { ...added, photo: jpeg(10) }, 403);
    await admin("PUT", product, { ...added, photo: "data:image/svg+xml;base64,PHN2Zz4=" }, 400);
    const pictured = await admin("PUT", product, { ...added, photo: jpeg(10) });
    assert.match(pictured.image, /^\/photos\/[\w-]+\.jpg$/);
    await admin("PUT", product, pictured); // saving again keeps it
    await guest("GET", pictured.image);
    const replaced = await admin("PUT", product, { ...pictured, photo: jpeg(100 * 1024) }); // past the usual limit
    await guest("GET", pictured.image, null, 404);
    await admin("DELETE", product);
    await guest("GET", replaced.image, null, 404);
    await admin("DELETE", `/api/admin/products/${added.id}`, null, 404);

    // A forgotten password: the mill sets a new one, which signs the customer out.
    await customer("GET", "/api/admin/customers", null, 403);
    const customers = await admin("GET", "/api/admin/customers");
    assert.ok(customers.some((c) => c.id === user.id));
    assert.ok(customers.every((c) => Object.keys(c).join() === "id,name,phone"), "no password, hashed or not");
    const reset = `/api/admin/customers/${user.id}/password`;
    const fresh = crypto.randomBytes(9).toString("hex");
    await customer("PUT", reset, { password: fresh }, 403);
    await admin("PUT", reset, { password: "short" }, 400);
    const mill = (await admin("GET", "/api/auth/me")).user;
    await admin("PUT", `/api/admin/customers/${mill.id}/password`, { password: fresh }, 404);
    await admin("PUT", reset, { password: fresh });
    await customer("GET", "/api/orders", null, 401);
    await customer("POST", "/api/auth/login", { phone: account.phone, password }, 401);
    await customer("POST", "/api/auth/login", { phone: account.phone, password: fresh });
    await admin("PUT", reset, { password });
    await customer("POST", "/api/auth/login", { phone: account.phone, password });

    // Changing your own password: the current one is needed, and other devices are signed out.
    const device = visitor(base);
    await device("POST", "/api/auth/login", { phone: account.phone, password });
    await guest("PUT", "/api/password", { current: password, password: fresh }, 401);
    await customer("PUT", "/api/password", { current: "wrong-password", password: fresh }, 400);
    await customer("PUT", "/api/password", { current: password, password: "short" }, 400);
    await admin("PUT", "/api/password", { current: adminPassword, password: fresh }, 400);
    await customer("PUT", "/api/password", { current: password, password: fresh });
    await customer("GET", "/api/orders"); // still signed in here
    await device("GET", "/api/orders", null, 401);
    await device("POST", "/api/auth/login", { phone: account.phone, password }, 401);
    await device("POST", "/api/auth/login", { phone: account.phone, password: fresh });
    await customer("PUT", "/api/password", { current: fresh, password });

    await customer("PUT", "/api/profile", { name: "New Name", phone: "9876543210", address: "Patratu" });
    assert.equal((await customer("GET", "/api/auth/me")).user.name, "New Name");
    await customer("POST", "/api/auth/logout");
    await customer("GET", "/api/orders", null, 401);

    // Deleting an account: not with an order open, and the order book keeps no personal details.
    await customer("POST", "/api/auth/login", { phone: account.phone, password });
    const open = await customer("POST", "/api/orders", order);
    await customer("DELETE", "/api/account", { password }, 400);
    await customer("POST", `/api/orders/${open.id}/cancel`);
    await customer("DELETE", "/api/account", { password: "wrong-password" }, 400);
    await admin("DELETE", "/api/account", { password: adminPassword }, 400);
    await customer("DELETE", "/api/account", { password });
    await customer("GET", "/api/orders", null, 401);
    await guest("POST", "/api/auth/login", { phone: account.phone, password }, 401);
    for (const o of await admin("GET", "/api/admin/orders")) {
      assert.deepEqual([o.name, o.phone, o.address, o.userId], ["Deleted account", "", "", ""]);
    }

    // Reviews: only after delivery, one per person, and they leave with the account.
    const buyer = visitor(base);
    await buyer("POST", "/api/auth/register", { ...account, name: "Asha Devi", phone: "9876500002" });
    const reviews = `/api/products/${oil.id}/reviews`;
    await guest("POST", reviews, { rating: 5 }, 401);
    await buyer("POST", reviews, { rating: 5 }, 400);
    const bought = await buyer("POST", "/api/orders", { ...order, method: "pickup" });
    for (const status of ["confirmed", "ready", "delivered"]) await admin("PUT", `/api/admin/orders/${bought.id}`, { status });
    await buyer("POST", reviews, { rating: 6 }, 400);
    await buyer("POST", reviews, { rating: 4, text: "Good" });
    await buyer("POST", reviews, { rating: 5, text: "Very good" });
    const seen = (await guest("GET", reviews)).reviews;
    assert.deepEqual(seen.map((r) => [r.name, r.rating, r.text, r.mine]), [["Asha", 5, "Very good", false]]);
    await other("DELETE", `/api/reviews/${seen[0].id}`, null, 404);
    await buyer("DELETE", "/api/account", { password });
    assert.deepEqual((await guest("GET", reviews)).reviews, []);

    assert.match(await guest("GET", "/.well-known/assetlinks.json"), /com\.example\.shop/);

    assert.match(await guest("GET", "/sitemap.xml"), /products\/mustard-oil-1l/);
    console.log(`ok  ${name}`);
  } finally {
    child.kill();
  }
}

/** A database from when sign-in was by email: its accounts carry on, by phone number. */
async function oldAccounts(folder) {
  const password = crypto.randomBytes(9).toString("hex");
  const salt = crypto.randomBytes(16).toString("hex");
  const hash = `${salt}:${crypto.scryptSync(password, salt, 64).toString("hex")}`;
  const file = new DatabaseSync(path.join(folder, "shop.db"));
  file.exec(`CREATE TABLE users (id TEXT PRIMARY KEY, email TEXT NOT NULL UNIQUE, password TEXT NOT NULL,
    role TEXT NOT NULL, name TEXT NOT NULL, phone TEXT NOT NULL, address TEXT NOT NULL)`);
  file.prepare("INSERT INTO users VALUES (?, ?, ?, ?, ?, ?, ?)").run("old-1", "old@shop.test", hash, "customer", "Old Friend", "+919876511111", "Patratu");
  file.close();
  for (const start of ["first start", "second start"]) {
    const { child, base } = await startShop({ SAVED_DIR: folder });
    try {
      const { user } = await visitor(base)("POST", "/api/auth/login", { phone: "98765 11111", password });
      assert.deepEqual(user, { id: "old-1", name: "Old Friend", phone: "9876511111", address: "Patratu", role: "customer" }, start);
    } finally {
      child.kill();
    }
  }
  console.log("ok  accounts made with email");
}

/** On Render the end of X-Forwarded-For changes from one request to the next; the visitor's address does not. */
async function visitorsOnRender(env) {
  const { child, base } = await startShop({ ...env, RENDER: "true", SITE_URL: "https://shop.test" });
  try {
    const statuses = [];
    for (let i = 0; i < 9; i++) {
      const response = await fetch(`${base}/api/auth/login`, {
        method: "POST",
        headers: { "Content-Type": "application/json", "cf-connecting-ip": "198.51.100.7", "x-forwarded-for": `10.0.0.${i}` },
        body: JSON.stringify({ phone: "9000000000", password: "not-a-real-one" }),
      });
      statuses.push(response.status);
    }
    assert.deepEqual(statuses, [401, 401, 401, 401, 401, 401, 401, 401, 429]);
  } finally {
    child.kill();
  }
  console.log("ok  sign-in limit on Render");
}

(async () => {
  // Monday 4 PM, Monday 6 PM and Saturday 6 PM in India.
  assert.equal(deliveryDate(new Date("2026-12-21T10:30:00Z")), "2026-12-21");
  assert.equal(deliveryDate(new Date("2026-12-21T12:30:00Z")), "2026-12-22");
  assert.equal(deliveryDate(new Date("2026-12-26T12:30:00Z")), "2026-12-28");
  console.log("ok  delivery dates");

  const temp = fs.mkdtempSync(path.join(os.tmpdir(), "shop-test-"));
  const token = crypto.randomBytes(12).toString("hex");
  const turso = fakeTurso(token);
  try {
    await run("database file", { SAVED_DIR: temp });
    await oldAccounts(fs.mkdtempSync(path.join(temp, "old-")));
    const port = await listen(turso);
    const online = { SAVED_DIR: temp, TURSO_DATABASE_URL: `http://127.0.0.1:${port}`, TURSO_AUTH_TOKEN: token };
    await run("Turso client", online);
    await visitorsOnRender(online);
  } finally {
    turso.close();
    fs.rmSync(temp, { recursive: true, force: true });
  }
})().catch((error) => {
  console.error(error);
  process.exit(1);
});
