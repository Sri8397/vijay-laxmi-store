<script>
  // The mill's side of the site: its own sign in, under the same header as the shop.
  import Admin from "./Admin.svelte";
  import { api } from "../lib/api.js";
  import { session, signOut } from "../lib/shop.svelte.js";

  let form = $state({ phone: "", password: "" });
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

{#if !session.ready}
  <div class="state"><div class="loader"></div></div>
{:else if session.user?.role === "admin"}
  <Admin />
{:else}
  <div class="wrap narrow" style="padding-top: 2.5rem">
    <h1>Admin sign in</h1>
    {#if session.user}
      <p class="note" style="margin-top: 0.75rem">{session.user.phone} is not an admin account. Sign out, then sign in with the admin number.</p>
      <button type="button" class="btn btn-line" style="margin-top: 1rem" onclick={signOut}>Sign out</button>
    {:else}
      <form class="form card" style="margin-top: 1.5rem" onsubmit={signIn}>
        <label class="field"><span>Phone number</span><input type="tel" bind:value={form.phone} required maxlength="20" inputmode="tel" autocomplete="username" /></label>
        <label class="field"><span>Password</span><input type="password" bind:value={form.password} required maxlength="200" autocomplete="current-password" /></label>
        {#if error}<p class="form-error" role="alert">{error}</p>{/if}
        <button class="btn btn-go" disabled={busy}>Sign in</button>
      </form>
    {/if}
  </div>
{/if}
