<script>
  // The mill's customers: find the one on the phone, and set them a new password.
  import RefreshButton from "./RefreshButton.svelte";
  import { api } from "../lib/api.js";

  // `customers` is null while loading. `change` runs a request, reloads, and says whether it worked.
  let { customers, change, reload, updated, error } = $props();

  const PAGE = 20;
  // No 0 and o, or 1 and l: this gets read out over the phone.
  const LETTERS = "abcdefghjkmnpqrstuvwxyz23456789";
  const random = () => Array.from(crypto.getRandomValues(new Uint8Array(8)), (n) => LETTERS[n % LETTERS.length]).join("");
  // The server refuses a password of numbers only.
  const suggest = () => {
    let made = random();
    while (/^\d+$/.test(made)) made = random();
    return made;
  };

  let search = $state("");
  let limit = $state(PAGE);
  const listed = $derived(
    (customers ?? []).filter((c) => `${c.name} ${c.phone}`.toLowerCase().includes(search.trim().toLowerCase()))
  );

  let person = $state(null);
  let password = $state("");
  let done = $state(false);
  let busy = $state(false);
  let dialog = $state();
  $effect(() => {
    if (person && dialog && !dialog.open) dialog.showModal();
  });

  const open = (customer) => {
    person = customer;
    password = suggest();
    done = false;
  };

  async function save(event) {
    event.preventDefault();
    busy = true;
    done = await change(() => api(`/admin/customers/${person.id}/password`, { method: "PUT", body: { password } }));
    busy = false;
  }
</script>

<div class="head">
  <h1>Customers</h1>
  <div class="head-tools">
    <RefreshButton {reload} {updated} />
  </div>
</div>
{#if error && !person}<p class="form-error" role="alert">{error}</p>{/if}

{#if !customers}
  {#if !error}<div class="state"><div class="loader"></div></div>{/if}
{:else if !customers.length}
  <p class="state">No customers yet.</p>
{:else}
  <div class="toolbar">
    <input type="search" bind:value={search} oninput={() => (limit = PAGE)} maxlength="120" placeholder="Search name or phone" aria-label="Search customers" />
  </div>
  {#if !listed.length}<p class="state">No customers match.</p>{/if}
  {#if listed.length}
    <ul class="order-list">
      {#each listed.slice(0, limit) as c (c.id)}
        <li class="person">
          <span>
            <b>{c.name}</b><br />
            <span class="note">{c.phone}</span>
          </span>
          <button type="button" class="btn btn-line btn-sm" aria-label="Set a new password for {c.name}" onclick={() => open(c)}>New password</button>
        </li>
      {/each}
    </ul>
    {#if listed.length > limit}
      <div class="state-line"><button type="button" class="btn btn-line" onclick={() => (limit += PAGE)}>Show more</button></div>
    {/if}
  {/if}
{/if}

{#if person}
  <dialog class="editor narrow-box" bind:this={dialog} onclose={() => (person = null)} aria-labelledby="reset-title">
    <form onsubmit={save}>
      <header>
        <h2 id="reset-title">{done ? "Password changed" : "New password"}</h2>
        <button type="button" class="text-btn" onclick={() => (person = null)}>Close</button>
      </header>
      <div class="reset-body">
        <p><b>{person.name}</b><br /><span class="note">{person.phone}</span></p>
        {#if done}
          <p>Tell them this password. It is not shown again.</p>
          <p class="secret">{password}</p>
          <p class="note">They are signed out on all devices, and can change this on their Account page.</p>
        {:else}
          <p class="note">Check it is really them: call back on <a href="tel:{person.phone}">{person.phone}</a>, the number on their account.</p>
          <label class="field"><span>New password</span><input bind:value={password} required minlength="8" maxlength="200" autocomplete="off" autocapitalize="off" spellcheck="false" /></label>
          {#if error}<p class="form-error" role="alert">{error}</p>{/if}
        {/if}
      </div>
      <footer>
        {#if done}
          <span></span>
          <button type="button" class="btn btn-go" onclick={() => (person = null)}>Done</button>
        {:else}
          <button type="button" class="text-btn" onclick={() => (password = suggest())}>Suggest another</button>
          <div class="actions">
            <button type="button" class="btn btn-line" onclick={() => (person = null)}>Cancel</button>
            <button class="btn btn-go" disabled={busy}>Set password</button>
          </div>
        {/if}
      </footer>
    </form>
  </dialog>
{/if}
