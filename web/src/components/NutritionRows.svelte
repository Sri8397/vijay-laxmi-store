<script>
  // Nutrition: each line has its name in English and Hindi and one amount for both.
  // It is kept as two lists of "name: amount" lines, one a language.
  import { untrack } from "svelte";
  import { joinNutrition, splitNutrition } from "../lib/info.js";
  import { AMOUNT, NUTRIENT } from "../lib/rules.js";

  let { english = $bindable(), hindi = $bindable() } = $props();

  const MAX = 12;
  const blank = () => ({ name: "", hindi: "", amount: "" });

  let rows = $state(untrack(() => (joinNutrition(english, hindi).length ? joinNutrition(english, hindi) : [blank()])));

  function keep() {
    [english, hindi] = splitNutrition(rows);
  }

  function remove(i) {
    rows.splice(i, 1);
    if (!rows.length) rows.push(blank());
    keep();
  }
</script>

<fieldset class="nutrition wide">
  <legend>Nutrition</legend>
  {#each rows as row, i (row)}
    <div class="nutrition-row">
      <input bind:value={row.name} oninput={keep} maxlength="40" pattern={NUTRIENT} title="A name in words, without a colon" required={Boolean(row.amount.trim()) && !row.hindi.trim()} aria-label="Nutrient {i + 1}" placeholder={i ? "" : "Energy"} />
      <input bind:value={row.hindi} oninput={keep} maxlength="40" pattern={NUTRIENT} title="A name in words, without a colon" lang="hi" aria-label="Nutrient {i + 1} in Hindi" placeholder={i ? "" : "ऊर्जा"} />
      <input bind:value={row.amount} oninput={keep} maxlength="30" pattern={AMOUNT} title="An amount such as 884 kcal, not negative" required={Boolean(row.name.trim() || row.hindi.trim())} aria-label="Amount {i + 1}" placeholder={i ? "" : "884 kcal"} />
      <button type="button" class="text-btn" aria-label="Remove line {i + 1}" onclick={() => remove(i)}>×</button>
    </div>
  {/each}
  {#if rows.length < MAX}
    <button type="button" class="text-btn" onclick={() => rows.push(blank())}>+ Add line</button>
  {/if}
</fieldset>
