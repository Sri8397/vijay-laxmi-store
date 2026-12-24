<script>
  import Shot from "./Shot.svelte";
  import AddButton from "./AddButton.svelte";
  import { link } from "../lib/router.svelte.js";
  import { local } from "../lib/i18n.svelte.js";
  import { rupees } from "../lib/shop.svelte.js";
  let { product } = $props();
  const href = $derived(`/products/${encodeURIComponent(product.id)}`);
</script>

<article class="product">
  <a {href} use:link tabindex="-1" aria-hidden="true">
    <Shot src={product.image} category={product.category} alt="" />
  </a>
  <div class="product-body">
    <h3><a {href} use:link>{local(product, "name")}</a></h3>
    <p class="note">{product.weight}</p>
    <p class="price">{rupees(product.price)}</p>
    <AddButton {product} />
  </div>
</article>
