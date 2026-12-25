<script>
  import Scene from "../components/Scene.svelte";
  import ProductCard from "../components/ProductCard.svelte";
  import Offer from "../components/Offer.svelte";
  import { link } from "../lib/router.svelte.js";
  import { t } from "../lib/i18n.svelte.js";
  import { catalog, PHONE, TEL } from "../lib/shop.svelte.js";
</script>

<div class="hero-band">
  <section class="wrap hero">
    <div class="rise">
      <h1>{t("heroTitle")}</h1>
      <p>{t("heroSub")}</p>
      <div class="actions">
        <a class="btn btn-go" href="/shop" use:link>{t("shopCta")}</a>
        <a class="btn btn-line" href={TEL}>{PHONE}</a>
      </div>
    </div>
    <img class="rise" style="--i: 2" src="/shelf.jpg" alt={t("shelfAlt")} width="694" height="583" />
  </section>
</div>

<div class="wrap">
  <Offer href="/shop" />
  {#if catalog.products.length}
    <section class="block">
      <h2>{t("ourProducts")}</h2>
      <ul class="products">
        {#each catalog.products.slice(0, 5) as product, i (product.id)}
          <li class="rise" style="--i: {i}"><ProductCard {product} /></li>
        {/each}
      </ul>
    </section>
  {/if}

  <ul class="terms">
    <li><b>{t("delivery")}</b><span>{t("freeDelivery")}</span></li>
    <li><b>{t("evening")}</b><span>{t("cutoff")}</span></li>
    <li><b>{t("pickup")}</b><span>{t("pickupText")}</span></li>
  </ul>

  <section class="block story">
    <h2>{t("storyTitle")}</h2>
    <p>{t("story1")}</p>
    <p>{t("story2")}</p>
  </section>
</div>

<Scene />
