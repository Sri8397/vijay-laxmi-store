<script>
  // One line for each order. `named` adds whose order it is, for the mill.
  import { link } from "../lib/router.svelte.js";
  import { t, local } from "../lib/i18n.svelte.js";
  import { rupees } from "../lib/shop.svelte.js";

  let { list, href, named = false } = $props();

  const summary = ({ items: [first, ...rest] }) =>
    `${local(first, "name")} × ${first.qty}${rest.length ? ` +${rest.length} ${t("more")}` : ""}`;
</script>

{#if !list.dates.length}
  <div class="state"><p>{t("noneHere")}</p></div>
{/if}
{#each list.dates as { date, orders } (date)}
  <h2 class="order-date">{date}</h2>
  <ul class="order-list rise">
    {#each orders as order (order.id)}
      <li>
        <a class="order-row" href={href(order)} use:link>
          <span class="order-info">
            <span><b>#{order.number}</b> <span class="pill">{t(order.status)}</span></span>
            <span class="note">{named ? `${order.name} · ` : ""}{t(order.method)} · {summary(order)}</span>
          </span>
          <b>{rupees(order.total)}</b>
          <span class="note" aria-hidden="true">›</span>
        </a>
      </li>
    {/each}
  </ul>
{/each}
{#if list.hasMore}
  <div class="state-line"><button type="button" class="btn btn-line" onclick={list.more}>{t("showMore")}</button></div>
{/if}
