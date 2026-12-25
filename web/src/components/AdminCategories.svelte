<script>
  import { HINDI_WORDS, WORDS } from "../lib/rules.js";
  // The shop's categories: add one, rename it, or delete it once nothing is in it.
  import { api } from "../lib/api.js";
  import { catalog, loadCategories } from "../lib/shop.svelte.js";

  // `products` is the admin's full list, hidden ones too.  `added` is told the id of a new category.
  let { products, close, added } = $props();

  const copy = () => catalog.categories.map((c) => ({ ...c }));
  let rows = $state(copy());
  let fresh = $state({ name: "", name_hi: "" });
  let asking = $state("");
  let busy = $state(false);
  let error = $state("");
  let dialog = $state();
  $effect(() => {
    if (dialog && !dialog.open) dialog.showModal();
  });

  const count = (id) => products.filter((p) => p.category === id).length;
  const changed = (row) => {
    const saved = catalog.categories.find((c) => c.id === row.id);
    return saved && (saved.name !== row.name || saved.name_hi !== row.name_hi);
  };

  // `saving` is the row being written; other rows keep what has been typed in them.
  async function run(request, saving) {
    busy = true;
    error = "";
    asking = "";
    try {
      const typed = rows.filter((row) => row.id !== saving && changed(row)).map((row) => ({ ...row }));
      const result = await request();
      await loadCategories();
      rows = copy().map((row) => typed.find((t) => t.id === row.id) ?? row);
      return result;
    } catch (e) {
      error = e.message;
    } finally {
      busy = false;
    }
  }

  async function add(event) {
    event.preventDefault();
    const made = await run(() => api("/admin/categories", { method: "POST", body: fresh }));
    if (!made) return;
    fresh = { name: "", name_hi: "" };
    added?.(made.id);
  }

  function save(event, row) {
    event.preventDefault();
    run(() => api(`/admin/categories/${row.id}`, { method: "PUT", body: row }), row.id);
  }
</script>

<dialog class="editor categories" bind:this={dialog} onclose={close} aria-labelledby="categories-title">
  <header>
    <h2 id="categories-title">Categories</h2>
    <button type="button" class="text-btn" onclick={close}>Close</button>
  </header>
  <div class="reset-body">
    {#each rows as row (row.id)}
      <form class="category-row" onsubmit={(e) => save(e, row)}>
        <input bind:value={row.name} required maxlength="30" pattern={WORDS} title="A name in words" aria-label="Name" />
        <input bind:value={row.name_hi} maxlength="30" pattern={HINDI_WORDS} title="A name in words" lang="hi" aria-label="Name (Hindi)" placeholder="हिन्दी" />
        <span class="note">{count(row.id)} product{count(row.id) === 1 ? "" : "s"}</span>
        {#if changed(row)}
          <button class="btn btn-go btn-sm" disabled={busy}>Save</button>
        {:else}
          <button type="button" class="text-btn danger-text" disabled={busy || count(row.id) > 0 || rows.length === 1} title={count(row.id) ? "Move its products to another category first" : null} onclick={() => (asking = row.id)}>Delete</button>
        {/if}
        {#if asking === row.id && !changed(row)}
          <div class="category-ask" role="alert">
            <b>Delete "{row.name}" for good?</b>
            <button type="button" class="btn btn-danger btn-sm" disabled={busy} onclick={() => run(() => api(`/admin/categories/${row.id}`, { method: "DELETE" }))}>Yes, delete</button>
            <button type="button" class="btn btn-line btn-sm" onclick={() => (asking = "")}>Keep</button>
          </div>
        {/if}
      </form>
    {/each}
    <p class="note">A category can be deleted once no product is in it.</p>

    <h3>New category</h3>
    <form class="category-row" onsubmit={add}>
      <input bind:value={fresh.name} required maxlength="30" pattern={WORDS} title="A name in words" aria-label="New category name" placeholder="Name" />
      <input bind:value={fresh.name_hi} maxlength="30" pattern={HINDI_WORDS} title="A name in words" lang="hi" aria-label="New category name (Hindi)" placeholder="हिन्दी" />
      <span></span>
      <button class="btn btn-go btn-sm" disabled={busy}>Add</button>
    </form>
    {#if error}<p class="form-error" role="alert">{error}</p>{/if}
  </div>
</dialog>
