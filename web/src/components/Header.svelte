<script>
  import { route, link } from "../lib/router.svelte.js";
  import { t, lang, toggleLang } from "../lib/i18n.svelte.js";
  import { session, cartCount, isAdmin, LOGO } from "../lib/shop.svelte.js";
  import ThemeSwitch from "./ThemeSwitch.svelte";

  // Orders, profile and sign out all live on the account page.
  const account = $derived(session.user ? ["/profile", "account"] : ["/login", "signIn"]);
  // The same bar on every page. Orders and the admin's pages are reached from Account.
  const links = $derived([["/shop", "shop"], ["/contact", "contact"], account]);
  const here = $derived(route.path === "/orders" || /^\/admin(\/|$)/.test(route.path) ? "/profile" : route.path);
  const count = $derived(cartCount());
</script>

<header class="top">
  <div class="wrap top-bar">
    <a class="brand" href="/" use:link>
      <img src={LOGO} alt="" referrerpolicy="no-referrer" onerror={(e) => e.currentTarget.remove()} />
      <span>{t("brand")}</span>
    </a>
    <nav aria-label="Main">
      {#each links as [href, key]}
        <a {href} use:link aria-current={here === href ? "page" : undefined}>{t(key)}</a>
      {/each}
    </nav>
    <div class="tools">
      <button type="button" class="icon-btn" onclick={toggleLang} aria-label="Change language" lang={lang.hi ? "en" : "hi"}>{lang.hi ? "EN" : "हि"}</button>
      <ThemeSwitch />
      {#if !isAdmin()}
        <a class="btn btn-line btn-sm" href="/cart" use:link>
          {t("cart")}
          {#if count}{#key count}<span class="badge flip">{count}</span>{/key}{/if}
        </a>
      {/if}
    </div>
  </div>
</header>
