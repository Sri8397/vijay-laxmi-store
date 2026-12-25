// The receipt drawn as a picture, to keep in the phone's gallery or send on.
import { drawReceipt } from "./receipt-draw.js";

const FONT = '"Anek Latin Variable", "Anek Devanagari Variable", system-ui, sans-serif';

/** `spec` is what drawReceipt takes. Resolves to a PNG. */
export async function receiptImage(spec) {
  await document.fonts.ready;
  const canvas = document.createElement("canvas");
  drawReceipt(canvas, spec, { Path2D, family: FONT });
  return new Promise((done, fail) => canvas.toBlob((blob) => (blob ? done(blob) : fail(new Error("No image"))), "image/png"));
}

export function download(blob, name) {
  const link = document.createElement("a");
  link.href = URL.createObjectURL(blob);
  link.download = name;
  link.click();
  setTimeout(() => URL.revokeObjectURL(link.href), 10000);
}
