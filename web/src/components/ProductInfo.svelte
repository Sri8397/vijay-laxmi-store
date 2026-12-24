<script>
  import { t, lang } from "../lib/i18n.svelte.js";
  import { factsFor } from "../lib/info.js";
  let { product } = $props();

  const facts = $derived(factsFor(product, lang.hi));
</script>

{#if facts}
  <div class="info">
    {#if facts.rows.length}
      <section class="card">
        <h2>{t("nutrition")}</h2>
        <table class="facts">
          <caption class="note">{facts.basis}</caption>
          <tbody>
            {#each facts.rows as [label, value]}<tr><th scope="row">{label}</th><td>{value}</td></tr>{/each}
          </tbody>
        </table>
        {#if facts.typical || facts.source}
          <p class="note">
            {facts.typical ? t("typical") : ""}
            {#if facts.source}<a href={facts.source} target="_blank" rel="noreferrer">{t("source")}</a>{/if}
          </p>
        {/if}
      </section>
    {/if}
    {#if facts.points.length || facts.uses || facts.note}
      <section class="card">
        <h2>{t("goodToKnow")}</h2>
        {#if facts.points.length}
          <ul class="points">
            {#each facts.points as point}<li>{point}</li>{/each}
          </ul>
        {/if}
        {#if facts.uses}
          <h3>{t("bestFor")}</h3>
          <p>{facts.uses}</p>
        {/if}
        {#if facts.note}
          <h3>{t("please")}</h3>
          <p>{facts.note}</p>
        {/if}
      </section>
    {/if}
  </div>
{/if}
