<script>
  import { t } from "../lib/i18n.svelte.js";

  // A password box with an eye to check what was typed.  Other attributes go to the input.
  let { value = $bindable(), label, hint = "", ...rest } = $props();
  let shown = $state(false);
  const id = $props.id();
</script>

<div class="field">
  <!-- Not wrapped around the box, so the eye's name is not read as part of the field's. -->
  <label for={id}>{label}</label>
  <div class="pass-box">
    <input {...rest} {id} type={shown ? "text" : "password"} bind:value autocapitalize="off" autocorrect="off" spellcheck="false" />
    <button type="button" class="pass-eye" aria-label={shown ? t("hidePassword") : t("showPassword")} aria-controls={id} onclick={() => (shown = !shown)}>
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="M2 12s3.5-6.5 10-6.5S22 12 22 12s-3.5 6.5-10 6.5S2 12 2 12Z" />
        <circle cx="12" cy="12" r="3" />
        {#if shown}<path d="M4 4l16 16" />{/if}
      </svg>
    </button>
  </div>
  {#if hint}<small>{hint}</small>{/if}
</div>
