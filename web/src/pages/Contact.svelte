<script>
  import { t } from "../lib/i18n.svelte.js";
  import { PHONE, TEL } from "../lib/shop.svelte.js";

  const MAP = "https://www.google.com/maps/search/?api=1&query=Vijay+Laxmi+Oil+and+Flour+Mill+New+Market+Patratu+829119";
  const EMBED = "https://maps.google.com/maps?q=Vijay+Laxmi+Oil+and+Flour+Mill+New+Market+Patratu+829119&z=15&output=embed";
</script>

<div class="wrap">
  <div class="head"><h1>{t("visit")}</h1></div>
  <div class="visit">
    <div class="side rise">
      <div class="card form">
        <div><h3>{t("address")}</h3><p>{t("addressLine")}</p></div>
        <div><h3>{t("phone")}</h3><p><a href={TEL}>{PHONE}</a> · {t("owner")}</p></div>
        <div><h3>{t("timings")}</h3><p>{t("hours")}</p></div>
        <div><h3>{t("licence")}</h3><p>21126182000029</p></div>
        <div class="actions">
          <a class="btn btn-go" href={TEL}>{PHONE}</a>
          <a class="btn btn-line" href={MAP} target="_blank" rel="noreferrer">{t("directions")}</a>
        </div>
      </div>
      <div class="card">
        <h3>{t("delivery")}</h3>
        <p>{t("freeDelivery")}</p>
        <p>{t("slot")}</p>
        <p class="note">{t("cutoff")}</p>
      </div>
    </div>
    <iframe class="map rise" style="--i: 2" title={t("map")} src={EMBED} loading="lazy" referrerpolicy="no-referrer-when-downgrade"></iframe>
  </div>
</div>
