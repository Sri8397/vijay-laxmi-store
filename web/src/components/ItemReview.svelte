<script>
  // Rating one item of a delivered order.  Writing again replaces the earlier review.
  import { api } from "../lib/api.js";
  import { t, local } from "../lib/i18n.svelte.js";
  import { link } from "../lib/router.svelte.js";
  let { item } = $props();

  let open = $state(false);
  let posted = $state(false);
  let form = $state({ rating: 5, text: "" });
  let error = $state("");
  let busy = $state(false);

  const path = $derived(`/products/${encodeURIComponent(item.id)}/reviews`);
  const stars = (n) => "★".repeat(n) + "☆".repeat(5 - n);

  async function start() {
    open = !open;
    posted = false;
    error = "";
    if (!open) return;
    busy = true;
    try {
      const mine = (await api(path)).reviews.find((r) => r.mine);
      if (mine) form = { rating: mine.rating, text: mine.text };
    } catch (e) {
      error = e.message;
    }
    busy = false;
  }

  async function save(event) {
    event.preventDefault();
    error = "";
    busy = true;
    try {
      await api(path, { method: "POST", body: form });
      open = false;
      posted = true;
    } catch (e) {
      error = e.message;
    }
    busy = false;
  }
</script>

<div class="item-review">
  <div class="sum">
    <span>{local(item, "name")}, {item.weight}</span>
    <button type="button" class="btn btn-line btn-sm" aria-expanded={open} onclick={start}>{t("writeReview")}</button>
  </div>
  {#if posted}<p class="ok" role="status">✓ {t("reviewPosted")} <a href="/products/{item.id}" use:link>{t("see")}</a></p>{/if}
  {#if open}
    <form class="form" onsubmit={save}>
      <label class="field"><span>{t("yourRating")}</span>
        <select bind:value={form.rating}>
          {#each [5, 4, 3, 2, 1] as n}<option value={n}>{stars(n)}</option>{/each}
        </select>
      </label>
      <label class="field"><span>{t("yourReview")}</span><textarea bind:value={form.text} maxlength="500"></textarea><small class="count">{form.text.length} / 500</small></label>
      <button class="btn btn-go" disabled={busy}>{t("postReview")}</button>
    </form>
  {/if}
  {#if error}<p class="form-error" role="alert">{error}</p>{/if}
</div>
