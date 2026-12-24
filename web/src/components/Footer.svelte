<script>
  import { t } from "../lib/i18n.svelte.js";
  import { link } from "../lib/router.svelte.js";
  import { PHONE, TEL } from "../lib/shop.svelte.js";
</script>

<footer class="foot">
  <div class="wrap foot-cols">
    <div>
      <h2>{t("brand")} {t("tagline")}</h2>
      <p>{t("licence")} 21126182000029</p>
      <p><a href="/privacy" use:link>{t("privacy")}</a></p>
    </div>
    <div>
      <h2>{t("address")}</h2>
      <p>{t("addressLine")}</p>
    </div>
    <div>
      <h2>{t("timings")}</h2>
      <p>{t("hours")}</p>
      <p><a href={TEL}>{PHONE}</a> · {t("owner")}</p>
    </div>
  </div>
</footer>
