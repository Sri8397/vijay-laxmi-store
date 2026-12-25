<script>
  import mill from "../../../lib/mill.json";
  import { lang, t } from "../lib/i18n.svelte.js";
  import { currentPosition, lookUpArea } from "../lib/location.js";
  import { ADDRESS, digitsOnly, PIN } from "../lib/rules.js";

  // `status` replaces the messages about accuracy, for a page that says more about the position.
  let { parts = $bindable(), required = false, onposition, status } = $props();
  let finding = $state(false);
  let tried = $state(false);
  let message = $state("");
  let failed = $state(false);

  async function locate() {
    finding = true;
    message = "";
    failed = false;
    onposition?.(null);
    try {
      const position = await currentPosition();
      onposition?.(position);
      if (position.accuracy > mill.maxErrorMetres) {
        if (!status) [message, failed] = ["locationRough", true];
      } else {
        try {
          const found = await lookUpArea(position, lang.hi ? "hi" : "en");
          // What the customer typed stays; only empty fields are filled.
          parts.area ||= found.area.slice(0, 120);
          parts.pincode ||= found.pincode;
          message = "filled";
        } catch {
          message = "lookupFailed";
        }
      }
    } catch (key) {
      [message, failed] = [key, true];
    }
    finding = false;
    tried = true;
  }
</script>

<fieldset class="address">
  <legend>{t("address")}</legend>
  <div class="locate">
    <button type="button" class="btn btn-line" onclick={locate} disabled={finding}>
      {finding ? t("locating") : tried ? t("locateAgain") : t("useLocation")}
    </button>
    {#if !failed}{@render status?.()}{/if}
    {#if message}<p class={failed ? "form-error" : "note"} role="status">{t(message)}</p>{/if}
  </div>
  <div class="pair">
    <label class="field"><span>{t("house")}</span><input bind:value={parts.house} {required} maxlength="80" pattern={ADDRESS} title={t("addressRule")} autocomplete="address-line1" /></label>
    <label class="field"><span>{t("area")}</span><input bind:value={parts.area} {required} maxlength="120" pattern={ADDRESS} title={t("addressRule")} autocomplete="address-line2" /></label>
  </div>
  <div class="pair">
    <label class="field"><span>{t("landmark")}</span><input bind:value={parts.landmark} maxlength="80" pattern={ADDRESS} title={t("addressRule")} /></label>
    <label class="field"><span>{t("pincode")}</span><input bind:value={parts.pincode} {required} inputmode="numeric" pattern={PIN} title={t("pinRule")} {...digitsOnly} maxlength="6" autocomplete="postal-code" /></label>
  </div>
  <p class="note">{t("lookupBy")} <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noreferrer">© OpenStreetMap</a></p>
</fieldset>
