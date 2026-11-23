/**
 * Motion helpers shared by the pages: count-up numbers, scroll reveal,
 * the departure-board PNR and the animated route map on the home page.
 * Everything is plain CSS animation driven from here; the keyframes live in
 * css/styles.css ("Motion" section). When the visitor asks the system for
 * reduced motion, every helper jumps straight to the final state.
 */
const Motion = (() => {
  const reduced = window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;

  // The plane from the logo, pointing right (viewBox 0 0 100 40).
  const PLANE_PATH = "M96 20 Q95 17.5 88 17.5 L66 17.5 L46 3 L39 3 L52 17.5 L20 17.5 L11 9 L6 9 L10 17.5 L8 20 L10 22.5 L6 31 L11 31 L20 22.5 L52 22.5 L39 37 L46 37 L66 22.5 L88 22.5 Q95 22.5 96 20 Z";

  function planeSvg(width, fill, knock) {
    const height = Math.round(width * 0.4);
    return `<svg viewBox="0 0 100 40" width="${width}" height="${height}" aria-hidden="true">` +
      `<path d="${PLANE_PATH}" fill="${fill}"${knock ? ` stroke="${knock}" stroke-width="6" paint-order="stroke"` : ""}></path></svg>`;
  }

  /** Counts the text of `el` from `from` to `to`; `format` turns a number into text. */
  function countUp(el, to, { from = 0, duration = 900, delay = 0, format = n => String(Math.round(n)) } = {}) {
    if (!el) return;
    if (el._countRaf) cancelAnimationFrame(el._countRaf);
    if (reduced || from === to) {
      el.textContent = format(to);
      return;
    }
    const start = performance.now() + delay;
    const step = now => {
      const t = Math.min(1, Math.max(0, (now - start) / duration));
      const eased = 1 - Math.pow(1 - t, 3);
      el.textContent = format(from + (to - from) * eased);
      if (t < 1) el._countRaf = requestAnimationFrame(step);
    };
    el.textContent = format(from);
    el._countRaf = requestAnimationFrame(step);
  }

  /** Adds `is-visible` to every `.reveal` element under `root` once it scrolls into view. */
  function reveal(root = document) {
    const items = root.querySelectorAll(".reveal:not(.is-visible)");
    if (reduced || !("IntersectionObserver" in window)) {
      items.forEach(el => el.classList.add("is-visible"));
      return;
    }
    const observer = new IntersectionObserver(entries => {
      entries.forEach(entry => {
        if (entry.isIntersecting) {
          entry.target.classList.add("is-visible");
          observer.unobserve(entry.target);
        }
      });
    }, { threshold: 0.15 });
    items.forEach(el => observer.observe(el));
  }

  /**
   * Shows `text` in `container` as departure-board tiles: each tile shuffles
   * through letters and settles from left to right.
   */
  function flapBoard(container, text, { startDelay = 600, step = 180 } = {}) {
    if (!container) return;
    const target = String(text).toUpperCase().split("");
    const pool = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    container.setAttribute("role", "img");
    container.setAttribute("aria-label", `Booking reference ${target.join("")}`);
    container.innerHTML = target.map(() => `<span class="flap-tile" aria-hidden="true"></span>`).join("");
    const tiles = [...container.children];
    if (reduced) {
      tiles.forEach((tile, i) => { tile.textContent = target[i]; tile.classList.add("is-set"); });
      return;
    }
    const begin = performance.now();
    const timer = setInterval(() => {
      const elapsed = performance.now() - begin;
      let settled = 0;
      tiles.forEach((tile, i) => {
        if (elapsed > startDelay + i * step) {
          if (!tile.classList.contains("is-set")) {
            tile.textContent = target[i];
            tile.classList.add("is-set");
          }
          settled++;
        } else {
          tile.textContent = pool[Math.floor(Math.random() * pool.length)];
        }
      });
      if (settled === tiles.length) clearInterval(timer);
    }, 60);
  }

  // Approximate map positions (px in a 600 x 320 box) for the airports in the test data.
  const MAP_POINTS = {
    SEA: [34, 41], LAX: [75, 219], DEN: [221, 140], ORD: [399, 112], ATL: [436, 223],
    JFK: [548, 131], DFW: [302, 233], IAH: [320, 271], AUS: [295, 268], SAT: [286, 277]
  };
  // Label offset from the dot and text alignment, so the close Texas airports stay readable.
  const MAP_LABELS = {
    SEA: [10, 4, "start"], LAX: [0, 20, "middle"], DEN: [0, -12, "middle"], ORD: [0, -12, "middle"],
    ATL: [0, 21, "middle"], JFK: [0, -12, "middle"], DFW: [-10, -8, "end"], IAH: [11, 5, "start"],
    AUS: [-10, -6, "end"], SAT: [-9, 16, "end"]
  };
  // Nonstop routes of the network (each flown in both directions), hubs first.
  const MAP_ROUTES = [
    ["IAH", "ATL"], ["IAH", "AUS"], ["DFW", "DEN"], ["IAH", "DFW"], ["DFW", "JFK"], ["DFW", "LAX"],
    ["DFW", "SAT"], ["DFW", "SEA"], ["IAH", "JFK"], ["IAH", "LAX"], ["IAH", "ORD"]
  ];
  const HUBS = ["IAH", "DFW"];

  function arcPath([x0, y0], [x2, y2]) {
    const dx = x2 - x0, dy = y2 - y0;
    const length = Math.hypot(dx, dy);
    let nx = -dy / length, ny = dx / length;
    if (ny > 0) { nx = -nx; ny = -ny; } // bow every arc upwards
    const cx = (x0 + x2) / 2 + nx * 0.22 * length;
    const cy = (y0 + y2) / 2 + ny * 0.22 * length;
    return { d: `M${x0} ${y0} Q${cx.toFixed(1)} ${cy.toFixed(1)} ${x2} ${y2}`, length };
  }

  /**
   * Draws the route network into `container` (a 600 x 320 box): arcs draw in,
   * airports pop up, hubs pulse and planes fly the longest routes on a loop.
   * Only airports listed by GET /airports are drawn.
   */
  function routeMap(container, airportCodes) {
    if (!container) return;
    const known = new Set(airportCodes.filter(code => MAP_POINTS[code]));
    const routes = MAP_ROUTES.filter(([a, b]) => known.has(a) && known.has(b)).map(([a, b]) => ({ a, b, ...arcPath(MAP_POINTS[a], MAP_POINTS[b]) }));

    const arcs = routes.map((r, i) =>
      `<path class="map-arc" d="${r.d}" pathLength="1" style="animation-delay:${(0.6 + i * 0.12).toFixed(2)}s"></path>`).join("");
    const pings = HUBS.filter(h => known.has(h)).map((h, i) =>
      `<circle class="map-ping" cx="${MAP_POINTS[h][0]}" cy="${MAP_POINTS[h][1]}" r="6" style="animation-delay:${i * 1.3}s"></circle>`).join("");
    const dots = [...known].map((code, i) => {
      const [x, y] = MAP_POINTS[code];
      const [lx, ly, anchor] = MAP_LABELS[code];
      const hub = HUBS.includes(code);
      return `<circle class="map-dot${hub ? " is-hub" : ""}" cx="${x}" cy="${y}" r="${hub ? 6 : 4.5}" style="animation-delay:${(0.2 + i * 0.06).toFixed(2)}s"></circle>` +
        `<text class="map-label${hub ? " is-hub" : ""}" x="${x + lx}" y="${y + ly}" text-anchor="${anchor}">${code}</text>`;
    }).join("");

    // Planes fly the six longest routes, out from the hub.
    const planes = [...routes].sort((p, q) => q.length - p.length).slice(0, 6).map((r, i) =>
      `<div class="map-plane" style="offset-path:path('${r.d}');animation-delay:${(2.2 + i * 1.2).toFixed(1)}s;animation-duration:${Math.round(5 + r.length / 80)}s">${planeSvg(24, "#FFFFFF", "#1C1B19")}</div>`).join("");

    container.innerHTML =
      `<svg class="map-svg" viewBox="0 0 600 320" width="600" height="320" aria-hidden="true">` +
      `<defs><pattern id="map-grid" width="16" height="16" patternUnits="userSpaceOnUse"><circle cx="2" cy="2" r="1.2" fill="#34322E"></circle></pattern></defs>` +
      `<rect width="600" height="320" fill="url(#map-grid)"></rect>${arcs}${pings}${dots}</svg>${reduced ? "" : planes}`;
  }

  return { reduced, PLANE_PATH, planeSvg, countUp, reveal, flapBoard, routeMap };
})();

window.Motion = Motion;
