<script>
  import PasswordField from "../components/PasswordField.svelte";
  import { t } from "../lib/i18n.svelte.js";
  import { api } from "../lib/api.js";
  import { session, keepPhone } from "../lib/shop.svelte.js";
  import { link, navigate } from "../lib/router.svelte.js";
  import { parseAddress, joinAddress } from "../lib/address.js";
  import { nameRules, phoneRules } from "../lib/rules.js";
  import AddressFields from "../components/AddressFields.svelte";
  import SignOutButton from "../components/SignOutButton.svelte";

  let password = $state("");
  let deleteError = $state("");

  async function remove(event) {
    event.preventDefault();
    deleteError = "";
    if (!confirm(t("deleteConfirm"))) return;
    try {
      await api("/account", { method: "DELETE", body: { password } });
      keepPhone("");
      navigate("/", { replace: true });
      session.user = null;
    } catch (e) {
      deleteError = e.message;
    }
  }

  let pass = $state({ current: "", password: "", again: "" });
  let passError = $state("");
  let passDone = $state(false);

  async function changePassword(event) {
    event.preventDefault();
    passDone = false;
    passError = pass.password === pass.again ? "" : t("passwordMismatch");
    if (passError) return;
    try {
      await api("/password", { method: "PUT", body: { current: pass.current, password: pass.password } });
      pass = { current: "", password: "", again: "" };
      passDone = true;
    } catch (e) {
      passError = e.message;
    }
  }

  let form = $state({ name: session.user.name, phone: session.user.phone });
  let address = $state(parseAddress(session.user.address));
  // The address is optional here, but not half of one.
  const started = $derived(joinAddress(address) !== "");
  let error = $state("");
  let done = $state(false);

  // First letter of the name, for the round badge. Spread keeps Hindi letters whole.
  const initial = $derived([...(session.user?.name?.trim() ?? "")][0]?.toUpperCase());

  async function save(event) {
    event.preventDefault();
    error = "";
    done = false;
    try {
      session.user = (await api("/profile", { method: "PUT", body: { ...form, address: joinAddress(address) } })).user;
      done = true;
    } catch (e) {
      error = e.message;
    }
  }
</script>

<div class="wrap">
  <div class="head"><h1>{t("account")}</h1></div>
  <div class="account">
    <div class="card who rise">
      <span class="avatar" aria-hidden="true">{initial}</span>
      <h2>{session.user?.name}</h2>
      <p class="note">{session.user?.phone}</p>
      <div class="actions">
        {#if session.user?.role === "admin"}
          <a class="btn btn-go" href="/admin/orders" use:link>{t("orders")}</a>
          <a class="btn btn-line" href="/admin/products" use:link>{t("products")}</a>
          <a class="btn btn-line" href="/admin/customers" use:link>{t("customers")}</a>
        {:else}
          <a class="btn btn-go" href="/orders" use:link>{t("myOrders")}</a>
        {/if}
        <SignOutButton />
      </div>
    </div>
    <div class="side rise" style="--i: 2">
      <form class="form card" onsubmit={save}>
        <h2>{t("yourDetails")}</h2>
        <div class="pair">
          <label class="field"><span>{t("name")}</span><input bind:value={form.name} {...nameRules()} required autocomplete="name" /></label>
          <label class="field"><span>{t("phone")}</span><input type="tel" bind:value={form.phone} {...phoneRules()} required autocomplete="tel" readonly={session.user?.role === "admin"} /><small>{t("phoneLogin")}</small></label>
        </div>
        <AddressFields bind:parts={address} required={started} />
        {#if error}<p class="form-error" role="alert">{error}</p>{/if}
        <div class="save-row">
          <button class="btn btn-go">{t("save")}</button>
          {#if done}<p class="ok" role="status">✓ {t("saved")}</p>{/if}
        </div>
      </form>
      {#if session.user?.role !== "admin"}
        <details class="card fold">
          <summary>{t("changePassword")}</summary>
          <form class="form" onsubmit={changePassword}>
            <!-- Tells a password manager whose password this is. -->
            <input type="tel" value={session.user?.phone} autocomplete="username" readonly hidden />
            <PasswordField label={t("currentPassword")} bind:value={pass.current} required maxlength="200" autocomplete="current-password" />
            <PasswordField label={t("newPassword")} hint={t("passwordHint")} bind:value={pass.password} required minlength="8" maxlength="200" autocomplete="new-password" />
            <PasswordField label={t("confirmPassword")} bind:value={pass.again} required maxlength="200" autocomplete="new-password" />
            {#if passError}<p class="form-error" role="alert">{passError}</p>{/if}
            <div class="save-row">
              <button class="btn btn-go">{t("changePassword")}</button>
              {#if passDone}<p class="ok" role="status">✓ {t("passwordChanged")}</p>{/if}
            </div>
          </form>
        </details>
        <details class="card danger">
          <summary>{t("deleteAccount")}</summary>
          <form class="form" onsubmit={remove}>
            <p class="note">{t("deleteText")} <a href="/privacy" use:link>{t("privacy")}</a></p>
            <PasswordField label={t("password")} bind:value={password} required autocomplete="current-password" />
            {#if deleteError}<p class="form-error" role="alert">{deleteError}</p>{/if}
            <button class="btn btn-line">{t("deleteAccount")}</button>
          </form>
        </details>
      {/if}
    </div>
  </div>
</div>
