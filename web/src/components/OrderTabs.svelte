<script>
  import { t } from "../lib/i18n.svelte.js";
  let { list } = $props();
</script>

{#each Object.keys(list.groups) as name}
  <button type="button" aria-pressed={list.tab === name} onclick={() => list.show(name)}>{t(name)} ({list.groups[name].length})</button>
{/each}
