<script>
  // The mill's side of the site: its own bar and sign in, no shop menu or footer.
  import Admin from "./Admin.svelte";
  import ThemeSwitch from "../components/ThemeSwitch.svelte";
  import { link } from "../lib/router.svelte.js";
  import { api } from "../lib/api.js";
  import { session, signOut, LOGO } from "../lib/shop.svelte.js";

  let form = $state({ email: "", password: "" });
  let error = $state("");
  let busy = $state(false);

  async function signIn(event) {
    event.preventDefault();
    error = "";
    busy = true;
    try {
      session.user = (await api("/auth/login", { method: "POST", body: form })).user;
      form.password = "";
    } catch (e) {
      error = e.message;
    }
    busy = false;
  }
</script>

<header class="top">
  <div class="wrap top-bar admin-bar">
    <a class="brand" href="/admin" use:link>
      <img src={LOGO} alt="" referrerpolicy="no-referrer" onerror={(e) => e.currentTarget.remove()} />
      Mill admin
    </a>
    <div class="tools">
      <ThemeSwitch />
      <a class="btn btn-line btn-sm" href="/" use:link>View shop</a>
      {#if session.user}<button type="button" class="btn btn-line btn-sm" onclick={signOut}>Sign out</button>{/if}
    </div>
  </div>
</header>

<main id="main" class="page">
  {#if !session.ready}
    <div class="state"><div class="loader"></div></div>
  {:else if session.user?.role === "admin"}
    <Admin />
  {:else}
    <div class="wrap narrow" style="padding-top: 2.5rem">
      <h1>Admin sign in</h1>
      {#if session.user}
        <p class="note" style="margin-top: 0.75rem">{session.user.email} is not an admin account. Sign out, then sign in with the admin email.</p>
      {:else}
        <form class="form card" style="margin-top: 1.5rem" onsubmit={signIn}>
          <label class="field"><span>Email</span><input type="email" bind:value={form.email} required maxlength="120" autocomplete="username" /></label>
          <label class="field"><span>Password</span><input type="password" bind:value={form.password} required maxlength="200" autocomplete="current-password" /></label>
          {#if error}<p class="form-error" role="alert">{error}</p>{/if}
          <button class="btn btn-go" disabled={busy}>Sign in</button>
        </form>
      {/if}
    </div>
  {/if}
</main>
