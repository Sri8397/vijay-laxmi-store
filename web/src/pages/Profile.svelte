<script>
  import { t } from "../lib/i18n.svelte.js";
  import { api } from "../lib/api.js";
  import { session, signOut } from "../lib/shop.svelte.js";
  import { link, navigate } from "../lib/router.svelte.js";

  let password = $state("");
  let deleteError = $state("");

  async function remove(event) {
    event.preventDefault();
    deleteError = "";
    if (!confirm(t("deleteConfirm"))) return;
    try {
      await api("/account", { method: "DELETE", body: { password } });
      navigate("/", { replace: true });
      session.user = null;
    } catch (e) {
      deleteError = e.message;
    }
  }

  let form = $state({ name: session.user.name, phone: session.user.phone, address: session.user.address });
  let error = $state("");
  let done = $state(false);

  async function save(event) {
    event.preventDefault();
    error = "";
    done = false;
    try {
      session.user = (await api("/profile", { method: "PUT", body: form })).user;
      done = true;
    } catch (e) {
      error = e.message;
    }
  }
</script>

<div class="wrap narrow">
  <div class="head"><h1>{t("account")}</h1></div>
  <div class="actions" style="margin-bottom: 1.25rem">
    <a class="btn btn-go" href="/orders" use:link>{t("myOrders")}</a>
    {#if session.user?.role === "admin"}<a class="btn btn-line" href="/admin" use:link>{t("admin")}</a>{/if}
    <button type="button" class="btn btn-line" onclick={signOut}>{t("signOut")}</button>
  </div>
  <form class="form card" onsubmit={save}>
    <p class="note">{session.user?.email}</p>
    <label class="field"><span>{t("name")}</span><input bind:value={form.name} required maxlength="80" autocomplete="name" /></label>
    <label class="field"><span>{t("phone")}</span><input type="tel" bind:value={form.phone} required maxlength="20" autocomplete="tel" /></label>
    <label class="field"><span>{t("address")}</span><textarea bind:value={form.address} maxlength="300" autocomplete="street-address"></textarea></label>
    {#if error}<p class="form-error" role="alert">{error}</p>{/if}
    {#if done}<p class="ok" role="status">✓ {t("saved")}</p>{/if}
    <button class="btn btn-go">{t("save")}</button>
  </form>
  {#if session.user?.role !== "admin"}
    <details style="margin-top: 2rem">
      <summary>{t("deleteAccount")}</summary>
      <form class="form" style="margin-top: 1rem" onsubmit={remove}>
        <p class="note">{t("deleteText")} <a href="/privacy" use:link>{t("privacy")}</a></p>
        <label class="field"><span>{t("password")}</span><input type="password" bind:value={password} required autocomplete="current-password" /></label>
        {#if deleteError}<p class="form-error" role="alert">{deleteError}</p>{/if}
        <button class="btn btn-line">{t("deleteAccount")}</button>
      </form>
    </details>
  {/if}
</div>
