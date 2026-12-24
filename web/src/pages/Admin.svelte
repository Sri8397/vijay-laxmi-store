<script>
  // The mill's own screen, in English.
  import OrderCard from "../components/OrderCard.svelte";
  import { api } from "../lib/api.js";
  import { t } from "../lib/i18n.svelte.js";
  import { loadProducts, rupees } from "../lib/shop.svelte.js";
  import { route, navigate } from "../lib/router.svelte.js";

  const FIELDS = [
    ["name", "Name"], ["name_hi", "Name (Hindi)"], ["price", "Price (₹)", "number"], ["weight", "Weight"],
    ["stock", "Stock", "number"], ["image", "Image URL"],
  ];
  const NEW = { category: "oil", name: "", name_hi: "", price: "", weight: "", stock: "", image: "", description: "", description_hi: "", active: true };
  const MOVE = { confirmed: "Confirm", out_for_delivery: "Send out", ready: "Ready for pickup", delivered: "Mark completed" };

  let tab = $state("orders");
  let products = $state([]);
  let orders = $state([]);
  let editing = $state(null);
  let error = $state("");
  // A scanned receipt opens /admin?order=1001: that order alone.
  const scanned = $derived(Number(new URLSearchParams(route.search).get("order")) || 0);
  const listed = $derived(scanned ? orders.filter((o) => o.number === scanned) : orders);

  async function load() {
    try {
      [products, orders] = await Promise.all([api("/admin/products"), api("/admin/orders")]);
    } catch (e) {
      error = e.message;
    }
  }
  load();

  async function change(action) {
    error = "";
    try {
      await action();
      await load();
      loadProducts();
      return true;
    } catch (e) {
      error = e.message;
      return false;
    }
  }

  const next = (order) =>
    ({
      pending: "confirmed",
      confirmed: order.method === "delivery" ? "out_for_delivery" : "ready",
      out_for_delivery: "delivered",
      ready: "delivered",
    })[order.status];

  const setStatus = (order, status) => {
    if (status === "cancelled" && !confirm(`Cancel order #${order.number}?`)) return;
    change(() => api(`/admin/orders/${order.id}`, { method: "PUT", body: { status } }));
  };

  async function save(event) {
    event.preventDefault();
    const { id, ...body } = editing;
    const ok = await change(() => api(id ? `/admin/products/${id}` : "/admin/products", { method: id ? "PUT" : "POST", body }));
    if (ok) editing = null;
  }

  const remove = (product) => {
    if (confirm(`Delete ${product.name}? This cannot be undone.`)) {
      change(() => api(`/admin/products/${product.id}`, { method: "DELETE" }));
    }
  };
</script>

<div class="wrap">
  <div class="head">
    <h1>Admin dashboard</h1>
    <div class="chips">
      <button type="button" aria-pressed={tab === "orders"} onclick={() => (tab = "orders")}>Orders ({orders.length})</button>
      <button type="button" aria-pressed={tab === "products"} onclick={() => (tab = "products")}>Products ({products.length})</button>
      <button type="button" onclick={load}>Refresh</button>
    </div>
  </div>
  {#if error}<p class="form-error" role="alert">{error}</p>{/if}

  {#if tab === "orders"}
    {#if scanned}
      <p class="card row"><span>Scanned receipt: order #{scanned}</span><button type="button" class="text-btn" onclick={() => navigate("/admin")}>Show all orders</button></p>
    {/if}
    {#if !listed.length}<p class="state">{scanned ? `No order #${scanned}.` : "No orders yet."}</p>{/if}
    {#each listed as order (order.id)}
      {#snippet actions()}
        <button type="button" class="btn btn-go btn-sm" onclick={() => setStatus(order, next(order))}>{MOVE[next(order)]}</button>
        <button type="button" class="btn btn-line btn-sm" onclick={() => setStatus(order, "cancelled")}>Cancel order</button>
      {/snippet}
      <OrderCard {order} contact actions={next(order) ? actions : undefined} />
    {/each}
  {:else}
    {#if editing}
      <form class="card admin-form" onsubmit={save}>
        <label class="field"><span>Category</span>
          <select bind:value={editing.category}><option value="oil">Oil</option><option value="flour">Flour</option><option value="spice">Spice</option></select>
        </label>
        {#each FIELDS as [key, label, type = "text"]}
          <label class="field"><span>{label}</span>
            <input {type} value={editing[key]} oninput={(e) => (editing[key] = e.currentTarget.value)} required={["name", "price", "weight", "stock"].includes(key)} />
          </label>
        {/each}
        <label class="field wide"><span>Description</span><textarea bind:value={editing.description} maxlength="600"></textarea></label>
        <label class="field wide"><span>Description (Hindi)</span><textarea bind:value={editing.description_hi} maxlength="600"></textarea></label>
        <label class="tick wide"><input type="checkbox" bind:checked={editing.active} /> Active (shown in the shop)</label>
        <div class="actions wide">
          <button class="btn btn-go">{t("save")}</button>
          <button type="button" class="btn btn-line" onclick={() => (editing = null)}>Cancel</button>
        </div>
      </form>
    {:else}
      <button type="button" class="btn btn-go" style="margin-bottom: 1.2rem" onclick={() => (editing = { ...NEW })}>+ Add product</button>
    {/if}
    {#each products as p (p.id)}
      <div class="card row">
        <div><b>{p.name}</b> <span class="note">{p.weight}</span></div>
        <span>{rupees(p.price)}</span>
        <span class="pill">Stock {p.stock}</span>
        <span class="pill">{p.active ? "Active" : "Hidden"}</span>
        <button type="button" class="btn btn-line btn-sm" onclick={() => { editing = { ...p }; window.scrollTo(0, 0); }}>Edit</button>
        <button type="button" class="text-btn" onclick={() => remove(p)}>Delete</button>
      </div>
    {/each}
  {/if}
</div>
