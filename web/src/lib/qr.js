// A small QR code maker: text as bytes, error correction level M, versions 1 to 10.

// Per version: [all codewords, check codewords in each block, blocks]
const VERSIONS = [
  [26, 10, 1], [44, 16, 1], [70, 26, 1], [100, 18, 2], [134, 24, 2],
  [172, 16, 4], [196, 18, 4], [242, 22, 4], [292, 22, 5], [346, 26, 5],
];
const ALIGN = [[], [6, 18], [6, 22], [6, 26], [6, 30], [6, 34], [6, 22, 38], [6, 24, 42], [6, 26, 46], [6, 28, 50]];
const MASKS = [
  (x, y) => (x + y) % 2,
  (x, y) => y % 2,
  (x) => x % 3,
  (x, y) => (x + y) % 3,
  (x, y) => (Math.floor(x / 3) + Math.floor(y / 2)) % 2,
  (x, y) => ((x * y) % 2) + ((x * y) % 3),
  (x, y) => (((x * y) % 2) + ((x * y) % 3)) % 2,
  (x, y) => (((x + y) % 2) + ((x * y) % 3)) % 2,
];

// Reed-Solomon arithmetic in GF(256).
const multiply = (a, b) => {
  let out = 0;
  for (let i = 7; i >= 0; i--) out = (out << 1) ^ ((out >>> 7) * 0x11d) ^ (((b >>> i) & 1) * a);
  return out;
};

function checkBytes(data, length) {
  const divisor = Array(length).fill(0);
  divisor[length - 1] = 1;
  let root = 1;
  for (let i = 0; i < length; i++) {
    for (let j = 0; j < length; j++) divisor[j] = multiply(divisor[j], root) ^ (divisor[j + 1] ?? 0);
    root = multiply(root, 2);
  }
  const rest = Array(length).fill(0);
  for (const byte of data) {
    const factor = byte ^ rest.shift();
    rest.push(0);
    divisor.forEach((d, i) => (rest[i] ^= multiply(d, factor)));
  }
  return rest;
}

/** The data with its padding and check bytes, interleaved as the code is filled. */
function codewords(bytes, version) {
  const [total, check, blocks] = VERSIONS[version - 1];
  const room = total - check * blocks;
  const bits = [];
  const add = (value, length) => {
    for (let i = length - 1; i >= 0; i--) bits.push((value >>> i) & 1);
  };
  add(4, 4); // byte mode
  add(bytes.length, version < 10 ? 8 : 16);
  bytes.forEach((b) => add(b, 8));
  add(0, Math.min(4, room * 8 - bits.length));
  add(0, (8 - (bits.length % 8)) % 8);
  const data = [];
  for (let i = 0; i < bits.length; i += 8) data.push(parseInt(bits.slice(i, i + 8).join(""), 2));
  for (let pad = 0xec; data.length < room; pad ^= 0xec ^ 0x11) data.push(pad);

  const short = Math.floor(room / blocks);
  const parts = [];
  for (let i = 0, at = 0; i < blocks; i++) {
    const length = short + (i >= blocks - (room % blocks) ? 1 : 0);
    const part = data.slice(at, (at += length));
    parts.push({ data: part, check: checkBytes(part, check) });
  }
  const out = [];
  for (let i = 0; i <= short; i++) parts.forEach((p) => i < p.data.length && out.push(p.data[i]));
  for (let i = 0; i < check; i++) parts.forEach((p) => out.push(p.check[i]));
  return out;
}

/** Appends the remainder that protects the format and version numbers. */
function protect(value, generator, length) {
  let rest = value;
  for (let i = 0; i < length; i++) rest = (rest << 1) ^ ((rest >>> (length - 1)) * generator);
  return (value << length) | rest;
}

function draw(version, data, mask) {
  const size = 17 + 4 * version;
  const dark = Array.from({ length: size }, () => Array(size).fill(false));
  const fixed = Array.from({ length: size }, () => Array(size).fill(false));
  const set = (x, y, on) => {
    if (x < 0 || y < 0 || x >= size || y >= size) return;
    dark[y][x] = Boolean(on);
    fixed[y][x] = true;
  };

  for (let i = 0; i < size; i++) {
    set(6, i, i % 2 === 0);
    set(i, 6, i % 2 === 0);
  }
  for (const [cx, cy] of [[3, 3], [size - 4, 3], [3, size - 4]]) {
    for (let dy = -4; dy <= 4; dy++) {
      for (let dx = -4; dx <= 4; dx++) {
        const ring = Math.max(Math.abs(dx), Math.abs(dy));
        set(cx + dx, cy + dy, ring !== 2 && ring !== 4);
      }
    }
  }
  const spots = ALIGN[version - 1];
  const last = spots.length - 1;
  spots.forEach((cx, i) =>
    spots.forEach((cy, j) => {
      if ((i === 0 && j === 0) || (i === 0 && j === last) || (i === last && j === 0)) return; // a finder is there
      for (let dy = -2; dy <= 2; dy++) {
        for (let dx = -2; dx <= 2; dx++) set(cx + dx, cy + dy, Math.max(Math.abs(dx), Math.abs(dy)) !== 1);
      }
    })
  );

  const format = protect(mask, 0x537, 10) ^ 0x5412; // level M is 00
  const bit = (i) => (format >>> i) & 1;
  for (let i = 0; i <= 5; i++) set(8, i, bit(i));
  set(8, 7, bit(6));
  set(8, 8, bit(7));
  set(7, 8, bit(8));
  for (let i = 9; i < 15; i++) set(14 - i, 8, bit(i));
  for (let i = 0; i < 8; i++) set(size - 1 - i, 8, bit(i));
  for (let i = 8; i < 15; i++) set(8, size - 15 + i, bit(i));
  set(8, size - 8, true);
  if (version >= 7) {
    const number = protect(version, 0x1f25, 12);
    for (let i = 0; i < 18; i++) {
      const a = size - 11 + (i % 3);
      const b = Math.floor(i / 3);
      set(a, b, (number >>> i) & 1);
      set(b, a, (number >>> i) & 1);
    }
  }

  // The data runs up and down in two-module columns, from the right.
  let at = 0;
  for (let right = size - 1; right >= 1; right -= 2) {
    if (right === 6) right = 5;
    for (let step = 0; step < size; step++) {
      for (const x of [right, right - 1]) {
        const y = (right + 1) & 2 ? step : size - 1 - step;
        if (fixed[y][x]) continue;
        const value = at < data.length * 8 ? (data[at >>> 3] >>> (7 - (at & 7))) & 1 : 0;
        at++;
        dark[y][x] = Boolean(value ^ (MASKS[mask](x, y) === 0));
      }
    }
  }
  return dark;
}

/** Lower is easier to scan: long runs, solid blocks and an uneven mix count against a mask. */
function penalty(dark) {
  const size = dark.length;
  const lines = [...dark, ...dark.map((_, x) => dark.map((row) => row[x]))];
  let score = 0;
  for (const line of lines) {
    const text = line.map(Number).join("");
    for (const run of text.match(/0{5,}|1{5,}/g) ?? []) score += run.length - 2;
    score += 40 * (text.match(/(?=10111010000|00001011101)/g)?.length ?? 0);
  }
  let count = 0;
  for (let y = 0; y < size; y++) {
    for (let x = 0; x < size; x++) {
      count += dark[y][x];
      if (x && y && dark[y][x] === dark[y - 1][x] && dark[y][x] === dark[y][x - 1] && dark[y][x] === dark[y - 1][x - 1]) score += 3;
    }
  }
  return score + 10 * Math.floor(Math.abs((count * 20) / (size * size) - 10));
}

/** Rows of modules, true for dark. */
export function qrModules(text) {
  const bytes = [...new TextEncoder().encode(text)];
  const version = VERSIONS.findIndex(([total, check, blocks], i) => bytes.length + (i < 9 ? 2 : 3) <= total - check * blocks) + 1;
  if (!version) throw new Error("Too long for a QR code here");
  const data = codewords(bytes, version);
  const choices = MASKS.map((_, mask) => draw(version, data, mask));
  const scores = choices.map(penalty);
  return choices[scores.indexOf(Math.min(...scores))];
}

/** The code as round dots with rounded corner "eyes", in module units with a quiet border. */
export function qrArt(text, border = 3) {
  const modules = qrModules(text);
  const count = modules.length;
  const corners = [[0, 0], [count - 7, 0], [0, count - 7]];
  const inEye = (x, y) => corners.some(([cx, cy]) => x >= cx && x < cx + 7 && y >= cy && y < cy + 7);
  const dots = modules.flatMap((row, y) =>
    row.map((dark, x) => (dark && !inEye(x, y) ? `M${x + border + 0.03} ${y + border + 0.5}a.47 .47 0 1 0 .94 0a.47 .47 0 1 0-.94 0` : ""))
  );
  return { size: count + 2 * border, dots: dots.join(""), eyes: corners.map(([x, y]) => [x + border, y + border]) };
}
