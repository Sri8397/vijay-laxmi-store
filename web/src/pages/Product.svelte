<script>
  import Shot from "../components/Shot.svelte";
  import AddButton from "../components/AddButton.svelte";
  import ProductInfo from "../components/ProductInfo.svelte";
  import Reviews from "../components/Reviews.svelte";
  import { route, link } from "../lib/router.svelte.js";
  import { t, local } from "../lib/i18n.svelte.js";
  import { catalog, rupees, isAdmin } from "../lib/shop.svelte.js";

  const product = $derived(catalog.products.find((p) => `/products/${encodeURIComponent(p.id)}` === route.path));
</script>

<div class="wrap" style="padding-top: 1.5rem">
  <a class="btn btn-line btn-sm" href="/shop" use:link>
    <svg width="16" height="16" viewBox="0 0 16 16" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M10 3 5 8l5 5" /></svg>
    {t("back")}
  </a>
  {#if product}
    <div class="detail">
      <Shot src={product.image} category={product.category} alt={local(product, "name")} />
      <div class="form">
        <h1>{local(product, "name")}</h1>
        <p>{local(product, "description")}</p>
        <p><span class="pill">{product.weight}</span> <span class="pill">{product.stock ? t("inStock") : t("outOfStock")}</span></p>
        <p class="price">{rupees(product.price)}</p>
        {#if !isAdmin()}
          <div class="actions">
            <AddButton {product} />
            <a class="btn btn-line" href="/cart" use:link>{t("cart")}</a>
          </div>
          <p class="note">{t("cartNote")}</p>
        {/if}
      </div>
    </div>
    <ProductInfo {product} />
    <Reviews {product} />
  {:else if !catalog.loaded}
    <div class="state"><div class="loader"></div><p>{t("loading")}</p></div>
  {:else}
    <p class="state">{t("noProducts")}</p>
  {/if}
</div>
