<script>
  import { theme, toggleTheme } from "../lib/theme.svelte.js";
</script>

<!-- A little stretch of road: the delivery cart drives from day to night and back. -->
<button class="theme-switch" type="button" role="switch" aria-checked={theme.dark} aria-label="Dark mode" title={theme.dark ? "Switch to day" : "Switch to night"} onclick={toggleTheme}>
  <svg viewBox="0 0 84 36" aria-hidden="true">
    <rect class="sky" x="1.5" y="1.5" width="81" height="33" rx="16.5" />
    <circle class="sun" cx="63" cy="14" r="6" fill="#f2b705" stroke="#221b16" stroke-width="1.5" />
    <g class="moon">
      <path d="M22 7a8 8 0 1 0 6 13 7 7 0 0 1-6-13Z" fill="#f4f1d8" />
      <path d="M10 9h2m-1-1v2M34 8h2m-1-1v2M9 20h2m-1-1v2" stroke="#fff" stroke-width="1" stroke-linecap="round" />
    </g>
    <path class="road" d="M8 30h68" stroke-width="2" stroke-linecap="round" />
    <g class="cart">
      <path class="beam" d="M36 22 54 17v12Z" fill="#ffe9a3" />
      <path class="body" d="M9 13h15v12H9Zm17 4h6l4 5v3H26Z" />
      <path d="M11 16h11v4H11Z" fill="#f2b705" />
      <circle class="wheel" cx="14" cy="26.5" r="3.5" />
      <circle class="wheel" cx="31" cy="26.5" r="3.5" />
    </g>
  </svg>
</button>

<style>
  .theme-switch { flex: none; width: 84px; height: 36px; padding: 0; background: none; border: 0; border-radius: 18px; }
  svg { display: block; width: 100%; height: 100%; overflow: hidden; }
  .sky { fill: #e4f3fb; stroke: #221b16; stroke-width: 2; transition: fill 0.45s; }
  .road { stroke: #221b16; transition: stroke 0.45s; }
  .body { fill: #221b16; transition: fill 0.45s; }
  .wheel { fill: #221b16; stroke: #fff; stroke-width: 1.2; }
  .cart { transition: transform 0.6s cubic-bezier(0.45, 0, 0.2, 1); }
  .sun, .moon, .beam { transition: opacity 0.45s; }
  .moon, .beam { opacity: 0; }

  [aria-checked="true"] .sky { fill: #000; stroke: #404040; }
  [aria-checked="true"] .road { stroke: #8a8a8a; }
  [aria-checked="true"] .body { fill: #7a7a7a; }
  [aria-checked="true"] .cart { transform: translateX(24px); }
  [aria-checked="true"] .sun { opacity: 0; }
  [aria-checked="true"] .moon { opacity: 1; }
  [aria-checked="true"] .beam { opacity: 0.75; }
  /* Narrow phones: keep the header buttons on the same row as the name. */
  @media (max-width: 46rem) {
    .theme-switch { width: 68px; height: 30px; }
  }
</style>
