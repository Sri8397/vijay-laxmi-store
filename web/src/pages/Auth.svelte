<script>
  import PasswordField from "../components/PasswordField.svelte";
  import { route, link, navigate } from "../lib/router.svelte.js";
  import { t } from "../lib/i18n.svelte.js";
  import { api } from "../lib/api.js";
  import { nameRules, phoneRules } from "../lib/rules.js";
  import { session, lastPhone, PHONE, TEL } from "../lib/shop.svelte.js";

  const joining = route.path === "/register";
  // Only a page on this site may be returned to.
  const asked = new URLSearchParams(route.search).get("next") || "";
  const next = /^\/(?!\/)[\w/-]*$/.test(asked) ? asked : "/shop";

  let form = $state({ name: "", phone: joining ? "" : lastPhone(), password: "" });
  let error = $state("");
  let busy = $state(false);

  async function submit(event) {
    event.preventDefault();
    error = "";
    busy = true;
    try {
      session.user = (await api(joining ? "/auth/register" : "/auth/login", { method: "POST", body: form })).user;
      navigate(next, { replace: true });
    } catch (e) {
      error = e.message;
    }
    busy = false;
  }
</script>

<div class="wrap narrow" style="padding-top: 2.5rem">
  <h1>{joining ? t("create") : t("welcome")}</h1>
  <p class="note" style="margin: 0.5rem 0 1.5rem">{joining ? t("createSub") : t("welcomeSub")}</p>
  <form class="form card" onsubmit={submit}>
    {#if joining}
      <label class="field"><span>{t("name")}</span><input bind:value={form.name} {...nameRules()} required autocomplete="name" /></label>
    {/if}
    <label class="field">
      <span>{t("phone")}</span>
      <input type="tel" bind:value={form.phone} {...phoneRules()} required autocomplete={joining ? "tel" : "username"} />
      {#if joining}<small>{t("phoneLogin")}</small>{/if}
    </label>
    <PasswordField label={t("password")} hint={joining ? t("passwordHint") : ""} bind:value={form.password} required minlength={joining ? 8 : undefined} maxlength="200" autocomplete={joining ? "new-password" : "current-password"} />
    {#if error}<p class="form-error" role="alert">{error}</p>{/if}
    <button class="btn btn-go" disabled={busy}>{joining ? t("createBtn") : t("signIn")}</button>
  </form>
  {#if !joining}
    <p class="note" style="margin-top: 1rem">{t("forgot")} <a class="text-btn" href={TEL}>{PHONE}</a></p>
  {/if}
  <p style="margin-top: 1.5rem">
    {joining ? t("haveAccount") : t("newHere")}
    <a class="text-btn" href="{joining ? '/login' : '/register'}?next={next}" use:link>{joining ? t("signIn") : t("createLink")}</a>
  </p>
</div>
