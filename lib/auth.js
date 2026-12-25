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

const publicUser = ({ id, name, phone, address, role }) => ({ id, name, phone, address, role });

// Letters of any script, with the marks and punctuation names use.
const NAME = /^\p{L}[\p{L}\p{M}\u200C\u200D .'’()-]*$/u;

function cleanName(value) {
  const name = text(value, "Name", 80);
  if (!NAME.test(name) || name.match(/\p{L}/gu).length < 2) throw new InvalidInput("Enter your name in letters.");
  return name;
}

/** One way of writing each mobile number, its ten digits, so it can be signed in with.  "" if it is not one. */
function phoneOf(value) {
  if (typeof value !== "string" || value.trim().length > 20) return "";
  return /^(?:\+91|0)?([6-9]\d{9})$/.exec(value.trim().replace(/[ -]/g, ""))?.[1] || "";
}

function cleanPhone(value) {
  text(value, "Phone number", 20);
  const phone = phoneOf(value);
  if (!phone) throw new InvalidInput("Enter a 10-digit mobile number.");
  return phone;
}

function cleanProfile(input) {
  const phone = cleanPhone(input.phone);
  const address = text(input.address, "Address", 300, false, true);
  const lines = address.split("\n").map((line) => line.trim());
  if (lines.length > 4) throw new InvalidInput("Address has too many lines.");
  if (lines.some((line) => line && !/[\p{L}\p{N}]/u.test(line))) throw new InvalidInput("Write your address in words and numbers.");
  // The last of four lines is the PIN code, and none in India starts with 0.
  const last = lines.at(-1);
  if ((lines.length === 4 && !/^[1-9]\d{5}$/.test(last)) || /^0\d{5}$/.test(last)) {
    throw new InvalidInput("Enter a 6-digit PIN code.");
  }
  return { name: cleanName(input.name), phone, address };
}

// The first ones anyone would try.
const COMMON = ["password", "password1", "password12", "password123", "passw0rd", "qwerty123", "qwertyui", "abcd1234", "abc12345", "iloveyou", "welcome1", "admin123", "india123"];

function cleanPassword(value) {
  if (typeof value !== "string" || value.length < 8) throw new InvalidInput("Use a password of at least 8 characters.");
  if (value.length > 200) throw new InvalidInput("Password is too long.");
  const plain = value.toLowerCase();
  // Only numbers covers the person's own phone number too.
  if (/^[\d\s+()-]+$/.test(value) || /^(.)\1*$/.test(value) || COMMON.includes(plain)) {
    throw new InvalidInput("That password is too easy to guess. Mix letters with numbers or words.");
  }
  return value;
}

/** What was typed as a password, for checking against the saved one. */
const typed = (value) => (typeof value === "string" ? value.slice(0, 200) : "");

function createAuth(db) {
  const byPhone = (phone) => db.get("SELECT * FROM users WHERE phone = ?", [phone]);
  const TAKEN = "An account with this phone number already exists.";

  async function addUser(input, role = "customer") {
    const profile = cleanProfile(input);
    if (await byPhone(profile.phone)) throw new InvalidInput(TAKEN);
    const user = { id: crypto.randomUUID(), password: hashPassword(cleanPassword(input.password)), role, ...profile };
    const added = await db.run(
      "INSERT OR IGNORE INTO users (id, phone, password, role, name, address) VALUES (?, ?, ?, ?, ?, ?)",
      [user.id, user.phone, user.password, user.role, user.name, user.address]
    );
    if (!added) throw new InvalidInput(TAKEN);
    return user;
  }

  /** The phone number is also the sign-in, so no two accounts may share one. */
  async function updateProfile(user, input) {
    const profile = cleanProfile(input);
    if (user.role === "admin" && profile.phone !== user.phone) {
      throw new InvalidInput("The admin phone number is set in the server's settings.");
    }
    const changed = await db.run("UPDATE OR IGNORE users SET name = ?, phone = ?, address = ? WHERE id = ?", [
      profile.name,
      profile.phone,
      profile.address,
      user.id,
    ]);
    if (!changed) throw new InvalidInput(TAKEN);
    return { ...user, ...profile };
  }

  /** The admin comes from the server's settings, never from the sign-up form. */
  async function ensureAdmin(number, password) {
    const phone = cleanPhone(number);
    const existing = await byPhone(phone);
    if (!existing) return addUser({ name: "Mill admin", phone, password }, "admin");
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

  async function signIn(phone, password) {
    const user = await byPhone(phoneOf(phone));
    // Hash even for an unknown number, so both answers take as long.
    const ok = passwordMatches(typed(password), user ? user.password : hashPassword("nobody"));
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
    if (!passwordMatches(typed(password), user.password)) throw new InvalidInput("Wrong password.");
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

  /** Stores a new password and signs out every device that used the old one. */
  async function setPassword(id, password) {
    const hash = hashPassword(cleanPassword(password));
    await db.run("UPDATE users SET password = ? WHERE id = ?", [hash, id]);
    await db.run("DELETE FROM sessions WHERE user_id = ?", [id]);
  }

  /** The mill's reset, for a customer who has forgotten theirs.  Returns their phone number, or null. */
  async function resetPassword(id, password) {
    const user = await db.get("SELECT phone FROM users WHERE id = ? AND role = 'customer'", [id]);
    if (!user) return null;
    await setPassword(id, password);
    return user.phone;
  }

  /** A customer's own change.  The caller signs this device in again. */
  async function changePassword(user, current, password) {
    // The server's settings would put the old one back at the next start.
    if (user.role === "admin") throw new InvalidInput("The admin password is set in the server's settings.");
    if (!passwordMatches(typed(current), user.password)) throw new InvalidInput("Wrong current password.");
    await setPassword(user.id, password);
  }

  return { addUser, updateProfile, ensureAdmin, signIn, startSession, userFor, signOut, deleteAccount, resetPassword, changePassword };
}

module.exports = { createAuth, publicUser, phoneOf, cleanProfile };
