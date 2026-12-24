<script>
  import ItemReview from "../components/ItemReview.svelte";
  import Receipt from "../components/Receipt.svelte";
  import { route, link } from "../lib/router.svelte.js";
  import { t, lang, local } from "../lib/i18n.svelte.js";
  import { api } from "../lib/api.js";
  import { loadProducts, rupees } from "../lib/shop.svelte.js";

  let orders = $state(null);
  let error = $state("");
  const query = $derived(new URLSearchParams(route.search));
  const placed = $derived(query.has("placed"));
  // ?order=1001 shows that one order, with its receipt.
  const shown = $derived(orders?.find((o) => String(o.number) === query.get("order")));

  // &view=image is the page the QR code opens: the receipt as a picture.
  const pictureOnly = $derived(query.get("view") === "image");

  // One line for each order.  Those still on the way are kept apart from the rest.
  const PAGE = 10;
  const onTheWay = (o) => o.status !== "delivered" && o.status !== "cancelled";
  let picked = $state(null);
  let limit = $state(PAGE);
  const groups = $derived({ activeOrders: orders?.filter(onTheWay) ?? [], pastOrders: orders?.filter((o) => !onTheWay(o)) ?? [] });
  const tab = $derived(picked ?? (groups.activeOrders.length ? "activeOrders" : "pastOrders"));
  const day = (value) => {
    const options = { weekday: "short", day: "numeric", month: "short", timeZone: "Asia/Kolkata" };
    if (new Date(value).getFullYear() !== new Date().getFullYear()) options.year = "numeric";
    return new Date(value).toLocaleDateString(lang.hi ? "hi-IN" : "en-IN", options);
  };
  // The rows on screen under the date they were ordered; the server sends newest first.
  const dates = $derived.by(() => {
    const out = [];
    for (const order of groups[tab].slice(0, limit)) {
      const date = day(order.created);
      if (out.at(-1)?.date !== date) out.push({ date, orders: [] });
      out.at(-1).orders.push(order);
    }
    return out;
  });
  const summary = ({ items: [first, ...rest] }) =>
    `${local(first, "name")} × ${first.qty}${rest.length ? ` +${rest.length} ${t("more")}` : ""}`;

  function show(name) {
    picked = name;
    limit = PAGE;
  }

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
  <div class="head">
    <h1>{t(shown ? "orderDetails" : "myOrders")}</h1>
    {#if shown}<a class="text-btn" href="/orders" use:link>‹ {t("myOrders")}</a>{/if}
    {#if !shown && orders?.length}
      <div class="chips">
        {#each Object.keys(groups) as name}
          <button type="button" aria-pressed={tab === name} onclick={() => show(name)}>{t(name)} ({groups[name].length})</button>
        {/each}
      </div>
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
  {:else if !groups[tab].length}
    <div class="state"><p>{t("noneHere")}</p></div>
  {:else}
    {#each dates as { date, orders: list } (date)}
      <h2 class="order-date">{date}</h2>
      <ul class="order-list rise">
        {#each list as order (order.id)}
          <li>
            <a class="order-row" href="/orders?order={order.number}" use:link>
              <span class="order-info">
                <span><b>#{order.number}</b> <span class="pill">{t(order.status)}</span></span>
                <span class="note">{t(order.method)} · {summary(order)}</span>
              </span>
              <b>{rupees(order.total)}</b>
              <span class="note" aria-hidden="true">›</span>
            </a>
          </li>
        {/each}
      </ul>
    {/each}
    {#if groups[tab].length > limit}
      <div class="state-line"><button type="button" class="btn btn-line" onclick={() => (limit += PAGE)}>{t("showMore")}</button></div>
    {/if}
  {/if}
</div>
