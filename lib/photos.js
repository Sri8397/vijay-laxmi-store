"use strict";

/**
 * Product photos the admin adds from a phone or computer.  The browser shrinks
 * each to a small JPEG, and it is kept in the database: a free host forgets its
 * own files.
 */

const crypto = require("crypto");
const { InvalidInput } = require("./catalog");

const MAX_BYTES = 800 * 1024;
const idOf = (image) => /^\/photos\/([\w-]+)\.jpg$/.exec(image)?.[1];

/** Checks the data address the browser sends and returns the base64 inside it. */
function cleanPhoto(value) {
  const data = typeof value === "string" ? /^data:image\/jpeg;base64,([A-Za-z0-9+/]+={0,2})$/.exec(value)?.[1] : null;
  const bytes = data && Buffer.from(data, "base64");
  // A JPEG starts and ends with its own marks.
  if (!bytes || bytes.readUIntBE(0, Math.min(3, bytes.length)) !== 0xffd8ff || bytes.length < 4 || bytes.readUInt16BE(bytes.length - 2) !== 0xffd9) throw new InvalidInput("That photo could not be read.");
  if (bytes.length > MAX_BYTES) throw new InvalidInput("That photo is too large.");
  return data;
}

async function savePhoto(db, data) {
  const id = crypto.randomUUID();
  await db.run("INSERT INTO photos (id, data) VALUES (?, ?)", [id, data]);
  return `/photos/${id}.jpg`;
}

async function readPhoto(db, image) {
  const id = idOf(image);
  const row = id && (await db.get("SELECT data FROM photos WHERE id = ?", [id]));
  return row ? Buffer.from(row.data, "base64") : null;
}

/** Forgets a photo once no product shows it. */
async function dropPhoto(db, image) {
  const id = idOf(image);
  if (id && !(await db.get("SELECT id FROM products WHERE image = ?", [image]))) {
    await db.run("DELETE FROM photos WHERE id = ?", [id]);
  }
}

module.exports = { cleanPhoto, savePhoto, readPhoto, dropPhoto };
