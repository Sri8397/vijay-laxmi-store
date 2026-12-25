<script>
  import PasswordField from "../components/PasswordField.svelte";
  import { phoneRules } from "../lib/rules.js";
  // The mill's side of the site: its own sign in, under the same header as the shop.
  import Admin from "./Admin.svelte";
  import { api } from "../lib/api.js";
  import { session, lastPhone } from "../lib/shop.svelte.js";
  import SignOutButton from "../components/SignOutButton.svelte";

  let form = $state({ phone: lastPhone(), password: "" });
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
      <div class="actions" style="margin-top: 1rem"><SignOutButton /></div>
    {:else}
      <form class="form card" style="margin-top: 1.5rem" onsubmit={signIn}>
        <label class="field"><span>Phone number</span><input type="tel" bind:value={form.phone} required {...phoneRules()} autocomplete="username" /></label>
        <PasswordField label="Password" bind:value={form.password} required maxlength="200" autocomplete="current-password" />
        {#if error}<p class="form-error" role="alert">{error}</p>{/if}
        <button class="btn btn-go" disabled={busy}>Sign in</button>
      </form>
    {/if}
  </div>
{/if}
