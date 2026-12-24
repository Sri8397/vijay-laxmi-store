// The receipt drawn as a picture, to keep in the phone's gallery or send on.
const WIDTH = 720;
const EDGE = 48;
const INK = "#221b16";
const MUTED = "#6e655e";
const FONT = '"Anek Latin Variable", "Anek Devanagari Variable", system-ui, sans-serif';

/**
 * `code` comes from qrArt; `facts` are [label, value] pairs, `items` and `total` [name, amount].
 * Resolves to a PNG.
 */
export async function receiptImage({ title, subtitle, code, heading, facts, items, total }) {
  await document.fonts.ready;
  const canvas = document.createElement("canvas");
  const c = canvas.getContext("2d");
  const font = (size, weight = 400) => `${weight} ${size}px ${FONT}`;

  /** Breaks text into lines no wider than `width` in the current font. */
  const wrap = (text, width) => {
    const lines = [""];
    for (const word of text.split(" ")) {
      const joined = lines.at(-1) ? `${lines.at(-1)} ${word}` : word;
      if (c.measureText(joined).width <= width || !lines.at(-1)) lines[lines.length - 1] = joined;
      else lines.push(word);
    }
    return lines;
  };
  const write = (text, x, y, { size = 28, weight = 400, colour = INK, align = "left" } = {}) => {
    c.font = font(size, weight);
    c.fillStyle = colour;
    c.textAlign = align;
    c.fillText(text, x, y);
  };
  const rule = (y) => {
    c.fillStyle = "#e7e3dd";
    c.fillRect(EDGE, y, WIDTH - 2 * EDGE, 2);
  };

  // Laid out once to find the height, then again on a canvas of that size.
  const draw = () => {
    c.fillStyle = "#fff";
    c.fillRect(0, 0, WIDTH, canvas.height);
    c.fillStyle = "#f2b705";
    c.fillRect(0, 0, WIDTH, 150);
    write(title, WIDTH / 2, 68, { size: 36, weight: 700, align: "center" });
    write(subtitle, WIDTH / 2, 112, { align: "center" });
    let y = 190;

    if (code) {
      const side = 360;
      c.save();
      c.translate((WIDTH - side) / 2, y);
      c.scale(side / code.size, side / code.size);
      c.fillStyle = c.strokeStyle = INK;
      c.fill(new Path2D(code.dots));
      for (const [ex, ey] of code.eyes) {
        c.beginPath();
        c.roundRect(ex + 0.5, ey + 0.5, 6, 6, 2);
        c.lineWidth = 1;
        c.stroke();
        c.beginPath();
        c.roundRect(ex + 2, ey + 2, 3, 3, 1);
        c.fill();
      }
      c.restore();
      y += side + 20;
    }
    write(heading, WIDTH / 2, y + 30, { size: 44, weight: 700, align: "center" });
    y += 70;
    rule(y);
    y += 50;

    for (const [label, value] of facts) {
      write(label, EDGE, y, { colour: MUTED });
      c.font = font(28);
      for (const line of wrap(value, WIDTH - 2 * EDGE - 180)) {
        write(line, WIDTH - EDGE, y, { align: "right" });
        y += 38;
      }
      y += 12;
    }
    rule(y - 16);
    y += 30;
    for (const [name, amount] of items) {
      c.font = font(28);
      const lines = wrap(name, WIDTH - 2 * EDGE - 160);
      write(amount, WIDTH - EDGE, y, { align: "right" });
      for (const line of lines) {
        write(line, EDGE, y);
        y += 40;
      }
    }
    rule(y - 16);
    y += 36;
    write(total[0], EDGE, y, { size: 34, weight: 700 });
    write(total[1], WIDTH - EDGE, y, { size: 34, weight: 700, align: "right" });
    return y + 44;
  };

  canvas.width = WIDTH;
  canvas.height = 10;
  canvas.height = draw();
  draw();
  return new Promise((done, fail) => canvas.toBlob((blob) => (blob ? done(blob) : fail(new Error("No image"))), "image/png"));
}

export function download(blob, name) {
  const link = document.createElement("a");
  link.href = URL.createObjectURL(blob);
  link.download = name;
  link.click();
  setTimeout(() => URL.revokeObjectURL(link.href), 10000);
}
