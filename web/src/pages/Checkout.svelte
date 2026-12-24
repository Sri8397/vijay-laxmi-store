<script>
  import { link, navigate } from "../lib/router.svelte.js";
  import { t, local } from "../lib/i18n.svelte.js";
  import { api } from "../lib/api.js";
  import { session, catalog, cart, cartItems, cartTotal, clearCart, loadProducts, rupees } from "../lib/shop.svelte.js";

  let form = $state({
    method: "delivery",
    name: session.user.name,
    phone: session.user.phone,
    address: session.user.address,
    notes: "",
    within2km: false,
  });
  let error = $state("");
  let busy = $state(false);
  const items = $derived(cartItems());

  async function place(event) {
    event.preventDefault();
    error = "";
    busy = true;
    try {
      await api("/orders", { method: "POST", body: { ...form, items: cart.lines } });
      clearCart();
      loadProducts(); // stock has changed
      navigate("/orders?placed=1");
    } catch (e) {
      error = e.message;
      loadProducts();
    }
    busy = false;
  }
</script>

<div class="wrap">
  <div class="head"><h1>{t("checkoutTitle")}</h1></div>
  {#if !catalog.loaded}
    <div class="state"><div class="loader"></div><p>{t("loading")}</p></div>
  {:else if !items.length}
    <div class="state">
      <p>{t("cartEmpty")}</p>
      <a class="btn btn-go" href="/shop" use:link>{t("startShopping")}</a>
    </div>
  {:else}
    <form class="split" onsubmit={place}>
      <div class="form">
        <fieldset class="options">
          <legend>{t("method")}</legend>
          {#each ["delivery", "pickup"] as m}
            <label class="option">
              <input type="radio" name="method" value={m} bind:group={form.method} />
              <b>{t(m)}</b>
              <span class="note">{t(`${m}Text`)}</span>
            </label>
          {/each}
        </fieldset>
        <label class="field"><span>{t("name")}</span><input bind:value={form.name} required maxlength="80" autocomplete="name" /></label>
        <label class="field"><span>{t("phone")}</span><input type="tel" bind:value={form.phone} required maxlength="20" autocomplete="tel" /></label>
        {#if form.method === "delivery"}
          <label class="field"><span>{t("address")}</span><textarea bind:value={form.address} required maxlength="300" autocomplete="street-address"></textarea></label>
          <label class="tick"><input type="checkbox" bind:checked={form.within2km} required /> {t("within")}</label>
        {/if}
        <label class="field"><span>{t("notes")}</span><textarea bind:value={form.notes} maxlength="300"></textarea></label>
      </div>
      <aside class="card">
        {#each items as { id, qty, product } (id)}
          <p class="sum"><span>{local(product, "name")}, {product.weight} × {qty}</span><span>{rupees(product.price * qty)}</span></p>
        {/each}
        <p class="sum sum-total"><span>{t("total")}</span><span>{rupees(cartTotal())}</span></p>
        <p class="note">{t("payment")}: {form.method === "delivery" ? t("cod") : t("codPickup")}</p>
        {#if error}<p class="form-error" role="alert">{error}</p>{/if}
        <button class="btn btn-go" style="width: 100%; margin-top: 1rem" disabled={busy}>{t("place")}</button>
      </aside>
    </form>
  {/if}
</div>
