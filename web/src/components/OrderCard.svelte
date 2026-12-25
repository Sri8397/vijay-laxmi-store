<script>
  import { showAddress } from "../lib/address.js";
  import { t, lang, local } from "../lib/i18n.svelte.js";
  import { rupees } from "../lib/shop.svelte.js";
  import { chargeRows } from "../lib/charges.js";
  let { order, contact = false, actions } = $props();

  const steps = $derived(["pending", "confirmed", order.method === "delivery" ? "out_for_delivery" : "ready", "delivered"]);
  const reached = $derived(steps.indexOf(order.status));
  const day = (value) =>
    new Date(value).toLocaleDateString(lang.hi ? "hi-IN" : "en-IN", { day: "numeric", month: "short", timeZone: "Asia/Kolkata" });
</script>

<article class="ticket">
  <div class="ticket-top">
    <h3>{t("order")} #{order.number}</h3>
    <span class="pill">{t(order.status)}</span>
  </div>
  {#if order.status !== "cancelled"}
    <div class="track">
      {#each steps as step, i}<span class:on={i <= reached}>{t(step)}</span>{/each}
    </div>
  {/if}
  <div class="ticket-body">
    {#each order.items as item}
      <p class="sum"><span>{local(item, "name")}, {item.weight} × {item.qty}</span><span>{rupees(item.price * item.qty)}</span></p>
    {/each}
    {#each chargeRows(order, t, rupees) as [label, amount]}
      <p class="sum"><span>{label}</span><span>{amount}</span></p>
    {/each}
    <p class="sum sum-total"><span>{t("total")}</span><span>{rupees(order.total)}</span></p>
    <p class="note">
      {day(order.created)} · {t(order.method)}
      {#if order.deliveryDate} · {t("deliveryOn")} {day(order.deliveryDate)}, 7–8 PM{/if}
    </p>
    {#if contact}
      <h4 class="buyer-title">{t("customerDetails")}</h4>
      <dl class="buyer">
        <dt>{t("name")}</dt><dd><b>{order.name}</b></dd>
        <dt>{t("phone")}</dt><dd><a href="tel:{order.phone}">{order.phone}</a></dd>
        {#if order.address}<dt>{t("address")}</dt><dd>{showAddress(order.address)}</dd>{/if}
      </dl>
      {#if order.notes}<p class="note">{order.notes}</p>{/if}
    {/if}
  </div>
  {#if actions}<div class="ticket-stub">{@render actions()}</div>{/if}
</article>
