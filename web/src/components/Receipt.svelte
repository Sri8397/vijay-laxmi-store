<script>
  // One order: the code the mill scans on the left, everything about it on the right.
  import { t, lang, local } from "../lib/i18n.svelte.js";
  import { rupees, LOGO } from "../lib/shop.svelte.js";
  import { chargeRows } from "../lib/charges.js";
  import { showAddress } from "../lib/address.js";
  import { qrArt } from "../lib/qr.js";
  import { receiptImage, download } from "../lib/receipt-image.js";

  // `children` are more buttons for the row underneath. `pictureOnly` shows just the saved image.
  let { order, pictureOnly = false, children } = $props();

  const MAP = "https://www.google.com/maps/search/?api=1&query=Vijay+Laxmi+Oil+and+Flour+Mill+New+Market+Patratu+829119";
  const code = $derived(qrArt(`${location.origin}/admin?order=${order.number}`));
  const delivery = $derived(order.method === "delivery");
  const cancelled = $derived(order.status === "cancelled");
  const steps = $derived(["pending", "confirmed", delivery ? "out_for_delivery" : "ready", "delivered"]);
  const day = (value) =>
    new Date(value).toLocaleDateString(lang.hi ? "hi-IN" : "en-IN", { weekday: "short", day: "numeric", month: "short", timeZone: "Asia/Kolkata" });

  const subtitle = $derived(`${t(order.method)} · ${day(order.created)}`);
  const facts = $derived([
    ...(cancelled ? [] : [[t("when"), delivery ? `${day(order.deliveryDate)}, 7–8 PM` : t("hours")]]),
    [t("where"), delivery ? showAddress(order.address) : t("atMill")],
    [t("customer"), `${order.name} · ${order.phone}`],
    [t("payment"), delivery ? t("cod") : t("codPickup")],
  ]);
  // The fee and discount are listed with the items, so the saved picture has them too.
  const items = $derived([
    ...order.items.map((item) => [`${local(item, "name")}, ${item.weight} × ${item.qty}`, rupees(item.price * item.qty)]),
    ...chargeRows(order, t, rupees),
  ]);
  const total = $derived([t(order.status === "delivered" || cancelled ? "total" : "toPay"), rupees(order.total)]);

  let failed = $state(false);

  const picture = () =>
    receiptImage({ title: "Vijay Laxmi Oil & Flour Mill", subtitle, code: cancelled ? null : code, heading: `${t("order")} #${order.number}`, facts, items, total });

  async function save() {
    failed = false;
    try {
      download(await picture(), `vijay-laxmi-order-${order.number}.png`);
    } catch {
      failed = true;
    }
  }

  let shownImage = $state("");
  $effect(() => {
    if (!pictureOnly) return;
    let url = "";
    let gone = false;
    picture().then(
      (blob) => {
        if (!gone) shownImage = url = URL.createObjectURL(blob);
      },
      () => (failed = true)
    );
    return () => {
      gone = true;
      URL.revokeObjectURL(url);
    };
  });
</script>

{#if pictureOnly}
  {#if shownImage}
    <img class="receipt-picture" src={shownImage} alt="{t('order')} #{order.number}" />
  {:else if !failed}
    <div class="state"><div class="loader"></div><p>{t("loading")}</p></div>
  {/if}
  {#if failed}<p class="form-error" role="alert">{t("imageFailed")}</p>{/if}
  <div class="actions receipt-actions">
    <button type="button" class="btn btn-go" onclick={save}>{t("saveImage")}</button>
  </div>
{:else}
  <div class="order-split">
    <article class="receipt rise" class:cancelled>
      <header class="receipt-top">
        <img src={LOGO} alt="" referrerpolicy="no-referrer" onerror={(e) => e.currentTarget.remove()} />
        <div>
          <b>Vijay Laxmi Oil &amp; Flour Mill</b>
          <span>{subtitle}</span>
        </div>
      </header>
      <div class="receipt-code">
        {#if !cancelled}
          <a class="qr-open" href="/orders?order={order.number}&view=image" target="_blank" rel="noopener" aria-label={t("openImage")} title={t("openImage")}>
            <svg class="qr" viewBox="0 0 {code.size} {code.size}" aria-hidden="true">
              <rect width={code.size} height={code.size} fill="#fff" />
              <path d={code.dots} fill="#221b16" />
              {#each code.eyes as [x, y]}
                <rect x={x + 0.5} y={y + 0.5} width="6" height="6" rx="2" fill="none" stroke="#221b16" />
                <rect x={x + 2} y={y + 2} width="3" height="3" rx="1" fill="#221b16" />
              {/each}
            </svg>
          </a>
        {/if}
        <h2>{t("order")} #{order.number}</h2>
        <p class="pill">{t(order.status)}</p>
      </div>
    </article>

    <section class="card receipt-info rise" style="--i: 1">
      {#if !cancelled}
        <div class="track">
          {#each steps as step, i}<span class:on={i <= steps.indexOf(order.status)}>{t(step)}</span>{/each}
        </div>
      {/if}
      <div class="receipt-cols">
        <dl>
          {#each facts as [label, value]}
            <dt>{label}</dt>
            <dd>{value}</dd>
          {/each}
        </dl>
        <div>
          {#each items as [name, amount]}
            <p class="sum"><span>{name}</span><span>{amount}</span></p>
          {/each}
          <p class="sum sum-total"><span>{total[0]}</span><span>{total[1]}</span></p>
        </div>
      </div>
    </section>
  </div>

  {#if failed}<p class="form-error" role="alert">{t("imageFailed")}</p>{/if}
  <div class="actions receipt-actions">
    {#if !cancelled}<button type="button" class="btn btn-go" onclick={save}>{t("saveImage")}</button>{/if}
    {#if !delivery && !cancelled}<a class="btn btn-line" href={MAP} target="_blank" rel="noreferrer">{t("directions")}</a>{/if}
    {@render children?.()}
  </div>
{/if}
