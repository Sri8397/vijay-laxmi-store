// What the forms ask for, so the browser can say what is wrong before sending.
// The server checks all of it again (lib/auth.js, lib/catalog.js, lib/orders.js).
import { t } from "./i18n.svelte.js";

/** Stops a character that can never be right from being typed or pasted. */
const refuse = (bad) => (event) => {
  if (event.data && bad.test(event.data)) event.preventDefault();
};
export const digitsOnly = { onbeforeinput: refuse(/\D/) };

// The same checks the server makes, so a box says what is wrong before anything is sent.
export const WORDS = ".*\\p{L}.*\\p{L}.*";
export const HINDI_WORDS = ".*\\p{L}.*";
export const SIZE = "(?!\\s*[\\-−]).*(?![0०])\\p{Nd}.*";
export const PIN = "[1-9][0-9]{5}";
export const ADDRESS = ".*[\\p{L}\\p{N}].*";
export const NUTRIENT = "(?=.*\\p{L})[^:]*";
export const AMOUNT = "(?!\\s*[\\-−])(?=.*[\\p{L}\\p{N}]).*";

/** A textarea that takes so many lines and no more. */
export function maxLines(box, most) {
  const check = () => {
    const lines = box.value.split("\n").filter((line) => line.trim()).length;
    box.setCustomValidity(lines > most ? `${most} lines at most.` : "");
  };
  box.addEventListener("input", check);
  return { destroy: () => box.removeEventListener("input", check) };
}

export const nameRules = () => ({
  pattern: "\\s*(?=(?:.*\\p{L}){2})\\p{L}[\\p{L}\\p{M}\\u200C\\u200D .'’\\(\\)\\-]*",
  minlength: 2,
  maxlength: 80,
  title: t("nameRule"),
});

export const phoneRules = () => ({
  pattern: "\\s*(\\+91[ \\-]?|0)?[6-9]([ \\-]?[0-9]){9}\\s*",
  maxlength: 20,
  inputmode: "tel",
  onbeforeinput: refuse(/[^\d+ \-]/),
  title: t("phoneRule"),
});
