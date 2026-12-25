<script>
  // Sign out, but ask first: one stray tap should not end the session.
  import { t } from "../lib/i18n.svelte.js";
  import { signOut } from "../lib/shop.svelte.js";

  let asking = $state(false);
</script>

{#if asking}
  <p class="signout-ask" role="alert">{t("signOutAsk")}</p>
  <button type="button" class="btn btn-danger" onclick={signOut}>{t("yesSignOut")}</button>
  <button type="button" class="btn btn-line" onclick={() => (asking = false)}>{t("staySignedIn")}</button>
{:else}
  <button type="button" class="btn btn-line" onclick={() => (asking = true)}>{t("signOut")}</button>
{/if}
