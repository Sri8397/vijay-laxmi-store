// The products, the signed-in customer and the cart.
import { api, onSignedOut } from "./api.js";
import { navigate } from "./router.svelte.js";

export const LOGO =
  "https://customer-assets-m6fa6gv7.emergentagent.net/job_vijya-groceries/artifacts/9qe1o27z_abc94c6a-1f3a-4b84-8052-a38f734c0a0e.png";
export const PHONE = "+91 80840 22071";
export const TEL = "tel:+918084022071";
export const rupees = (n) => `₹${n.toLocaleString("en-IN")}`;

export const catalog = $state({ products: [], categories: [], loaded: false, error: "" });
export const session = $state({ user: null, ready: false });
// An expired session shows as signed out, with a way to sign in again.
onSignedOut(() => (session.user = null));

/** The mill's login. It manages orders and products, and cannot order. */
export const isAdmin = () => session.user?.role === "admin";

export async function loadCategories() {
  catalog.categories = await api("/categories");
}

export async function loadProducts() {
  try {
    [catalog.products] = await Promise.all([api("/products"), loadCategories()]);
    catalog.error = "";
    catalog.loaded = true;
  } catch (e) {
    catalog.error = e.message;
  }
}

export async function loadSession() {
  try {
    session.user = (await api("/auth/me")).user;
  } catch {
    session.user = null;
  }
  session.ready = true;
}

/** The number last signed out here, so only the password has to be typed again. */
export function lastPhone() {
  try {
    const saved = localStorage.getItem("phone") ?? "";
    return /^\d{10}$/.test(saved) ? saved : "";
  } catch {
    return "";
  }
}

export function keepPhone(phone) {
  try {
    if (phone) localStorage.setItem("phone", phone);
    else localStorage.removeItem("phone");
  } catch {
    // Without storage, the number is just typed again.
  }
}

export async function signOut() {
  keepPhone(session.user?.phone);
  await api("/auth/logout", { method: "POST" }).catch(() => {});
  navigate("/", { replace: true });
  session.user = null;
}

const MAX_LINES = 30; // the server takes no more

function readCart() {
  try {
    // Anyone can edit what the browser keeps, so only whole, sensible lines are read back.
    const saved = JSON.parse(localStorage.getItem("cart"));
    const good = (l) => typeof l?.id === "string" && l.id.length <= 64 && Number.isInteger(l.qty) && l.qty > 0 && l.qty <= 99;
    const lines = Array.isArray(saved) ? saved.filter(good).map(({ id, qty }) => [id, { id, qty }]) : [];
    return [...new Map(lines).values()].slice(0, MAX_LINES);
  } catch {
    return [];
  }
}

export const cart = $state({ lines: readCart() });

function keep() {
  try {
    localStorage.setItem("cart", JSON.stringify(cart.lines));
  } catch {
    // The cart then lasts until the page is closed.
  }
}

/** Cart lines with their products; lines for products no longer sold drop out. */
export const cartItems = () =>
  cart.lines.flatMap((line) => {
    const product = catalog.products.find((p) => p.id === line.id);
    return product ? [{ ...line, product }] : [];
  });

export const cartCount = () => cart.lines.reduce((sum, l) => sum + l.qty, 0);
export const cartTotal = () => cartItems().reduce((sum, l) => sum + l.qty * l.product.price, 0);

export function setQty(id, qty, max = 99) {
  const next = Math.min(qty, max, 99);
  const index = cart.lines.findIndex((l) => l.id === id);
  if (next < 1) {
    if (index >= 0) cart.lines.splice(index, 1);
  } else if (index >= 0) cart.lines[index].qty = next;
  else if (cart.lines.length < MAX_LINES) cart.lines.push({ id, qty: next });
  keep();
}

export const addToCart = (product) =>
  setQty(product.id, (cart.lines.find((l) => l.id === product.id)?.qty || 0) + 1, product.stock);

export function clearCart() {
  cart.lines = [];
  keep();
}
