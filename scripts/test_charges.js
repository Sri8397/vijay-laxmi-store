"use strict";

/** Delivery fee, discount and the mill's Telegram alert, checked on a real shop with a stand-in for Telegram. */

const assert = require("assert/strict");
const crypto = require("crypto");
const fs = require("fs");
const http = require("http");
const os = require("os");
const path = require("path");
const { spawn } = require("child_process");
const { charges } = require("../lib/orders");
const mill = require("../lib/mill.json");

// The rules as agreed, on both sides of every edge.
const EDGES = [
  [60, "delivery", 50, 0, 110],
  [99, "delivery", 50, 0, 149],
  [100, "delivery", 20, 0, 120],
  [199, "delivery", 20, 0, 219],
  [200, "delivery", 0, 0, 200],
  [999, "delivery", 0, 0, 999],
  [1000, "delivery", 0, 50, 950],
  [1250, "delivery", 0, 63, 1187], // the discount is rounded up to a whole rupee
  [60, "pickup", 0, 0, 60],
  [1000, "pickup", 0, 50, 950],
];
for (const [subtotal, method, fee, discount, total] of EDGES) {
  assert.deepEqual(charges(subtotal, method), { fee, discount, total }, `${method} of ₹${subtotal}`);
}

// The website's own copy of the rule must never disagree with the server's.
const source = fs.readFileSync(path.join(__dirname, "..", "web/src/lib/charges.js"), "utf8").replace(/^export /gm, "");
const web = new Function(`${source}; return { charges, nudge };`)();
for (let subtotal = 0; subtotal <= 3000; subtotal++) {
  for (const method of ["delivery", "pickup"]) {
    assert.deepEqual(web.charges(mill, subtotal, method), charges(subtotal, method), `website: ${method} of ₹${subtotal}`);
  }
}
assert.deepEqual(web.nudge(mill, 160, "delivery"), ["addForFree", 40]);
assert.deepEqual(web.nudge(mill, 960, "delivery"), ["addForOff", 40]);
assert.equal(web.nudge(mill, 1000, "delivery"), null);
console.log("ok  delivery fees and discount");

const listen = (server) => new Promise((done) => server.listen(0, "127.0.0.1", () => done(server.address().port)));
const freePort = async () => {
  const probe = http.createServer();
  const port = await listen(probe);
  await new Promise((done) => probe.close(done));
  return port;
};

async function shop(env) {
  const port = await freePort();
  // A database of its own: never the one the shop keeps its real orders in.
  const folder = fs.mkdtempSync(path.join(os.tmpdir(), "shop-charges-"));
  const child = spawn(process.execPath, [path.join(__dirname, "..", "server.js")], {
    env: { PATH: process.env.PATH, PORT: String(port), SAVED_DIR: folder, ...env },
    stdio: ["ignore", "pipe", "pipe"],
  });
  let log = "";
  child.stderr.on("data", (d) => (log += d));
  await new Promise((done, fail) => {
    child.stdout.on("data", (d) => String(d).includes("shop on") && done());
    child.on("exit", (code) => fail(new Error(`server stopped with ${code}\n${log}`)));
  });
  let cookie = "";
  const call = async (method, url, body) => {
    const res = await fetch(`http://127.0.0.1:${port}/api${url}`, {
      method,
      headers: { cookie, ...(body && { "Content-Type": "application/json" }) },
      body: body && JSON.stringify(body),
    });
    cookie = res.headers.get("set-cookie")?.split(";")[0] ?? cookie;
    return { status: res.status, json: await res.json() };
  };
  const remove = () => fs.rmSync(folder, { recursive: true, force: true });
  const page = async (url) => {
    const res = await fetch(`http://127.0.0.1:${port}${url}`);
    return { status: res.status, text: await res.text() };
  };
  return { child, call, page, log: () => log, remove };
}

const until = async (check) => {
  for (let i = 0; i < 100 && !check(); i++) await new Promise((done) => setTimeout(done, 50));
  assert.ok(check(), "waited too long");
};

(async () => {
  const sent = [];
  let answer = 200;
  let photoAnswer = null;
  const telegram = http.createServer((req, res) => {
    const parts = [];
    req.on("data", (d) => parts.push(d));
    req.on("end", async () => {
      const type = req.headers["content-type"];
      const body = Buffer.concat(parts);
      let message;
      if (type.startsWith("application/json")) message = JSON.parse(body);
      else {
        const form = Object.fromEntries(await new Response(body, { headers: { "Content-Type": type } }).formData());
        message = { ...form, reply_markup: JSON.parse(form.reply_markup ?? "null"), text: form.caption, photo: Buffer.from(await form.photo.arrayBuffer()) };
      }
      sent.push({ url: req.url, ...message });
      const status = req.url.endsWith("/sendPhoto") ? photoAnswer ?? answer : answer;
      res.writeHead(status, { "Content-Type": "application/json" }).end('{"ok":true}');
    });
  });
  const port = await listen(telegram);
  const token = "123:test-token";
  const { child, call, page, log, remove } = await shop({ TELEGRAM_BOT_TOKEN: token, TELEGRAM_CHAT_ID: "42", TELEGRAM_API_URL: `http://127.0.0.1:${port}`, SITE_URL: "https://shop.example.test" });
  try {
    const password = crypto.randomBytes(9).toString("hex");
    await call("POST", "/auth/register", { name: "Alert Buyer", phone: "9876500001", password });
    const order = {
      method: "delivery", name: "Alert Buyer", phone: "9876500001", address: "Quiet Lane 7, Patratu",
      location: { lat: mill.lat, lng: mill.lng, accuracy: 20 }, items: [{ id: "mustard-oil-1l", qty: 5 }],
    };
    const placed = await call("POST", "/orders", { ...order, fee: 0, discount: 999 });
    assert.equal(placed.status, 200);
    assert.deepEqual([placed.json.fee, placed.json.discount, placed.json.total], [0, 55, 1045], "worked out by the shop, not the browser");

    await until(() => sent.length === 1);
    const [message] = sent;
    assert.equal(message.url, `/bot${token}/sendPhoto`);
    assert.equal(message.chat_id, "42");
    assert.equal(message.photo.subarray(1, 4).toString(), "PNG", "the receipt picture");
    assert.ok(message.photo.length > 20000, "a picture with something drawn on it");
    assert.ok(!message.text.includes("http"), "the buttons carry the links, not the words");
    const at = (path) => `https://shop.example.test/${path}?order=${placed.json.number}`;
    assert.deepEqual(message.reply_markup, {
      inline_keyboard: [[{ text: "Open in app", url: at("open") }, { text: "Open website", url: at("admin/orders") }]],
    });
    for (const said of [`New order #${placed.json.number}`, "5 × Kacchi Ghani Mustard Oil 1 L", "Total ₹1045", "discount ₹55"]) {
      assert.ok(message.text.includes(said), `the message should say "${said}":\n${message.text}`);
    }
    for (const private_ of ["Alert Buyer", "9876500001", "Quiet Lane"]) assert.ok(!message.text.includes(private_), "no customer details");

    const open = await page(`/open?order=${placed.json.number}`);
    assert.equal(open.status, 200);
    assert.ok(open.text.includes("intent://shop.example.test/open?order=") && open.text.includes("package=in.vijaylaxmi.shop"));
    assert.ok(!(await page("/open?order=1%3Cb%3E")).text.includes("Order #1<"), "only digits reach the page");
    assert.equal((await page("/open?order=x")).status, 404);

    photoAnswer = 400; // a refused picture still leaves the words, without the customer's details
    assert.equal((await call("POST", "/orders", order)).status, 200);
    await until(() => sent.length === 3);
    assert.equal(sent[2].url, `/bot${token}/sendMessage`);
    assert.ok(sent[2].text.startsWith("New order #") && !sent[2].text.includes("Quiet Lane"));
    assert.equal(sent[2].reply_markup.inline_keyboard[0].length, 2);
    photoAnswer = null;

    answer = 500; // Telegram being down must not lose the sale
    assert.equal((await call("POST", "/orders", order)).status, 200);
    await until(() => log().includes("refused (500)"));
    assert.ok(!log().includes(token), "the token is never logged");

    answer = 200;
    telegram.close();
    telegram.closeAllConnections();
    assert.equal((await call("POST", "/orders", order)).status, 200);
    await until(() => log().includes("could not be sent"));
    assert.ok(!log().includes(token), "the token is never logged");
    console.log("ok  the mill's Telegram alert");
  } finally {
    child.kill();
    telegram.close();
    remove();
  }
})().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
