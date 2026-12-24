<script>
  import { api } from "../lib/api.js";
  import { t, lang } from "../lib/i18n.svelte.js";
  import { link } from "../lib/router.svelte.js";
  import { session } from "../lib/shop.svelte.js";
  let { product } = $props();

  let data = $state(null);
  let error = $state("");
  let busy = $state(false);

  const path = $derived(`/products/${encodeURIComponent(product.id)}/reviews`);
  const average = $derived(data?.reviews.length ? data.reviews.reduce((s, r) => s + r.rating, 0) / data.reviews.length : 0);
  const stars = (n) => "★".repeat(n) + "☆".repeat(5 - n);
  const day = (value) =>
    new Date(value).toLocaleDateString(lang.hi ? "hi-IN" : "en-IN", { day: "numeric", month: "short", year: "numeric", timeZone: "Asia/Kolkata" });

  const load = () => api(path).then((found) => (data = found), (e) => (error = e.message));
  // Again once the sign-in is known, so people see "Remove" on their own review.
  $effect(() => {
    session.user;
    load();
  });

  async function remove(id) {
    if (!confirm(t("removeReview"))) return;
    error = "";
    busy = true;
    try {
      await api(`/reviews/${id}`, { method: "DELETE" });
      await load();
    } catch (e) {
      error = e.message;
    }
    busy = false;
  }
</script>

<section class="block">
  <h2>{t("reviews")}</h2>
  {#if data?.reviews.length}
    <p style="margin-bottom: 1rem">
      <span class="stars" aria-hidden="true">{stars(Math.round(average))}</span>
      <b>{average.toFixed(1)}</b> / 5 · {data.reviews.length}
    </p>
    <ul>
      {#each data.reviews as review (review.id)}
        <li class="card review">
          <p><span class="stars" role="img" aria-label="{review.rating} / 5">{stars(review.rating)}</span> <b>{review.name}</b> <span class="note">{day(review.created)}</span></p>
          {#if review.text}<p>{review.text}</p>{/if}
          {#if review.mine || session.user?.role === "admin"}
            <button type="button" class="text-btn" disabled={busy} onclick={() => remove(review.id)}>{t("remove")}</button>
          {/if}
        </li>
      {/each}
    </ul>
  {:else if data}
    <p class="note">{t("noReviews")}</p>
  {/if}

  {#if data}
    <p class="note" style="margin-top: 0.75rem">
      {t("reviewRule")}
      <a href={session.user ? "/orders" : "/login?next=/orders"} use:link>{t("myOrders")}</a>
    </p>
  {/if}
  {#if error}<p class="form-error" role="alert">{error}</p>{/if}
</section>
