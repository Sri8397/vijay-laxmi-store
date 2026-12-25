<script>
  import Shot from "../components/Shot.svelte";
  import { link } from "../lib/router.svelte.js";
  import { t, local } from "../lib/i18n.svelte.js";
  import { catalog, cartItems, cartTotal, setQty, rupees } from "../lib/shop.svelte.js";
  import mill from "../../../lib/mill.json";
  import { charges, chargeRows, nudge } from "../lib/charges.js";

  const items = $derived(cartItems());
  // Shown as a delivery, which is what checkout starts with.
  const sum = $derived(charges(mill, cartTotal(), "delivery"));
  const more = $derived(nudge(mill, cartTotal(), "delivery"));
</script>

<div class="wrap">
  <div class="head"><h1>{t("cartTitle")}</h1></div>
  {#if !catalog.loaded}
    <div class="state"><div class="loader"></div><p>{catalog.error || t("loading")}</p></div>
  {:else if !items.length}
    <div class="state">
      <p>{t("cartEmpty")}</p>
      <a class="btn btn-go" href="/shop" use:link>{t("startShopping")}</a>
    </div>
  {:else}
    <div class="split">
      <ul>
        {#each items as { id, qty, product } (id)}
          <li class="card line-item">
            <Shot src={product.image} category={product.category} alt="" />
            <div>
              <h3>{local(product, "name")}</h3>
              <p class="note">{product.weight} · {rupees(product.price)}</p>
              <button type="button" class="text-btn" onclick={() => setQty(id, 0)}>{t("remove")}</button>
            </div>
            <div class="stepper" role="group" aria-label="{t('qty')}: {product.name}">
              <button type="button" aria-label="−1" onclick={() => setQty(id, qty - 1)}>−</button>
              <span>{qty}</span>
              <button type="button" aria-label="+1" disabled={qty >= Math.min(product.stock, 99)} onclick={() => setQty(id, qty + 1)}>+</button>
            </div>
            <strong class="price">{rupees(product.price * qty)}</strong>
          </li>
        {/each}
      </ul>
      <aside class="card">
        <p class="sum"><span>{t("subtotal")}</span><span>{rupees(cartTotal())}</span></p>
        {#each chargeRows(sum, t, rupees) as [label, amount]}
          <p class="sum"><span>{label}</span><span>{amount}</span></p>
        {/each}
        <p class="sum sum-total"><span>{t("total")}</span><span>{rupees(sum.total)}</span></p>
        {#if more}<p class="nudge">{t(more[0]).replace("{x}", rupees(more[1]))}</p>{/if}
        <p class="note">{t("cartNote")}</p>
        <a class="btn btn-go" style="width: 100%; margin-top: 1rem" href="/checkout" use:link>{t("checkout")}</a>
      </aside>
    </div>
  {/if}
</div>
