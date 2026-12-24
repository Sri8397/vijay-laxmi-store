<!-- Original illustration: the delivery cart arriving at the mill, past mustard
     fields, with the grinding wheel turning. -->
<script>
  // The cart sets off when the scene scrolls into view, so the arrival is not missed.
  let seen = $state(false);
  function watch(node) {
    const observer = new IntersectionObserver(
      ([entry]) => {
        if (entry.isIntersecting) {
          seen = true;
          observer.disconnect();
        }
      },
      { threshold: 0.4 }
    );
    observer.observe(node);
    return { destroy: () => observer.disconnect() };
  }
</script>

<div class="scene" class:seen use:watch aria-hidden="true">
  <svg viewBox="0 0 1440 330" preserveAspectRatio="xMidYMax slice">
    <circle class="sun" cx="1160" cy="80" r="52" />
    <g class="cloud">
      <path class="far" d="M150 84h120a24 24 0 0 0-30-22 34 34 0 0 0-62-4 26 26 0 0 0-28 26Z" />
    </g>
    <g class="cloud slow">
      <path class="far" d="M880 62h96a20 20 0 0 0-25-18 28 28 0 0 0-50-2 20 20 0 0 0-21 20Z" />
    </g>
    <path class="far" d="M0 230 140 150l130 60 160-96 170 104 140-66 180 90 170-118 160 100 100-50 90 40v116H0Z" />

    <!-- houses -->
    {#each [60, 172, 1180, 1290] as x, i}
      <path class="mid" d="M{x} 262v-{58 + (i % 2) * 14}l46-34 46 34v{58 + (i % 2) * 14}Z" />
      <rect class="window" x={x + 18} y="222" width="18" height="18" rx="2" />
      <rect class="window" x={x + 56} y="222" width="18" height="18" rx="2" />
    {/each}

    <!-- trees -->
    {#each [310, 352, 980, 1122, 1400] as x, i}
      <rect class="near" x={x - 3} y="220" width="6" height="40" />
      <circle class={i % 2 ? "near" : "mid"} cx={x} cy="212" r={i % 2 ? 19 : 26} />
    {/each}

    <!-- the mill -->
    <path class="mid" d="M470 262V128l150-62 150 62v134Z" />
    <path class="near" d="M456 134 620 62l164 72-7 14-157-68-157 68Z" />
    <path class="mid" d="M712 98V46h26v64Z" />
    <g class="smoke">
      {#each [0, 1, 2] as i}<circle class="far" cx="726" cy="34" r="11" style="animation-delay: {i}s" />{/each}
    </g>
    <rect class="signboard" x="532" y="134" width="176" height="36" rx="5" />
    <text x="620" y="160">विजय लक्ष्मी</text>
    <rect class="window" x="494" y="190" width="40" height="40" rx="3" />
    <rect class="window" x="706" y="190" width="40" height="40" rx="3" />
    <path class="door" d="M590 262v-60a30 30 0 0 1 60 0v60Z" />

    <!-- grinding wheel -->
    <g class="wheel">
      <circle cx="848" cy="214" r="46" class="stone" />
      <path d="M848 172v84M806 214h84M818 184l60 60M878 184l-60 60" />
      <circle cx="848" cy="214" r="9" class="hub" />
    </g>

    <!-- sacks and oil bottles -->
    <path class="sack" d="M404 262c-8-22 0-40 14-46l-6-12h30l-6 12c14 6 22 24 14 46Z" />
    <path class="sack" d="M444 262c-6-18 0-30 11-35l-5-9h24l-5 9c11 5 17 17 11 35Z" />
    {#each [786, 908, 932] as x}
      <path class="bottle" d="M{x} 262v-32l5-7v-9h8v9l5 7v32Z" />
    {/each}

    <!-- mustard field and road -->
    <rect class="field" y="258" width="1440" height="22" />
    {#each Array(72) as _, i}
      <circle class="flower" cx={i * 20 + 8} cy={i % 3 ? 259 : 266} r={i % 2 ? 4 : 5.5} />
    {/each}
    <rect class="road" y="280" width="1440" height="50" />
    <path class="lane" d="M0 306h1440" />

    <!-- delivery cart -->
    <g class="cart">
      <path class="beam" d="M186 282 330 252v62Z" />
      <rect x="0" y="244" width="112" height="56" rx="7" class="box" />
      <path class="drop" d="M56 255s13 15 13 23a13 13 0 0 1-26 0c0-8 13-23 13-23Z" />
      <path class="box" d="M118 258h38l30 26v16h-68Z" />
      <path class="glass" d="M128 265h26l16 16h-42Z" />
      <circle class="tyre" cx="30" cy="300" r="14" /><circle class="tyre" cx="156" cy="300" r="14" />
      <circle class="hubcap" cx="30" cy="300" r="4" /><circle class="hubcap" cx="156" cy="300" r="4" />
    </g>
  </svg>
</div>

<style>
  .scene { margin-top: 3rem; }
  .scene:not(.seen) .cart { animation-play-state: paused; }
  svg { display: block; width: 100%; height: clamp(190px, 23vw, 340px); }
  .far { fill: #f1e9da; }
  .mid { fill: #ded0b8; }
  .near { fill: #c2ad8d; }
  .sun { fill: #f2b705; }
  .window, .glass { fill: #fff; }
  .door, .tyre, .signboard { fill: #221b16; }
  text { fill: #f2b705; font: 800 24px var(--font); text-anchor: middle; }
  .stone { fill: #ded0b8; stroke: #221b16; stroke-width: 7; }
  .wheel path { stroke: #221b16; stroke-width: 4; }
  .hub, .hubcap { fill: #f2b705; }
  .sack { fill: #c99a5b; stroke: #221b16; stroke-width: 3; }
  .bottle { fill: #e79a12; stroke: #221b16; stroke-width: 2.5; }
  .field { fill: #7d9a4a; }
  .flower { fill: #f2b705; }
  .road { fill: #8c7a70; }
  .lane { stroke: #fbf8f2; stroke-width: 3; stroke-dasharray: 26 22; }
  .box { fill: #fff; stroke: #221b16; stroke-width: 3; }
  .drop { fill: #e0a100; }
  .beam { fill: #ffe9a3; opacity: 0; }

  .cart { transform: translateX(1000px); animation: arrive 2.6s cubic-bezier(0.16, 0.7, 0.2, 1) both; }
  @keyframes arrive { from { transform: translateX(-260px); } to { transform: translateX(1000px); } }
  @media (max-width: 46rem) {
    .cart { transform: translateX(840px); animation-name: arrive-narrow; }
  }
  @keyframes arrive-narrow { from { transform: translateX(200px); } to { transform: translateX(840px); } }
  .wheel { transform-origin: 848px 214px; animation: turn 9s linear infinite; }
  @keyframes turn { to { transform: rotate(360deg); } }
  .smoke circle { transform-box: fill-box; transform-origin: center; animation: puff 3s linear infinite; opacity: 0; }
  @keyframes puff { from { opacity: 0.95; transform: translate(0, 0) scale(0.6); } to { opacity: 0; transform: translate(34px, -30px) scale(1.8); } }
  .cloud { animation: drift 16s ease-in-out infinite alternate; }
  .cloud.slow { animation-duration: 24s; }
  @keyframes drift { to { transform: translateX(70px); } }

  /* After dark: moon, lit windows and headlight. */
  :global([data-theme="dark"]) .far { fill: #161616; }
  :global([data-theme="dark"]) .mid { fill: #222; }
  :global([data-theme="dark"]) .near { fill: #303030; }
  :global([data-theme="dark"]) .sun { fill: #f4f1d8; }
  :global([data-theme="dark"]) .window { fill: #ffd65c; }
  :global([data-theme="dark"]) :is(.door, .signboard) { fill: #3a3a3a; }
  :global([data-theme="dark"]) .stone { fill: #222; stroke: #5a5a5a; }
  :global([data-theme="dark"]) .wheel path { stroke: #5a5a5a; }
  :global([data-theme="dark"]) :is(.sack, .bottle) { filter: brightness(0.55); }
  :global([data-theme="dark"]) .field { fill: #25301a; }
  :global([data-theme="dark"]) .flower { fill: #8f721c; }
  :global([data-theme="dark"]) .road { fill: #1c1c1c; }
  :global([data-theme="dark"]) .lane { stroke: #555; }
  :global([data-theme="dark"]) .beam { opacity: 0.45; }
</style>
