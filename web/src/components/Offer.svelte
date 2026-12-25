<script>
  // The shop's offer, a thin strip above the header on every page. With `href` it leads there.
  import { link } from "../lib/router.svelte.js";
  import { t } from "../lib/i18n.svelte.js";
  let { href } = $props();
</script>

{#snippet words()}
  <b>{t("offerTitle")}</b>
  <span>{t("offerSub")}</span>
{/snippet}

{#if href}
  <a class="offer" {href} use:link>{@render words()}</a>
{:else}
  <div class="offer">{@render words()}</div>
{/if}
