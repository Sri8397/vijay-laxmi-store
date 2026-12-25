<script>
  import { onMount } from "svelte";
  import { route, link } from "./lib/router.svelte.js";
  import { t } from "./lib/i18n.svelte.js";
  import { session, loadProducts, loadSession, isAdmin } from "./lib/shop.svelte.js";
  import Header from "./components/Header.svelte";
  import Footer from "./components/Footer.svelte";
  import Offer from "./components/Offer.svelte";
  import Home from "./pages/Home.svelte";
  import Shop from "./pages/Shop.svelte";
  import Product from "./pages/Product.svelte";
  import Cart from "./pages/Cart.svelte";
  import Checkout from "./pages/Checkout.svelte";
  import Auth from "./pages/Auth.svelte";
  import Orders from "./pages/Orders.svelte";
  import Profile from "./pages/Profile.svelte";
  import AdminApp from "./pages/AdminApp.svelte";
  import Contact from "./pages/Contact.svelte";
  import Privacy from "./pages/Privacy.svelte";

  const open = { "/": Home, "/shop": Shop, "/cart": Cart, "/contact": Contact, "/privacy": Privacy, "/login": Auth, "/register": Auth };
  const members = { "/checkout": Checkout, "/orders": Orders, "/profile": Profile };

  const Page = $derived(route.path.startsWith("/products/") ? Product : open[route.path] || members[route.path]);
  // Cart, checkout and My Orders are for customers.
  const noBuying = $derived(isAdmin() && ["/cart", "/checkout", "/orders"].includes(route.path));
  const locked = $derived(Boolean(members[route.path]) && !session.user);

  onMount(() => {
    loadProducts();
    loadSession();
  });
</script>

<a class="skip" href="#main">Skip to content</a>
<Offer href={route.path === "/" ? "/shop" : undefined} />
<Header />
{#if route.path === "/admin" || route.path.startsWith("/admin/")}
<main id="main" class="page"><AdminApp /></main>
{:else}
{#key route.path}
  <main id="main" class="page">
    {#if !Page}
      <div class="state wrap"><p>{t("notFound")}</p><a class="btn btn-go" href="/" use:link>{t("home")}</a></div>
    {:else if members[route.path] && !session.ready}
      <div class="state"><div class="loader"></div><p>{t("loading")}</p></div>
    {:else if noBuying}
      <div class="state wrap">
        <p>{t("adminNoOrder")}</p>
        <a class="btn btn-go" href="/admin/orders" use:link>{t("orders")}</a>
      </div>
    {:else if locked}
      <div class="state wrap">
        <p>{t("signInFirst")}</p>
        <a class="btn btn-go" href="/login?next={route.path}" use:link>{t("signIn")}</a>
      </div>
    {:else}
      <Page />
    {/if}
  </main>
{/key}
<Footer />
{/if}
