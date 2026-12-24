<script>
  import OrderCard from "../components/OrderCard.svelte";
  import ItemReview from "../components/ItemReview.svelte";
  import { route, link } from "../lib/router.svelte.js";
  import { t } from "../lib/i18n.svelte.js";
  import { api } from "../lib/api.js";
  import { loadProducts } from "../lib/shop.svelte.js";

  let orders = $state(null);
  let error = $state("");
  const placed = new URLSearchParams(route.search).has("placed");

  const load = () => api("/orders").then((list) => (orders = list), (e) => (error = e.message));
  load();

  async function cancel(order) {
    if (!confirm(`${t("cancelOrder")} #${order.number}?`)) return;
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

<div class="wrap" style="max-width: 46rem">
  <div class="head"><h1>{t("myOrders")}</h1></div>
  {#if placed}<p class="card ok" role="status" style="margin-bottom: 1.5rem">✓ {t("placed")}</p>{/if}
  {#if error}<p class="form-error" role="alert">{error}</p>{/if}
  {#if !orders}
    {#if !error}<div class="state"><div class="loader"></div><p>{t("loading")}</p></div>{/if}
  {:else if !orders.length}
    <div class="state">
      <p>{t("noOrders")}</p>
      <a class="btn btn-go" href="/shop" use:link>{t("startShopping")}</a>
    </div>
  {:else}
    {#each orders as order, i (order.id)}
      <div class="rise" style="--i: {Math.min(i, 6)}">
        {#snippet actions()}
          <button type="button" class="btn btn-line btn-sm" onclick={() => cancel(order)}>{t("cancelOrder")}</button>
        {/snippet}
        {#snippet rate()}
          {#each order.items as item (item.id)}<ItemReview {item} />{/each}
        {/snippet}
        <OrderCard {order} actions={order.status === "pending" ? actions : order.status === "delivered" ? rate : undefined} />
      </div>
    {/each}
  {/if}
</div>
