// What the forms ask for, so the browser can say what is wrong before sending.
// The server checks all of it again (lib/auth.js, lib/catalog.js, lib/orders.js).
import { t } from "./i18n.svelte.js";

export const nameRules = () => ({
  pattern: "\\s*\\p{L}[\\p{L}\\p{M}\\u200C\\u200D .'’\\(\\)\\-]*",
  minlength: 2,
  maxlength: 80,
  title: t("nameRule"),
});

export const phoneRules = () => ({
  pattern: "\\s*(\\+91[ \\-]?|0)?[6-9]([ \\-]?[0-9]){9}\\s*",
  maxlength: 20,
  inputmode: "tel",
  title: t("phoneRule"),
});
