<script>
  import { digitsOnly, HINDI_WORDS, maxLines, SIZE, WORDS } from "../lib/rules.js";
  // The mill's products: find one, see its stock, show or hide it, and edit it.
  import Shot from "./Shot.svelte";
  import PhotoPicker from "./PhotoPicker.svelte";
  import RefreshButton from "./RefreshButton.svelte";
  import AdminCategories from "./AdminCategories.svelte";
  import NutritionRows from "./NutritionRows.svelte";
  import { standardBoxes, filledBoxes, typedBoxes } from "../lib/info.js";
  import { api } from "../lib/api.js";
  import { rupees, catalog } from "../lib/shop.svelte.js";

  // `products` is null while loading. `change` runs a request, reloads, and says whether it worked.
  let { products, change, reload, updated, error } = $props();

  const LOW = 10;
  const NEW = { name: "", name_hi: "", price: "", weight: "", stock: "", image: "", description: "", description_hi: "", active: true, info: {} };
  const FILTERS = $derived([
    ["all", "All", () => true],
    ...catalog.categories.map((c) => [c.id, c.name, (p) => p.category === c.id]),
    ["low", "Low stock", (p) => p.stock <= LOW],
    ["hidden", "Hidden", (p) => !p.active],
  ]);

  let filter = $state("all");
  let search = $state("");
  // A category that has just been deleted leaves its filter showing everything.
  const chosen = $derived(FILTERS.find(([key]) => key === filter) ?? FILTERS[0]);
  const matches = $derived(chosen[2]);
  const listed = $derived(
    (products ?? []).filter((p) => matches(p) && `${p.name} ${p.name_hi} ${p.weight}`.toLowerCase().includes(search.trim().toLowerCase()))
  );

  let editing = $state(null);
  // The standard text for this oil, which the boxes start with.
  const standard = $derived(standardBoxes(editing?.id));
  const own = $derived(typedBoxes(editing?.info ?? {}, standard));
  // The standard link is not offered as the source of figures the admin has changed.
  const source = $derived((own.rows || own.rows_hi) && editing?.info.source === standard.source ? "" : (editing?.info.source ?? ""));
  let managing = $state(false);
  let deleting = $state(false);
  let busy = $state("");
  let dialog = $state();
  $effect(() => {
    if (editing && dialog && !dialog.open) dialog.showModal();
  });

  const open = (product) => {
    deleting = false;
    editing = { ...product, category: product.category ?? catalog.categories[0]?.id, info: filledBoxes(product.info ?? {}, standardBoxes(product.id)), photo: "" };
  };

  async function show(product) {
    busy = product.id;
    await change(() => api(`/admin/products/${product.id}`, { method: "PUT", body: { ...product, active: !product.active } }));
    busy = "";
  }

  async function save(event) {
    event.preventDefault();
    const { id, ...rest } = editing;
    const body = { ...rest, info: typedBoxes(rest.info, standard) };
    if (await change(() => api(id ? `/admin/products/${id}` : "/admin/products", { method: id ? "PUT" : "POST", body }))) editing = null;
  }

  async function remove() {
    if (await change(() => api(`/admin/products/${editing.id}`, { method: "DELETE" }))) editing = null;
  }
</script>

<div class="head">
  <h1>Products</h1>
  <div class="head-tools">
    <RefreshButton {reload} {updated} />
    <button type="button" class="btn btn-line" disabled={!products} onclick={() => (managing = true)}>Categories</button>
    <button type="button" class="btn btn-go" onclick={() => open(NEW)}>+ Add product</button>
  </div>
</div>
{#if error && !editing}<p class="form-error" role="alert">{error}</p>{/if}

{#if !products}
  {#if !error}<div class="state"><div class="loader"></div></div>{/if}
{:else}
  <div class="toolbar">
    <div class="chips">
      {#each FILTERS as [key, label, test]}
        <button type="button" aria-pressed={chosen[0] === key} onclick={() => (filter = key)}>{label} ({products.filter(test).length})</button>
      {/each}
    </div>
    <input type="search" bind:value={search} maxlength="80" placeholder="Search products" aria-label="Search products" />
  </div>

  {#if !listed.length}<p class="state">No products match.</p>{/if}
  <ul class="stock-grid">
    {#each listed as p (p.id)}
      <li class="card item" class:off={!p.active}>
        <Shot src={p.image} category={p.category} alt="" />
        <div>
          <h3>{p.name}</h3>
          <p class="note">{p.name_hi ? `${p.name_hi} · ` : ""}{p.weight}</p>
        </div>
        <div class="item-line">
          <span class="price">{rupees(p.price)}</span>
          <span class={p.stock === 0 ? "out" : p.stock <= LOW ? "low" : "note"}>
            {p.stock === 0 ? "Out of stock" : p.stock <= LOW ? `Only ${p.stock} left` : `${p.stock} in stock`}
          </span>
        </div>
        <div class="item-line">
          <button type="button" class="toggle" role="switch" aria-checked={p.active} aria-label="Show {p.name} {p.weight} in the shop" disabled={busy === p.id} onclick={() => show(p)}>
            <i></i>{p.active ? "In shop" : "Hidden"}
          </button>
          <button type="button" class="btn btn-line btn-sm" aria-label="Edit {p.name} {p.weight}" onclick={() => open(p)}>Edit</button>
        </div>
      </li>
    {/each}
  </ul>
{/if}

{#if editing}
  <dialog class="editor" bind:this={dialog} onclose={() => (editing = null)} aria-labelledby="editor-title">
    <form onsubmit={save}>
      <header>
        <h2 id="editor-title">{editing.id ? "Edit product" : "New product"}</h2>
        <button type="button" class="text-btn" onclick={() => (editing = null)}>Close</button>
      </header>
      <div class="editor-body">
        <PhotoPicker bind:image={editing.image} bind:photo={editing.photo} category={editing.category} />
        <div class="editor-fields">
          <label class="field"><span>Name</span><input bind:value={editing.name} required maxlength="80" pattern={WORDS} title="A name in words" /></label>
          <label class="field"><span>Name (Hindi)</span><input bind:value={editing.name_hi} maxlength="80" pattern={HINDI_WORDS} title="A name in words" lang="hi" /></label>
          <div class="field">
            <span class="field-head">Category <button type="button" class="text-btn" onclick={() => (managing = true)}>+ New</button></span>
            <select bind:value={editing.category} aria-label="Category">
              {#each catalog.categories as c (c.id)}<option value={c.id}>{c.name}</option>{/each}
            </select>
          </div>
          <label class="field"><span>Size</span><input bind:value={editing.weight} required maxlength="30" pattern={SIZE} title="A number above zero, such as 1 L or 500 g" placeholder="1 L, 5 kg" /></label>
          <label class="field"><span>Price (₹)</span><input type="number" bind:value={editing.price} required min="1" max="100000" step="1" inputmode="numeric" {...digitsOnly} /></label>
          <label class="field"><span>Stock</span><input type="number" bind:value={editing.stock} required min="0" max="100000" step="1" inputmode="numeric" {...digitsOnly} /></label>
          <label class="field wide"><span>Description</span><textarea bind:value={editing.description} maxlength="600"></textarea><small class="count">{(editing.description ?? "").length} / 600</small></label>
          <label class="field wide"><span>Description (Hindi)</span><textarea bind:value={editing.description_hi} maxlength="600" lang="hi"></textarea><small class="count">{(editing.description_hi ?? "").length} / 600</small></label>
          <label class="tick wide"><input type="checkbox" bind:checked={editing.active} /> Show in the shop</label>

          <h3 class="wide">Nutrition and good to know <span class="note">(optional)</span></h3>
          <p class="note wide">
            {standard.rows ? "These start with the standard text for this oil. Change only what differs." : "An empty box is not shown."}
            Say what the food contains, not what it cures (FSSAI rule).
          </p>
          <NutritionRows bind:english={editing.info.rows} bind:hindi={editing.info.rows_hi} />
          {#each [["", ""], ["_hi", " (Hindi)"]] as [end, language]}
            <label class="field"><span>Nutrition is per{language}</span><input bind:value={editing.info[`basis${end}`]} maxlength="40" lang={end ? "hi" : null} placeholder={end ? "प्रति 100 ग्राम" : "Per 100 g"} /></label>
            <label class="field wide"><span>Best for{language}</span><input bind:value={editing.info[`uses${end}`]} maxlength="200" lang={end ? "hi" : null} /></label>
            <label class="field wide"><span>Good to know{language}, one point per line</span><textarea bind:value={editing.info[`points${end}`]} maxlength="600" lang={end ? "hi" : null} use:maxLines={6}></textarea><small class="count">{(editing.info[`points${end}`] ?? "").length} / 600</small></label>
            <label class="field wide"><span>Please note{language} (allergy or storage)</span><textarea bind:value={editing.info[`note${end}`]} maxlength="400" lang={end ? "hi" : null}></textarea><small class="count">{(editing.info[`note${end}`] ?? "").length} / 400</small></label>
          {/each}
          <label class="field wide"><span>Source link (optional)</span><input type="url" value={source} oninput={(event) => (editing.info.source = event.currentTarget.value)} maxlength="300" placeholder="https://" pattern="https://.*" /><small>Customers see it as a Source link under the nutrition table.</small></label>
        </div>
      </div>
      {#if error}<p class="form-error editor-error" role="alert">{error}</p>{/if}
      <footer>
        {#if deleting}
          <span><b>Delete for good?</b></span>
          <div class="actions">
            <button type="button" class="btn btn-danger" onclick={remove}>Yes, delete</button>
            <button type="button" class="btn btn-line" onclick={() => (deleting = false)}>Keep</button>
          </div>
        {:else}
          {#if editing.ordered}
            <span class="note">In {editing.ordered} order{editing.ordered === 1 ? "" : "s"}, so it can't be deleted. Untick "Show in the shop" to hide it.</span>
          {:else if editing.id}
            <button type="button" class="text-btn danger-text" onclick={() => (deleting = true)}>Delete product</button>
          {:else}
            <span></span>
          {/if}
          <div class="actions">
            <button type="button" class="btn btn-line" onclick={() => (editing = null)}>Cancel</button>
            <button class="btn btn-go">Save</button>
          </div>
        {/if}
      </footer>
    </form>
  </dialog>
{/if}

{#if managing}
  <AdminCategories {products} close={() => (managing = false)} added={(id) => editing && (editing.category = id)} />
{/if}
