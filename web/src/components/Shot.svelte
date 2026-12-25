<script>
  // A product photo, with a drawing when there is none or it will not load.
  let { src = "", category = "oil", alt = "", contain = false } = $props();
  let failed = $state("");

  const ART = {
    oil: "M22 4h16v12l8 12v64a6 6 0 0 1-6 6H20a6 6 0 0 1-6-6V28l8-12Z",
    flour: "M18 8h24l-5 14c14 8 21 34 18 62q-1 12-12 12H17Q6 96 5 84C2 56 9 30 23 22Z",
    spice: "M5 50h50c0 24-9 40-25 40S5 74 5 50Zm9-4c2-20 30-20 32 0Z",
  };
</script>

<div class="shot" class:contain={contain || src.includes("emergentagent") || src.startsWith("/products/") || src.startsWith("/photos/") || src.startsWith("data:")}>
  {#if src && failed !== src}
    <img {src} {alt} loading="lazy" referrerpolicy="no-referrer" onerror={() => (failed = src)} />
  {:else}
    <svg viewBox="0 0 60 100" role="img" aria-label={alt}>
      <path d={ART[category] ?? ART.oil} fill="#ffc813" stroke="#3a1410" stroke-width="3" />
    </svg>
  {/if}
</div>
