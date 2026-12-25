<script>
  import ItemReview from "../components/ItemReview.svelte";
  import Receipt from "../components/Receipt.svelte";
  import OrderList from "../components/OrderList.svelte";
  import OrderTabs from "../components/OrderTabs.svelte";
  import { orderList } from "../lib/order-list.svelte.js";
  import { route, link } from "../lib/router.svelte.js";
  import { t } from "../lib/i18n.svelte.js";
  import { api } from "../lib/api.js";
  import { loadProducts } from "../lib/shop.svelte.js";

  let orders = $state(null);
  let error = $state("");
  const query = $derived(new URLSearchParams(route.search));
  const placed = $derived(query.has("placed"));
  // ?order=1001 shows that one order, with its receipt.
  const shown = $derived(orders?.find((o) => String(o.number) === query.get("order")));

  // &view=image is the page the QR code opens: the receipt as a picture.
  const pictureOnly = $derived(query.get("view") === "image");

  const list = orderList(() => orders);

  const load = () => api("/orders").then((list) => (orders = list), (e) => (error = e.message));
  load();

  // Cancelling is asked twice, on the page itself.
  let asking = $state("");

  async function cancel(order) {
    asking = "";
    error = "";
    try {
      await api(`/orders/${order.id}/cancel`, { method: "POST" });
      loadProducts();
    } catch (e) {
      error = e.message;
    }
    load();
  }
</script>

<div class="wrap">
  {#if shown}<a class="text-btn back" href="/orders" use:link>‹ {t("myOrders")}</a>{/if}
  <div class="head">
    <h1>{t(shown ? "orderDetails" : "myOrders")}</h1>
    {#if !shown && orders?.length}
      <div class="chips"><OrderTabs {list} /></div>
    {/if}
  </div>
  {#if placed}<p class="card ok" role="status" style="margin-bottom: 1.5rem">✓ {t("placed")}</p>{/if}
  {#if error}<p class="form-error" role="alert">{error}</p>{/if}
  {#if !orders}
    {#if !error}<div class="state"><div class="loader"></div><p>{t("loading")}</p></div>{/if}
  {:else if shown}
    <Receipt order={shown} {pictureOnly}>
      {#if shown.status === "pending"}
        {#if asking === shown.id}
          <div class="card ask" role="alertdialog" aria-labelledby="ask-title">
            <p id="ask-title"><b>{t("cancelAsk")} #{shown.number}?</b></p>
            <p class="note">{t("cancelNote")}</p>
            <div class="actions">
              <button type="button" class="btn btn-danger" onclick={() => cancel(shown)}>{t("yesCancel")}</button>
              <button type="button" class="btn btn-line" onclick={() => (asking = "")}>{t("keepOrder")}</button>
            </div>
          </div>
        {:else}
          <button type="button" class="btn btn-line danger-text" onclick={() => (asking = shown.id)}>{t("cancelOrder")}</button>
        {/if}
      {/if}
    </Receipt>
    {#if shown.status === "delivered" && !pictureOnly}
      <div class="card form" style="margin-top: 1rem">
        {#each shown.items as item (`${shown.id}-${item.id}`)}<ItemReview {item} />{/each}
      </div>
    {/if}
  {:else if !orders.length}
    <div class="state">
      <p>{t("noOrders")}</p>
      <a class="btn btn-go" href="/shop" use:link>{t("startShopping")}</a>
    </div>
  {:else}
    <OrderList {list} href={(o) => `/orders?order=${o.number}`} />
  {/if}
</div>
