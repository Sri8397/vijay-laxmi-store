<script>
  import { link, navigate } from "../lib/router.svelte.js";
  import { t, local } from "../lib/i18n.svelte.js";
  import { api } from "../lib/api.js";
  import mill from "../../../lib/mill.json";
  import { charges, chargeRows } from "../lib/charges.js";
  import { parseAddress, joinAddress, showAddress } from "../lib/address.js";
  import { nameRules, phoneRules } from "../lib/rules.js";
  import AddressFields from "../components/AddressFields.svelte";
  import { session, catalog, cart, cartItems, cartTotal, clearCart, loadProducts, rupees } from "../lib/shop.svelte.js";

  let form = $state({
    method: "delivery",
    name: session.user.name,
    phone: session.user.phone,
    notes: "",
  });
  let address = $state(parseAddress(session.user.address));
  let location = $state(null);
  const metres = $derived.by(() => {
    if (!location) return 0;
    const degree = 111320;
    const east = (location.lng - mill.lng) * degree * Math.cos((mill.lat * Math.PI) / 180);
    return Math.hypot((location.lat - mill.lat) * degree, east);
  });
  const rough = $derived(location?.accuracy > mill.maxErrorMetres);
  const inRange = $derived(Boolean(location) && !rough && metres <= mill.rangeMetres);

  let error = $state("");
  let busy = $state(false);
  const items = $derived(cartItems());
  const sum = $derived(charges(mill, cartTotal(), form.method));

  const STEPS = ["stepDetails", "payment", "stepConfirm"];
  const NEXT = ["continuePay", "reviewOrder", "place"];
  let step = $state(1);
  const payment = $derived(form.method === "delivery" ? t("cod") : t("codPickup"));

  function go(to) {
    step = to;
    error = "";
    scrollTo(0, 0);
  }

  async function submit(event) {
    event.preventDefault();
    error = "";
    // The browser has checked the fields of step 1; the location is ours to check.
    if (form.method === "delivery" && !inRange) return (error = t("locationNeeded"));
    if (step < STEPS.length) return go(step + 1);
    busy = true;
    try {
      const order = await api("/orders", { method: "POST", body: { ...form, address: joinAddress(address), location, items: cart.lines } });
      clearCart();
      loadProducts(); // stock has changed
      navigate(`/orders?order=${order.number}&placed=1`);
    } catch (e) {
      error = e.message;
      loadProducts();
    }
    busy = false;
  }
</script>

<div class="wrap">
  <div class="head">
    <h1>{t("checkoutTitle")}</h1>
    {#if items.length}
      <ol class="steps">
        {#each STEPS as name, i}
          <li>
            <button type="button" disabled={i + 1 >= step} aria-current={i + 1 === step ? "step" : undefined} onclick={() => go(i + 1)}>
              <b>{i + 1 < step ? "✓" : i + 1}</b>{t(name)}
            </button>
          </li>
        {/each}
      </ol>
    {/if}
  </div>
  {#if !catalog.loaded}
    <div class="state"><div class="loader"></div><p>{t("loading")}</p></div>
  {:else if !items.length}
    <div class="state">
      <p>{t("cartEmpty")}</p>
      <a class="btn btn-go" href="/shop" use:link>{t("startShopping")}</a>
    </div>
  {:else}
    <form class="split" onsubmit={submit}>
      <div class="form">
        {#if step === 1}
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
          <label class="field"><span>{t("name")}</span><input bind:value={form.name} {...nameRules()} required autocomplete="name" /></label>
          <label class="field"><span>{t("phone")}</span><input type="tel" bind:value={form.phone} {...phoneRules()} required autocomplete="tel" /></label>
          {#if form.method === "delivery"}
            <AddressFields bind:parts={address} required onposition={(position) => (location = position)}>
              {#snippet status()}
                <p role="status" class={inRange ? "ok" : location ? "form-error" : "note"}>
                  {#if rough}
                    {t("locationRough")}
                  {:else if location}
                    {inRange ? "✓ " : ""}{(metres / 1000).toFixed(1)} {t(inRange ? "inRange" : "outOfRange")}
                  {:else}
                    {t("locationWhy")}
                  {/if}
                </p>
              {/snippet}
            </AddressFields>
          {/if}
          <label class="field"><span>{t("notes")}</span><textarea bind:value={form.notes} maxlength="300"></textarea><small class="count">{form.notes.length} / 300</small></label>
        {:else if step === 2}
          <fieldset class="options">
            <legend>{t("payment")}</legend>
            <label class="option">
              <input type="radio" name="payment" checked />
              <b>{payment}</b>
            </label>
            <label class="option">
              <input type="radio" name="payment" disabled />
              <b>{t("payOnline")}</b>
              <span class="note">{t("comingSoon")}</span>
            </label>
          </fieldset>
        {:else}
          <section class="card">
            <div class="sum"><h3>{t(form.method)}</h3><button type="button" class="text-btn" onclick={() => go(1)}>{t("edit")}</button></div>
            <p>{form.name} · {form.phone}</p>
            <p>{form.method === "delivery" ? showAddress(joinAddress(address)) : t("pickupText")}</p>
            {#if form.notes}<p class="note">{form.notes}</p>{/if}
          </section>
          <section class="card">
            <div class="sum"><h3>{t("payment")}</h3><button type="button" class="text-btn" onclick={() => go(2)}>{t("edit")}</button></div>
            <p>{payment}</p>
          </section>
        {/if}
      </div>
      <aside class="card">
        {#each items as { id, qty, product } (id)}
          <p class="sum"><span>{local(product, "name")}, {product.weight} × {qty}</span><span>{rupees(product.price * qty)}</span></p>
        {/each}
        {#each chargeRows(sum, t, rupees) as [label, amount]}
          <p class="sum"><span>{label}</span><span>{amount}</span></p>
        {/each}
        <p class="sum sum-total"><span>{t("total")}</span><span>{rupees(sum.total)}</span></p>
        {#if error}<p class="form-error" role="alert">{error}</p>{/if}
        <!-- A double click must not run on into the next step. -->
        <button class="btn btn-go" style="width: 100%; margin-top: 1rem" disabled={busy} onclick={(e) => e.detail > 1 && e.preventDefault()}>{t(NEXT[step - 1])}</button>
        {#if step > 1}
          <button type="button" class="btn btn-line" style="width: 100%; margin-top: 0.6rem" onclick={() => go(step - 1)}>{t("prevStep")}</button>
        {/if}
      </aside>
    </form>
  {/if}
</div>
