<script>
  // Fetches again, and says so: the arrow turns, then the time of the last update shows.
  // `reload` returns a promise; `updated` is when the data on screen was fetched.
  let { reload, updated } = $props();
  let busy = $state(false);

  async function run() {
    busy = true;
    // Long enough to be seen, however quick the answer.
    await Promise.all([reload(), new Promise((done) => setTimeout(done, 600))]);
    busy = false;
  }
</script>

<div class="refresh">
  <span class="note" role="status">
    {busy ? "Refreshing…" : updated ? `Updated ${updated.toLocaleTimeString("en-IN", { hour: "numeric", minute: "2-digit", second: "2-digit" })}` : ""}
  </span>
  <button type="button" class="btn btn-line" onclick={run} disabled={busy}>
    <svg class:spin={busy} width="18" height="18" viewBox="0 0 24 24" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
      <path d="M20 11a8 8 0 1 0-2.3 5.7M20 4v7h-7" />
    </svg>
    Refresh
  </button>
</div>
