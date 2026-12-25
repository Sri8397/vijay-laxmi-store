<script>
  // The mill's own screen, in English.
  import OrderCard from "../components/OrderCard.svelte";
  import AdminProducts from "../components/AdminProducts.svelte";
  import AdminCustomers from "../components/AdminCustomers.svelte";
  import RefreshButton from "../components/RefreshButton.svelte";
  import OrderList from "../components/OrderList.svelte";
  import OrderTabs from "../components/OrderTabs.svelte";
  import { orderList } from "../lib/order-list.svelte.js";
  import { api } from "../lib/api.js";
  import { t } from "../lib/i18n.svelte.js";
  import { loadProducts } from "../lib/shop.svelte.js";
  import { route, link } from "../lib/router.svelte.js";

  const MOVE = { confirmed: "Confirm", out_for_delivery: "Send out", ready: "Ready for pickup", delivered: "Mark completed" };

  // Orders, products and customers are separate pages; /admin itself is the orders one.
  const tab = $derived({ "/admin/products": "products", "/admin/customers": "customers" }[route.path] ?? "orders");
  let customers = $state(null);
  let products = $state(null);
  let orders = $state(null);
  let error = $state("");
  // ?order=1001 is that order's own page. A scanned receipt opens it too.
  const wanted = $derived(new URLSearchParams(route.search).get("order"));
  const shown = $derived(orders?.find((o) => String(o.number) === wanted));
  const list = orderList(() => orders);
  // Cancelling is asked twice, on the page itself.
  let asking = $state("");

  let updated = $state(null);

  async function load() {
    try {
      [products, orders, customers] = await Promise.all([api("/admin/products"), api("/admin/orders"), api("/admin/customers")]);
      updated = new Date();
      error = "";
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
    asking = "";
    change(() => api(`/admin/orders/${order.id}`, { method: "PUT", body: { status } }));
  };

</script>

<div class="wrap">
  {#if tab === "products"}
  <AdminProducts {products} {change} reload={load} {updated} {error} />
  {:else if tab === "customers"}
  <AdminCustomers {customers} {change} reload={load} {updated} {error} />
  {:else}
  {#if wanted}<a class="text-btn back" href="/admin/orders" use:link>‹ Orders</a>{/if}
  <div class="head">
    <h1>{wanted ? "Order details" : "Orders"}</h1>
    <div class="head-tools">
      {#if !wanted && orders?.length}<div class="chips"><OrderTabs {list} /></div>{/if}
      <RefreshButton reload={load} {updated} />
    </div>
  </div>
  {#if error}<p class="form-error" role="alert">{error}</p>{/if}

  {#if !orders}
    {#if !error}<div class="state"><div class="loader"></div></div>{/if}
  {:else if shown}
    {#snippet actions()}
      {#if asking === shown.id}
        <div class="ask" role="alertdialog" aria-labelledby="ask-title">
          <p id="ask-title"><b>{t("cancelAsk")} #{shown.number}?</b></p>
          <p class="note">{t("cancelNote")}</p>
          <div class="actions">
            <button type="button" class="btn btn-danger" onclick={() => setStatus(shown, "cancelled")}>{t("yesCancel")}</button>
            <button type="button" class="btn btn-line" onclick={() => (asking = "")}>{t("keepOrder")}</button>
          </div>
        </div>
      {:else}
        <button type="button" class="btn btn-go btn-sm" onclick={() => setStatus(shown, next(shown))}>{MOVE[next(shown)]}</button>
        <button type="button" class="btn btn-line btn-sm danger-text" onclick={() => (asking = shown.id)}>Cancel order</button>
      {/if}
    {/snippet}
    <OrderCard order={shown} contact actions={next(shown) ? actions : undefined} />
  {:else if wanted}
    <p class="state">No order #{wanted}.</p>
  {:else if !orders.length}
    <p class="state">No orders yet.</p>
  {:else}
    <OrderList {list} named href={(o) => `/admin/orders?order=${o.number}`} />
  {/if}
  {/if}
</div>
