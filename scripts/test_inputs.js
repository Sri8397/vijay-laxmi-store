"use strict";

/**
 * Throws bad, huge and hostile values at every input the server takes.  A bad
 * value must be refused with a message, never accepted and never crash.  Good
 * values that look unusual must still get through.
 */

const crypto = require("crypto");
const fs = require("fs");
const http = require("http");
const os = require("os");
const path = require("path");
const { spawn } = require("child_process");

const failures = [];
let checks = 0;
let address = 0; // each request can come from its own address, so limits stay out of the way

async function freePort() {
  const server = http.createServer();
  await new Promise((done) => server.listen(0, "127.0.0.1", done));
  const { port } = server.address();
  server.close();
  return port;
}

async function startShop(env) {
  const port = await freePort();
  const child = spawn(process.execPath, [path.join(__dirname, "..", "server.js")], {
    // An https address makes the server believe the proxy's X-Forwarded-For.
    env: { PATH: process.env.PATH, PORT: String(port), SITE_URL: "https://shop.test", ...env },
    stdio: ["ignore", "pipe", "pipe"],
  });
  let log = "";
  child.stderr.on("data", (d) => (log += d));
  await new Promise((done, fail) => {
    child.stdout.on("data", (d) => String(d).includes("shop on") && done());
    child.on("exit", (code) => fail(new Error(`server stopped with ${code}: ${log}`)));
  });
  return { child, port, base: `http://127.0.0.1:${port}`, log: () => log };
}

function visitor(base) {
  let cookie = "";
  return async (method, url, body, { raw, type = "application/json", ip } = {}) => {
    address += 1;
    const from = ip || `10.${(address >> 16) & 255}.${(address >> 8) & 255}.${address & 255}`;
    const response = await fetch(base + url, {
      method,
      headers: { cookie, "x-forwarded-for": from, ...(method === "GET" ? {} : { "Content-Type": type }) },
      body: method === "GET" ? undefined : raw ?? JSON.stringify(body ?? {}),
    });
    const set = response.headers.get("set-cookie");
    if (set) cookie = set.split(";")[0];
    const text = await response.text();
    let json = null;
    try {
      json = JSON.parse(text);
    } catch {}
    return { status: response.status, json, text };
  };
}

function check(ok, label) {
  checks += 1;
  if (!ok) failures.push(label);
}

const show = (value) => {
  const out = JSON.stringify(value) ?? "undefined";
  return out.length > 60 ? `${out.slice(0, 40)}… (${out.length} chars)` : out;
};

/** `want` is a status, or a list of statuses. */
function expect(response, want, label) {
  checks += 1;
  if (![].concat(want).includes(response.status)) {
    failures.push(`${label}: got ${response.status} ${response.json?.error ?? ""} (wanted ${want})`);
  }
  return response;
}

// Values of the wrong kind.  None of them is text.
const WRONG_KINDS = [12345678901, true, ["a"], {}, { toString: 1 }, [[[[["x"]]]]]];
const long = (n, letter = "a") => letter.repeat(n);
const HIDDEN = ["a\u0000b", "a\u0007b", "ab\u202Ecd"]; // nul, bell, right-to-left override

async function main() {
  const folder = fs.mkdtempSync(path.join(os.tmpdir(), "shop-inputs-"));
  const adminPassword = crypto.randomBytes(9).toString("hex");
  const shop = await startShop({ SAVED_DIR: folder, ADMIN_PHONE: "9999900000", ADMIN_PASSWORD: adminPassword });
  try {
    const { base } = shop;
    const guest = visitor(base);
    const customer = visitor(base);
    const admin = visitor(base);
    expect(await admin("POST", "/api/auth/login", { phone: "9999900000", password: adminPassword }), 200, "admin sign in");

    const password = "Good-pass-" + crypto.randomBytes(6).toString("hex");
    const good = { name: "Asha Devi", phone: "9876543210", password };

    /* ── Sign up ─────────────────────────────────────────────── */
    const bad = {
      name: [undefined, null, "", "   ", "A", "12345", "!!!!", "<script>", "Asha\nDevi", long(81), ...HIDDEN, ...WRONG_KINDS],
      phone: [undefined, null, "", "12345", "1234567890", "98765432101", "98765abc10", "+1 9876543210", "９８７６５４３２１０",
        "+919876543210x", "5876543210", long(5000, "9"), ...WRONG_KINDS],
      password: [undefined, null, "", "short1", "        ", "aaaaaaaa", "12345678", "password", "Password123",
        "9876543210", "+91 98765-43210", long(201), ...WRONG_KINDS],
    };
    for (const [field, values] of Object.entries(bad)) {
      for (const value of values) {
        const body = { ...good, phone: "9000000009", [field]: value };
        expect(await guest("POST", "/api/auth/register", body), 400, `sign up, ${field} = ${show(value)}`);
      }
    }
    for (const address of [long(301), "a\u0000b", "a\nb\nc\nd\ne", "!!!\n@@@\n\n829119", "12\nMain Road\n\n000000",
      "12\nMain Road\n\n012345", "12\nMain Road\n\n82911", "12\nMain Road\n\nabcdef", ...WRONG_KINDS]) {
      expect(await guest("POST", "/api/auth/register", { ...good, phone: "9000000009", address }), 400, `sign up, address = ${show(address)}`);
    }
    // Unusual but real.
    const fine = [
      { name: "आशा देवी", phone: "+91 91234-56780" },
      { name: "D'Souza Jr. (Ravi)", phone: "09123456781" },
    ];
    for (const extra of fine) {
      expect(await visitor(base)("POST", "/api/auth/register", { ...good, ...extra }), 200, `sign up, real ${extra.name}`);
    }
    expect(await customer("POST", "/api/auth/register", { ...good, role: "admin" }), 200, "sign up");
    for (const phone of ["9876543210", "+91 98765 43210", "09876543210", "98765-43210"]) {
      expect(await guest("POST", "/api/auth/register", { ...good, phone }), 400, `same number again, written ${phone}`);
    }
    expect(await customer("GET", "/api/admin/customers"), 403, "sign up cannot make an admin");

    /* ── Sign in ─────────────────────────────────────────────── */
    for (const value of [undefined, null, "", long(10000), "' OR '1'='1", ...WRONG_KINDS]) {
      expect(await guest("POST", "/api/auth/login", { phone: value, password }), [400, 401], `sign in, phone = ${show(value)}`);
      expect(await guest("POST", "/api/auth/login", { phone: good.phone, password: value }), [400, 401], `sign in, password = ${show(value)}`);
    }
    expect(await visitor(base)("POST", "/api/auth/login", { phone: "+91 98765-43210", password }), 200, "sign in, number written another way");
    // Guessing one account, however the number is written, and trying many from one place, both get stopped.
    const written = ["9111111111", "+91 9111111111", "09111111111", "91111-11111"];
    const statuses = [];
    for (let i = 0; i < 12; i++) statuses.push((await guest("POST", "/api/auth/login", { phone: written[i % 4], password: "nope-nope" }, { ip: "203.0.113.5" })).status);
    check(statuses.indexOf(429) === 8, `guessing one account is stopped after 8 tries, got ${statuses.join()}`);
    const spray = [];
    for (let i = 0; i < 60; i++) spray.push((await guest("POST", "/api/auth/login", { phone: String(9200000000 + i), password: "nope-nope" }, { ip: "203.0.113.6" })).status);
    check(spray.includes(429), "trying many accounts from one address is never stopped");

    /* ── Profile and password ────────────────────────────────── */
    for (const [field, values] of Object.entries({ name: bad.name, phone: bad.phone })) {
      for (const value of values) {
        expect(await customer("PUT", "/api/profile", { name: good.name, phone: good.phone, [field]: value }), 400, `profile, ${field} = ${show(value)}`);
      }
    }
    expect(await customer("PUT", "/api/profile", { name: good.name, phone: "091234-56781" }), 400, "profile, another person's number");
    expect(await admin("PUT", "/api/profile", { name: "Mill admin", phone: "9000000001" }), 400, "profile, admin changing number");
    for (const value of WRONG_KINDS) {
      expect(await customer("PUT", "/api/password", { current: value, password: "another-good-1" }), [400, 429], `change password, current = ${show(value)}`);
      expect(await customer("DELETE", "/api/account", { password: value }), [400, 429], `delete account, password = ${show(value)}`);
    }

    /* ── Orders ──────────────────────────────────────────────── */
    const oil = (await guest("GET", "/api/products")).json.find((p) => p.id === "mustard-oil-1l");
    const near = { lat: 23.6358, lng: 85.2785, accuracy: 30 };
    const order = { method: "delivery", name: good.name, phone: good.phone, address: "12, New Market, Patratu", location: near, items: [{ id: oil.id, qty: 1 }] };
    const orderCases = {
      method: [undefined, "", "drone", ...WRONG_KINDS],
      name: ["", "<b>", long(81), ...WRONG_KINDS],
      phone: ["", "123", ...WRONG_KINDS],
      address: [undefined, "", "a", long(301), ...WRONG_KINDS],
      notes: [long(301), "a\u0000b", ...WRONG_KINDS],
      items: [undefined, null, "", "x", {}, [], [null], [5], [{}], [{ id: oil.id }], [{ id: "nope", qty: 1 }], [{ id: ["x"], qty: 1 }],
        [{ id: { toString: 1 }, qty: 1 }], [{ id: long(5000), qty: 1 }],
        ...[0, -1, 1.5, 100, 1e9, "1e1", " 2 ", "0x10", true, null, [1], { valueOf: 1 }].map((qty) => [{ id: oil.id, qty }]),
        [{ id: oil.id, qty: 60 }, { id: oil.id, qty: 60 }], // more than 99 between them
        Array.from({ length: 31 }, () => ({ id: oil.id, qty: 1 }))],
      location: [undefined, null, "here", {}, [], { lat: "23.6", lng: "85.2", accuracy: "1" }, { ...near, accuracy: -5 },
        { ...near, lat: 123 }, { ...near, lat: null }, { lat: 0, lng: 0, accuracy: 1 }],
    };
    let buyers = 0;
    let buyer;
    const newBuyer = async () => {
      buyer = visitor(base); // a fresh account, so the hourly order limit is not what refuses
      await buyer("POST", "/api/auth/register", { ...good, phone: String(9300000000 + (buyers += 1)) });
    };
    let used = 0;
    for (const [field, values] of Object.entries(orderCases)) {
      for (const value of values) {
        if (used++ % 15 === 0) await newBuyer();
        expect(await buyer("POST", "/api/orders", { ...order, [field]: value }), 400, `order, ${field} = ${show(value)}`);
      }
    }
    const stock = (await guest("GET", "/api/products")).json.find((p) => p.id === oil.id).stock;
    check(stock === oil.stock, `refused orders took stock: ${oil.stock} became ${stock}`);
    await newBuyer();
    // The price sent by the browser is ignored.
    const placed = expect(await customer("POST", "/api/orders", { ...order, total: 0, status: "delivered", items: [{ id: oil.id, qty: 2, price: 0 }] }), 200, "good order").json;
    check(placed?.total === oil.price * 2 && placed.status === "pending", "the browser set the price or status");
    expect(await buyer("POST", `/api/orders/${placed.id}/cancel`), 404, "cancelling someone else's order");
    // One account cannot hold the whole stock in unpaid orders.
    await newBuyer();
    for (let i = 1; i <= 5; i++) expect(await buyer("POST", "/api/orders", order), 200, `open order ${i}`);
    expect(await buyer("POST", "/api/orders", order), 400, "a sixth open order");
    for (const status of [undefined, "", "delivered", "__proto__", "constructor", ...WRONG_KINDS]) {
      expect(await admin("PUT", `/api/admin/orders/${placed.id}`, { status }), 400, `order status = ${show(status)}`);
    }

    /* ── Reviews ─────────────────────────────────────────────── */
    for (const status of ["confirmed", "out_for_delivery", "delivered"]) await admin("PUT", `/api/admin/orders/${placed.id}`, { status });
    const reviews = `/api/products/${oil.id}/reviews`;
    for (const rating of [undefined, 0, 6, 2.5, "five", true, [5], ""]) {
      expect(await customer("POST", reviews, { rating, text: "Good" }), 400, `review, rating = ${show(rating)}`);
    }
    for (const text of [long(501), "a\u0000b", ...WRONG_KINDS.slice(0, 4)]) {
      expect(await customer("POST", reviews, { rating: 5, text }), 400, `review, text = ${show(text)}`);
    }
    expect(await customer("POST", reviews, { rating: 5, text: "बहुत अच्छा <3\nTwo lines" }), 200, "good review");

    /* ── Categories ──────────────────────────────────────────── */
    for (const [field, value] of [
      ...["", "  ", "a", "123", "!!!", "-", "<i>", long(31), "a\nb", "Oils", "OILS", ...HIDDEN, ...WRONG_KINDS].map((v) => ["name", v]),
      ...["123", long(31), "a\nb", ...WRONG_KINDS].map((v) => ["name_hi", v]),
    ]) {
      expect(await admin("POST", "/api/admin/categories", { name: "Honey", name_hi: "", [field]: value }), 400, `category, ${field} = ${show(value)}`);
    }
    expect(await admin("PUT", "/api/admin/categories/oil", { name: "Flours" }), 400, "category, another one's name");
    expect(await admin("PUT", "/api/admin/categories/nope", { name: "Honey" }), 404, "category that is not there");
    expect(await admin("DELETE", "/api/admin/categories/nope"), 404, "delete a category that is not there");
    expect(await guest("POST", "/api/admin/categories", { name: "Honey" }), 401, "category, signed out");
    for (let i = 4; i <= 12; i++) expect(await admin("POST", "/api/admin/categories", { name: `Extra ${i}` }), 200, `category ${i}`);
    expect(await admin("POST", "/api/admin/categories", { name: "Thirteenth" }), 400, "a thirteenth category");

    /* ── Products ────────────────────────────────────────────── */
    const product = { category: "oil", name: "Test Oil", name_hi: "", weight: "1 L", price: 100, stock: 5, image: "", description: "", description_hi: "", active: true };
    const jpeg = (bytes) => `data:image/jpeg;base64,${Buffer.from(bytes).toString("base64")}`;
    const productCases = {
      category: [undefined, "", "toys", ["oil"], ...WRONG_KINDS],
      name: ["", "  ", "a", "123", "!!!!", "-5", "😀😀", long(81), "a\nb", ...HIDDEN, ...WRONG_KINDS],
      name_hi: ["12345", "---", long(81), ...WRONG_KINDS],
      weight: ["", "-1 L", "−2 kg", "0 kg", "0", "0.0 L", "abc", "!!", "-", long(31), ...WRONG_KINDS],
      price: [undefined, null, "", 0, -1, 1.5, 100001, "abc", "1e3", " 5 ", "0x10", true, [5], { valueOf: 1 }],
      stock: [undefined, null, "", -1, 1.5, 100001, "abc", true, [5]],
      image: ["javascript:alert(1)", "data:text/html,x", "http://a.test/x.jpg", "https://", "https:// a", 'https://a.test/x" onerror="1',
        "/products/../server.js", "/photos/../../x.jpg", long(601), ...WRONG_KINDS],
      description: [long(601), "a\u0000b", ...WRONG_KINDS],
      description_hi: [long(601), ...WRONG_KINDS],
      active: ["false", "yes", 0, 1, {}, []],
      info: ["x", 5, true, [], { rows: 5 }, { rows: "no colon" }, { rows: ": 5" }, { rows: "Energy:" }, { rows: long(901) },
        { rows: "Energy: -884 kcal" }, { rows: "Fat: −1 g" }, { rows: "123: 45" }, { rows: "!!: 5" }, { rows: "Energy: ??" },
        { rows: Array(13).fill("a: 1").join("\n") }, { points: Array(7).fill("a").join("\n") }, { points: long(601) },
        { basis: long(41) }, { uses: long(201) }, { uses: "a\nb" }, { note: long(401) }, { note: "a\u0000b" }, { note_hi: ["x"] },
        { source: "javascript:alert(1)" }, { source: "http://a.test/x" }],
      photo: ["x", "data:image/png;base64,iVBORw0KGgo=", "data:image/svg+xml;base64,PHN2Zz4=", "data:image/jpeg;base64,", jpeg([1, 2, 3, 4]),
        jpeg([0xff, 0xd8, 0xff, 0, 0]), jpeg(Buffer.concat([Buffer.from([0xff, 0xd8, 0xff]), Buffer.alloc(900 * 1024), Buffer.from([0xff, 0xd9])])),
        12345, ["x"], {}],
    };
    const before = (await admin("GET", "/api/admin/products")).json.length;
    for (const [field, values] of Object.entries(productCases)) {
      for (const value of values) {
        expect(await admin("POST", "/api/admin/products", { ...product, [field]: value }), 400, `product, ${field} = ${show(value)}`);
      }
    }
    check((await admin("GET", "/api/admin/products")).json.length === before, "a refused product was saved");
    const full = Array(12).fill("N".repeat(40) + ": " + "9".repeat(30)).join("\n");
    for (const extra of [{ name: "घी Ghee", name_hi: "घी", weight: "0.5 L" }, { weight: "१ लीटर" }, { weight: "Pack of 2" }, { info: { rows: full } }, { info: { rows: "Trans fat: Nil" } }]) {
      const added = await admin("POST", "/api/admin/products", { ...product, ...extra, active: false });
      expect(added, 200, `unusual but real product, ${show(JSON.stringify(extra))}`);
      await admin("DELETE", `/api/admin/products/${added.json?.product?.id ?? added.json?.id}`);
    }
    expect(await admin("POST", "/api/admin/products", product), 200, "good product");
    expect(await admin("PUT", "/api/admin/products/nope", product), 404, "editing a product that is not there");

    /* ── The request itself ──────────────────────────────────── */
    for (const raw of ["", "{", "null", "[]", "[1]", '"text"', "12", `{"a":${long(20000, "[")}`]) {
      expect(await guest("POST", "/api/auth/login", null, { raw }), [400, 401], `body ${show(raw)}`);
    }
    expect(await guest("POST", "/api/auth/login", null, { raw: JSON.stringify({ phone: long(40 * 1024) }) }), 413, "a body over the limit");
    expect(await admin("POST", "/api/admin/products", null, { raw: JSON.stringify({ photo: long(1600 * 1024) }) }), 413, "a photo over the limit");
    for (const type of ["text/plain", "application/x-www-form-urlencoded", "multipart/form-data"]) {
      expect(await guest("POST", "/api/auth/login", null, { raw: "{}", type }), 415, `content type ${type}`);
    }
    for (const url of ["/api/nope", "/api/admin/products/a/b", "/api/orders/%00/cancel", `/api/products/${long(3000)}/nope`]) {
      expect(await guest("GET", url), [400, 404], `address ${show(url)}`);
    }
    for (const url of ["/..%2f..%2fserver.js", "/%2e%2e/%2e%2e/etc/passwd", "/assets/..%2f..%2f.env", "/.env", "/saved/shop.db", "/photos/..%2f..%2f.env"]) {
      const response = await guest("GET", url);
      checks += 1;
      if (response.text.includes("ADMIN_PASSWORD") || response.text.startsWith("SQLite") || response.text.includes("require(")) failures.push(`${url} gives away a file`);
    }
    for (const url of ["/%E0%A4%A", "/%00"]) expect(await guest("GET", url), 400, `address ${url}`);
    expect(await guest("POST", "/", {}), 405, "posting to a page");
    expect(await guest("GET", "/api/products"), 200, "still standing");
    checks += 1;
    if (/TypeError|RangeError|at async/.test(shop.log())) failures.push("the server logged a crash");
  } finally {
    shop.child.kill();
    fs.rmSync(folder, { recursive: true, force: true });
  }

  if (failures.length) {
    console.log(`${failures.length} of ${checks} checks failed:\n  ${failures.join("\n  ")}`);
    process.exit(1);
  }
  console.log(`ok  ${checks} hostile and unusual inputs`);
}

main().catch((error) => {
  console.error(error);
  process.exit(1);
});
