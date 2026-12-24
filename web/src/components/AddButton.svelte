<script>
  import { tick } from "svelte";
  import { t, local } from "../lib/i18n.svelte.js";
  import { cart, addToCart, setQty, isAdmin } from "../lib/shop.svelte.js";
  let { product } = $props();
  let plus = $state();

  const qty = $derived(cart.lines.find((l) => l.id === product.id)?.qty || 0);
  const max = $derived(Math.min(product.stock, 99));

  // The pressed button is replaced by the stepper, so keep the keyboard on it.
  async function add() {
    addToCart(product);
    await tick();
    plus?.focus({ preventScroll: true });
  }
</script>

{#if isAdmin()}
  <!-- The admin does not order. -->
{:else if qty && product.stock}
  <div class="stepper fill" role="group" aria-label="{t('qty')}: {local(product, 'name')}">
    <button type="button" aria-label="−1" onclick={() => setQty(product.id, qty - 1, product.stock)}>−</button>
    <span aria-live="polite">{#key qty}<span class="flip">{qty}</span>{/key}</span>
    <button type="button" aria-label="+1" bind:this={plus} disabled={qty >= max} onclick={add}>+</button>
  </div>
{:else}
  <button type="button" class="btn btn-go btn-sm" disabled={!product.stock} onclick={add}>
    {product.stock ? t("addToCart") : t("outOfStock")}
  </button>
{/if}
