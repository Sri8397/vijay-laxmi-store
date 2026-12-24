"use strict";

/**
 * Accounts and sign-in.
 *
 * Passwords are kept as scrypt hashes.  A session is a random token in an
 * HttpOnly cookie; only its SHA-256 is saved, so the saved file cannot be used
 * to sign in.
 */

const crypto = require("crypto");
const { InvalidInput, text } = require("./catalog");

const SESSION_DAYS = 30;
const COOKIE = "vl_session";

const sha256 = (value) => crypto.createHash("sha256").update(value).digest("hex");

function hashPassword(password, salt = crypto.randomBytes(16).toString("hex")) {
  return `${salt}:${crypto.scryptSync(password, salt, 64).toString("hex")}`;
}

function passwordMatches(password, stored) {
  const [salt] = stored.split(":");
  return crypto.timingSafeEqual(Buffer.from(hashPassword(password, salt)), Buffer.from(stored));
}

const publicUser = ({ id, name, email, phone, address, role }) => ({ id, name, email, phone, address, role });

function cleanProfile(input) {
  const phone = text(input.phone, "Phone number", 20).replace(/[\s-]/g, "");
  if (!/^(\+91|0)?[6-9]\d{9}$/.test(phone)) throw new InvalidInput("Enter a 10-digit mobile number.");
  return { name: text(input.name, "Name", 80), phone, address: text(input.address, "Address", 300, false) };
}

function cleanEmail(value) {
  const email = text(value, "Email", 120).toLowerCase();
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) throw new InvalidInput("Enter a valid email address.");
  return email;
}

function cleanPassword(value) {
  const password = String(value ?? "");
  if (password.length < 8 || password.length > 200) throw new InvalidInput("Use a password of at least 8 characters.");
  return password;
}

function createAuth(db) {
  const byEmail = (email) => db.get("SELECT * FROM users WHERE email = ?", [email]);
  const TAKEN = "An account with this email already exists.";

  async function addUser(input, role = "customer") {
    const email = cleanEmail(input.email);
    if (await byEmail(email)) throw new InvalidInput(TAKEN);
    const user = {
      id: crypto.randomUUID(),
      email,
      password: hashPassword(cleanPassword(input.password)),
      role,
      ...cleanProfile(input),
    };
    const added = await db.run(
      "INSERT OR IGNORE INTO users (id, email, password, role, name, phone, address) VALUES (?, ?, ?, ?, ?, ?, ?)",
      [user.id, user.email, user.password, user.role, user.name, user.phone, user.address]
    );
    if (!added) throw new InvalidInput(TAKEN);
    return user;
  }

  /** The admin comes from the server's settings, never from the sign-up form. */
  async function ensureAdmin(email, password) {
    const clean = cleanEmail(email);
    const existing = await byEmail(clean);
    if (!existing) return addUser({ name: "Mill admin", email: clean, password, phone: "8084022071" }, "admin");
    if (existing.role !== "admin" || !passwordMatches(password, existing.password)) {
      // Whoever had this account before is signed out.
      await db.run("DELETE FROM sessions WHERE user_id = ?", [existing.id]);
      await db.run("UPDATE users SET role = 'admin', password = ? WHERE id = ?", [
        hashPassword(cleanPassword(password)),
        existing.id,
      ]);
    }
    return existing;
  }

  async function signIn(email, password) {
    const user = await byEmail(String(email ?? "").trim().toLowerCase());
    // Hash even for an unknown email, so both answers take as long.
    const ok = passwordMatches(String(password ?? "").slice(0, 200), user ? user.password : hashPassword("nobody"));
    return user && ok ? user : null;
  }

  async function startSession(user, secure) {
    const token = crypto.randomBytes(32).toString("base64url");
    await db.run("DELETE FROM sessions WHERE expires < ?", [Date.now()]);
    await db.run("INSERT INTO sessions (hash, user_id, expires) VALUES (?, ?, ?)", [
      sha256(token),
      user.id,
      Date.now() + SESSION_DAYS * 864e5,
    ]);
    return cookie(token, SESSION_DAYS * 86400, secure);
  }

  const cookie = (value, maxAge, secure) =>
    `${COOKIE}=${value}; Path=/; HttpOnly; SameSite=Lax; Max-Age=${maxAge}${secure ? "; Secure" : ""}`;

  const tokenOf = (req) => new RegExp(`(?:^|;\\s*)${COOKIE}=([\\w-]+)`).exec(req.headers.cookie || "")?.[1];

  async function userFor(req) {
    const token = tokenOf(req);
    if (!token) return null;
    return db.get(
      "SELECT users.* FROM sessions JOIN users ON users.id = sessions.user_id WHERE sessions.hash = ? AND sessions.expires > ?",
      [sha256(token), Date.now()]
    );
  }

  async function signOut(req, secure) {
    const token = tokenOf(req);
    if (token) await db.run("DELETE FROM sessions WHERE hash = ?", [sha256(token)]);
    return cookie("", 0, secure);
  }

  /** Removes the person; past orders stay in the mill's books without their details. */
  async function deleteAccount(user, password) {
    if (user.role === "admin") throw new InvalidInput("The admin account cannot be deleted here.");
    if (!passwordMatches(String(password ?? "").slice(0, 200), user.password)) throw new InvalidInput("Wrong password.");
    await db.tx(async (tx) => {
      const orders = (await tx.query("SELECT data FROM orders WHERE user_id = ?", [user.id])).map((r) => JSON.parse(r.data));
      if (orders.some((o) => o.status !== "delivered" && o.status !== "cancelled")) {
        throw new InvalidInput("You have an order in progress. Wait for it to finish, or cancel it first.");
      }
      for (const order of orders) {
        const blank = { ...order, userId: "", name: "Deleted account", phone: "", address: "", notes: "" };
        await tx.run("UPDATE orders SET user_id = '', data = ? WHERE id = ?", [JSON.stringify(blank), order.id]);
      }
      await tx.run("DELETE FROM reviews WHERE user_id = ?", [user.id]);
      await tx.run("DELETE FROM sessions WHERE user_id = ?", [user.id]);
      await tx.run("DELETE FROM users WHERE id = ?", [user.id]);
    });
  }

  return { addUser, ensureAdmin, signIn, startSession, userFor, signOut, deleteAccount };
}

module.exports = { createAuth, publicUser, cleanProfile };
