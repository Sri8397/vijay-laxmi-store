"use strict";

/**
 * The shop's database.  A hosted copy uses Turso (hosted SQLite) over its HTTP
 * API; on your own computer the same SQL runs on a file in the saved folder.
 * Neither needs a package.
 */

const fs = require("fs");
const path = require("path");
const { BATCHES, CATEGORIES } = require("./catalog");

const SCHEMA = [
  // People sign in with their phone number.
  `CREATE TABLE IF NOT EXISTS users (id TEXT PRIMARY KEY, phone TEXT NOT NULL UNIQUE, password TEXT NOT NULL,
     role TEXT NOT NULL, name TEXT NOT NULL, address TEXT NOT NULL)`,
  `CREATE TABLE IF NOT EXISTS sessions (hash TEXT PRIMARY KEY, user_id TEXT NOT NULL, expires INTEGER NOT NULL)`,
  `CREATE TABLE IF NOT EXISTS products (id TEXT PRIMARY KEY, category TEXT NOT NULL, name TEXT NOT NULL,
     name_hi TEXT NOT NULL, weight TEXT NOT NULL, price INTEGER NOT NULL, stock INTEGER NOT NULL CHECK (stock >= 0),
     image TEXT NOT NULL, description TEXT NOT NULL, description_hi TEXT NOT NULL, active INTEGER NOT NULL,
     info TEXT NOT NULL DEFAULT '')`,
  `CREATE TABLE IF NOT EXISTS orders (number INTEGER PRIMARY KEY, id TEXT NOT NULL UNIQUE, user_id TEXT NOT NULL,
     data TEXT NOT NULL)`,
  `CREATE INDEX IF NOT EXISTS orders_by_user ON orders (user_id)`,
  `CREATE TABLE IF NOT EXISTS reviews (id TEXT PRIMARY KEY, product_id TEXT NOT NULL, user_id TEXT NOT NULL,
     name TEXT NOT NULL, rating INTEGER NOT NULL, text TEXT NOT NULL, created TEXT NOT NULL,
     UNIQUE (product_id, user_id))`,
  `CREATE TABLE IF NOT EXISTS photos (id TEXT PRIMARY KEY, data TEXT NOT NULL)`,
  `CREATE TABLE IF NOT EXISTS meta (key TEXT PRIMARY KEY, value TEXT NOT NULL)`,
  `CREATE TABLE IF NOT EXISTS categories (id TEXT PRIMARY KEY, name TEXT NOT NULL, name_hi TEXT NOT NULL)`,
];

const PRODUCT_COLUMNS = [
  "id", "category", "name", "name_hi", "weight", "price", "stock", "image", "description", "description_hi", "active", "info",
];

function localEngine(file) {
  const { DatabaseSync } = require("node:sqlite");
  fs.mkdirSync(path.dirname(file), { recursive: true });
  const sqlite = new DatabaseSync(file);
  const execute = async (sql, args = []) => {
    const statement = sqlite.prepare(sql);
    if (/^\s*select/i.test(sql)) return { rows: statement.all(...args).map((row) => ({ ...row })), changes: 0 };
    return { rows: [], changes: Number(statement.run(...args).changes) };
  };
  return {
    execute,
    shared: true, // One connection: reads must not slip into another request's transaction.
    async transaction(work) {
      await execute("BEGIN IMMEDIATE");
      try {
        const result = await work(execute);
        await execute("COMMIT");
        return result;
      } catch (error) {
        await execute("ROLLBACK");
        throw error;
      }
    },
    close: () => sqlite.close(),
  };
}

const encode = (value) => {
  if (value === null || value === undefined) return { type: "null" };
  if (Number.isInteger(value)) return { type: "integer", value: String(value) };
  if (typeof value === "number") return { type: "float", value };
  return { type: "text", value: String(value) };
};
const decode = (cell) => (cell.type === "null" ? null : cell.type === "integer" ? Number(cell.value) : cell.value);

function tursoEngine(url, token) {
  const home = url.replace(/^libsql:/, "https:").replace(/\/+$/, "");

  /** Runs one statement; `stream` keeps a connection open between calls. */
  async function send(sql, args, stream, close) {
    const requests = [{ type: "execute", stmt: { sql, args: args.map(encode) } }];
    if (close) requests.push({ type: "close" });
    const response = await fetch(`${stream.base || home}/v2/pipeline`, {
      method: "POST",
      headers: { Authorization: `Bearer ${token}`, "Content-Type": "application/json" },
      body: JSON.stringify({ baton: stream.baton, requests }),
      signal: AbortSignal.timeout(8000),
    });
    if (!response.ok) throw new Error(`Database answered ${response.status}`);
    const body = await response.json();
    stream.baton = body.baton;
    stream.base = body.base_url || stream.base;
    const [first] = body.results;
    if (first.type !== "ok") throw new Error(`Database: ${first.error?.message || "statement failed"}`);
    const { cols, rows, affected_row_count } = first.response.result;
    return {
      rows: rows.map((row) => Object.fromEntries(cols.map((col, i) => [col.name, decode(row[i])]))),
      changes: affected_row_count,
    };
  }

  return {
    execute: (sql, args = []) => send(sql, args, { baton: null }, true),
    shared: false,
    async transaction(work) {
      const stream = { baton: null };
      const execute = (sql, args = []) => send(sql, args, stream, false);
      await execute("BEGIN IMMEDIATE");
      try {
        const result = await work(execute);
        await send("COMMIT", [], stream, true);
        return result;
      } catch (error) {
        await send("ROLLBACK", [], stream, true).catch(() => {});
        throw error;
      }
    },
    close: () => {},
  };
}

/** Accounts made when sign-in was by email keep their ids, passwords and orders, and move to their phone number. */
async function signInByPhone(db) {
  const columns = await db.query("SELECT name FROM pragma_table_info('users')");
  if (!columns.some((column) => column.name === "email")) return;
  const ten = "substr(replace(replace(phone, ' ', ''), '-', ''), -10)";
  await db.tx(async (tx) => {
    if (await tx.get(`SELECT ${ten} AS number FROM users GROUP BY number HAVING COUNT(*) > 1`)) {
      throw new Error("Two accounts have the same phone number. Change or delete one of them first.");
    }
    await tx.run("ALTER TABLE users RENAME TO users_by_email");
    await tx.run(SCHEMA[0]);
    await tx.run(
      `INSERT INTO users (id, phone, password, role, name, address)
       SELECT id, ${ten}, password, role, name, address FROM users_by_email`
    );
    await tx.run("DROP TABLE users_by_email");
  });
}

/** Shops made before products had nutrition panels get the column for them. */
async function addProductInfo(db) {
  const columns = await db.query("SELECT name FROM pragma_table_info('products')");
  if (!columns.some((column) => column.name === "info")) {
    await db.run("ALTER TABLE products ADD COLUMN info TEXT NOT NULL DEFAULT ''");
  }
}

/** A shop with none gets the first three.  One is always kept, so removed ones stay removed. */
async function addCategories(db) {
  if (await db.get("SELECT id FROM categories LIMIT 1")) return;
  for (const row of CATEGORIES) await db.run("INSERT INTO categories (id, name, name_hi) VALUES (?, ?, ?)", row);
}

async function openDb({ url, token, file }) {
  const engine = url ? tursoEngine(url, token) : localEngine(file);

  // Writes and transactions take turns: the shop is one process.
  let tail = Promise.resolve();
  const inTurn = (work) => {
    const result = tail.then(work);
    tail = result.catch(() => {});
    return result;
  };

  const wrap = (execute) => ({
    query: async (sql, args) => (await execute(sql, args)).rows,
    get: async (sql, args) => (await execute(sql, args)).rows[0] || null,
    run: async (sql, args) => (await execute(sql, args)).changes,
  });
  const direct = wrap((sql, args) => engine.execute(sql, args));
  const queued = wrap((sql, args) => inTurn(() => engine.execute(sql, args)));
  const reads = engine.shared ? queued : direct;

  const db = {
    query: reads.query,
    get: reads.get,
    run: queued.run,
    tx: (work) => inTurn(() => engine.transaction((execute) => work(wrap(execute)))),
    close: engine.close,
  };

  for (const statement of SCHEMA) await db.run(statement);
  await signInByPhone(db);
  await addProductInfo(db);
  await addCategories(db);

  // Sample products go in once, even if the admin later deletes them all.
  for (const [key, products] of BATCHES) {
    if (await db.get("SELECT value FROM meta WHERE key = ?", [key])) continue;
    await db.tx(async (tx) => {
      for (const product of products) await insertProduct(tx, product, "INSERT OR IGNORE");
      await tx.run("INSERT OR IGNORE INTO meta (key, value) VALUES (?, '1')", [key]);
    });
  }
  return db;
}

const stored = {
  active: (product) => Number(product.active),
  info: (product) => (Object.keys(product.info ?? {}).length ? JSON.stringify(product.info) : ""),
};
const toRow = (product) => PRODUCT_COLUMNS.map((c) => (stored[c] ? stored[c](product) : product[c]));
const toProduct = (row) => row && { ...row, active: Boolean(row.active), info: row.info ? JSON.parse(row.info) : {} };

const insertProduct = (db, product, verb = "INSERT") =>
  db.run(
    `${verb} INTO products (${PRODUCT_COLUMNS.join(", ")}) VALUES (${PRODUCT_COLUMNS.map(() => "?").join(", ")})`,
    toRow(product)
  );

const updateProduct = (db, product) =>
  db.run(`UPDATE products SET ${PRODUCT_COLUMNS.map((c) => `${c} = ?`).join(", ")} WHERE id = ?`, [
    ...toRow(product),
    product.id,
  ]);

const listProducts = async (db, { onlyActive = false } = {}) =>
  (await db.query(`SELECT * FROM products ${onlyActive ? "WHERE active = 1" : ""} ORDER BY rowid`)).map(toProduct);

const listCategories = (db) => db.query("SELECT id, name, name_hi FROM categories ORDER BY rowid");

/** How many orders each product is in, cancelled and completed ones too. */
const orderCounts = async (db) =>
  new Map(
    (
      await db.query(
        `SELECT json_extract(item.value, '$.id') AS id, COUNT(DISTINCT orders.number) AS n
         FROM orders, json_each(orders.data, '$.items') AS item GROUP BY 1`
      )
    ).map((row) => [row.id, Number(row.n)])
  );

module.exports = { openDb, insertProduct, updateProduct, listProducts, listCategories, orderCounts };
