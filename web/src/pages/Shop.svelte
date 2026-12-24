<script>
  import ProductCard from "../components/ProductCard.svelte";
  import { route, link } from "../lib/router.svelte.js";
  import { t } from "../lib/i18n.svelte.js";
  import { catalog, loadProducts } from "../lib/shop.svelte.js";

  const category = $derived(new URLSearchParams(route.search).get("category") || "all");
  // Only categories with something to sell get a filter.
  const stocked = $derived(["oil", "flour", "spice"].filter((c) => catalog.products.some((p) => p.category === c)));
  const shown = $derived(catalog.products.filter((p) => category === "all" || p.category === category));
</script>

<div class="wrap">
  <div class="head">
    <h1>{t(category === "all" ? "shop" : category)}</h1>
    {#if stocked.length > 1}
    <nav class="chips" aria-label={t("byCategory")}>
      {#each ["all", ...stocked] as c}
        <a href={c === "all" ? "/shop" : `/shop?category=${c}`} use:link aria-current={category === c ? "page" : undefined}>{t(c)}</a>
      {/each}
    </nav>
    {/if}
  </div>

  {#if catalog.error && !catalog.loaded}
    <div class="state">
      <p class="form-error" role="alert">{catalog.error}</p>
      <button type="button" class="btn btn-go" onclick={loadProducts}>{t("retry")}</button>
    </div>
  {:else if !catalog.loaded}
    <div class="state"><div class="loader"></div><p>{t("loading")}</p></div>
  {:else if !shown.length}
    <p class="state">{t("noProducts")}</p>
  {:else}
    {#key category}
      <ul class="products">
        {#each shown as product, i (product.id)}
          <li class="rise" style="--i: {Math.min(i, 8)}"><ProductCard {product} /></li>
        {/each}
      </ul>
    {/key}
  {/if}
</div>
