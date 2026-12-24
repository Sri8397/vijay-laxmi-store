<script>
  import { t, lang } from "../lib/i18n.svelte.js";
  import { infoFor } from "../lib/info.js";
  let { product } = $props();

  const info = $derived(infoFor(product.id));
  const pick = (pair) => pair[lang.hi ? 1 : 0];
</script>

{#if info}
  <div class="info">
    <section class="card">
      <h2>{t("nutrition")}</h2>
      <table class="facts">
        <caption class="note">{pick(info.basis)}</caption>
        <tbody>
          {#each info.rows as [label, value]}<tr><th scope="row">{pick(label)}</th><td>{value}</td></tr>{/each}
        </tbody>
      </table>
      <p class="note">{t("typical")} <a href={info.source} target="_blank" rel="noreferrer">{t("source")}</a></p>
    </section>
    <section class="card">
      <h2>{t("goodToKnow")}</h2>
      <ul class="points">
        {#each info.points as point}<li>{pick(point)}</li>{/each}
      </ul>
      <h3>{t("bestFor")}</h3>
      <p>{pick(info.uses)}</p>
      <h3>{t("please")}</h3>
      <p>{pick(info.note)}</p>
    </section>
  </div>
{/if}
