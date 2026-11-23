/**
 * Home Page Logic: Airport autocomplete, popular routes, and search validation
 * Fully adheres to API.md and frontend/CLAUDE.md
 */

document.addEventListener("DOMContentLoaded", async () => {
  let airportList = [];

  const originInput = document.getElementById("origin-input");
  const originCode = document.getElementById("origin-code");
  const originSuggestions = document.getElementById("origin-suggestions");

  const destInput = document.getElementById("destination-input");
  const destCode = document.getElementById("destination-code");
  const destSuggestions = document.getElementById("destination-suggestions");

  const swapBtn = document.getElementById("swap-airports-btn");
  const depDateInput = document.getElementById("departure-date");
  const returnDateInput = document.getElementById("return-date");
  const returnContainer = document.getElementById("return-date-container");
  const tripTypeRadios = document.querySelectorAll('input[name="tripType"]');
  const searchForm = document.getElementById("flight-search-form");

  // 1. Set default dates using Texas Central Time today
  const todayStr = Utils.getTodayStr(1);
  const nextWeekStr = Utils.getTodayStr(5);
  depDateInput.min = Utils.getTodayStr(0);
  depDateInput.value = todayStr;
  returnDateInput.min = todayStr;
  returnDateInput.value = nextWeekStr;

  depDateInput.addEventListener("change", () => {
    returnDateInput.min = depDateInput.value;
    if (returnDateInput.value && returnDateInput.value < depDateInput.value) {
      returnDateInput.value = depDateInput.value;
    }
  });

  // 2. Handle Trip Type Toggle (the white thumb slides under the chosen option)
  const tripToggle = document.getElementById("trip-toggle");
  tripTypeRadios.forEach(radio => {
    radio.addEventListener("change", () => {
      if (tripToggle) tripToggle.classList.toggle("is-oneway", radio.value === "ONE_WAY");
      if (radio.value === "ONE_WAY") {
        returnContainer.style.display = "none";
        returnDateInput.removeAttribute("required");
      } else {
        returnContainer.style.display = "block";
        returnDateInput.setAttribute("required", "required");
      }
    });
  });

  // 3. Fetch Airports from API
  try {
    airportList = await Api.request("/airports");
  } catch (err) {
    console.error("Could not load airports from backend", err);
    Utils.showAlert("#search-alert-box", err, "danger");
    airportList = [];
  }

  // Setup Autocomplete
  setupAutocomplete(originInput, originCode, originSuggestions, () => airportList);
  setupAutocomplete(destInput, destCode, destSuggestions, () => airportList);

  // Hero: airport count and the animated route network
  if (airportList.length > 0) {
    document.getElementById("hero-chip-text").textContent = `Houston and Dallas hubs, ${airportList.length} US airports`;
  }
  Motion.routeMap(document.getElementById("route-map"), airportList.map(a => a.code));

  // Plane on the Search button
  document.getElementById("search-btn-plane").innerHTML = Motion.planeSvg(30, "#FFFFFF");

  // Tabs of the search panel: Book a flight / Check in / My trips
  setupSearchTabs();
  Motion.reveal();

  // 4. Swap button (spins half a turn on every swap)
  let swapTurns = 0;
  if (swapBtn) {
    swapBtn.addEventListener("click", () => {
      swapTurns += 1;
      swapBtn.style.transform = `rotate(${swapTurns * 180}deg)`;
      const tempVal = originInput.value;
      const tempCode = originCode.value;
      originInput.value = destInput.value;
      originCode.value = destCode.value;
      destInput.value = tempVal;
      destCode.value = tempCode;
    });
  }

  // 5. Load Popular Routes
  loadPopularRoutes();

  // 6. Handle Form Submit
  searchForm.addEventListener("submit", (e) => {
    e.preventDefault();
    Utils.clearAlert("#search-alert-box");

    const origin = originCode.value;
    const dest = destCode.value;
    const depDate = depDateInput.value;
    const tripType = document.querySelector('input[name="tripType"]:checked').value;
    const returnDate = tripType === "ROUND_TRIP" ? returnDateInput.value : "";
    const passengers = document.getElementById("passengers-count").value;

    if (!origin) {
      Utils.showAlert("#search-alert-box", "Please select a valid origin airport from the list.");
      originInput.focus();
      return;
    }

    if (!dest) {
      Utils.showAlert("#search-alert-box", "Please select a valid destination airport from the list.");
      destInput.focus();
      return;
    }

    if (origin === dest) {
      Utils.showAlert("#search-alert-box", "Origin and destination airports cannot be the same.");
      return;
    }

    // Build URL according to API.md: from, to, date, passengers
    const query = new URLSearchParams({
      from: origin,
      to: dest,
      date: depDate,
      passengers: passengers,
      tripType: tripType
    });

    if (tripType === "ROUND_TRIP" && returnDate) {
      query.set("returnDate", returnDate);
    }

    window.location.href = `search-results.html?${query.toString()}`;
  });

  // Autocomplete logic
  function setupAutocomplete(input, codeInput, suggestionBox, getAirportsFn) {
    let activeIndex = -1;

    input.addEventListener("input", () => {
      const query = input.value.trim().toLowerCase();
      codeInput.value = ""; // clear hidden code until an airport is selected
      activeIndex = -1;

      if (!query || query.length < 1) {
        suggestionBox.innerHTML = "";
        suggestionBox.classList.add("d-none");
        return;
      }

      const list = getAirportsFn();
      const filtered = list.filter(a =>
        (a.city && a.city.toLowerCase().includes(query)) ||
        (a.code && a.code.toLowerCase().includes(query)) ||
        (a.name && a.name.toLowerCase().includes(query))
      );

      if (filtered.length === 0) {
        suggestionBox.innerHTML = `<div class="list-group-item text-muted small py-2">No matching airports found</div>`;
        suggestionBox.classList.remove("d-none");
        return;
      }

      suggestionBox.innerHTML = filtered.map((a, idx) => `
        <button type="button" class="list-group-item list-group-item-action py-2 suggestion-item" data-code="${a.code}" data-display="${Utils.escapeHtml(a.city)} - ${a.code}">
          <div class="d-flex justify-content-between align-items-center">
            <div>
              <span class="fw-semibold text-dark">${Utils.escapeHtml(a.city)}</span>
              <small class="text-muted d-block" style="font-size: 0.75rem;">${Utils.escapeHtml(a.name)}</small>
            </div>
            <span class="badge bg-light text-secondary border font-monospace">${a.code}</span>
          </div>
        </button>
      `).join("");
      suggestionBox.classList.remove("d-none");
    });

    // Item selection
    suggestionBox.addEventListener("click", (e) => {
      const item = e.target.closest(".suggestion-item");
      if (!item) return;
      input.value = item.dataset.display;
      codeInput.value = item.dataset.code;
      suggestionBox.classList.add("d-none");
    });

    // Close on click outside
    document.addEventListener("click", (e) => {
      if (!input.contains(e.target) && !suggestionBox.contains(e.target)) {
        suggestionBox.classList.add("d-none");
      }
    });
  }

  async function loadPopularRoutes() {
    const container = document.getElementById("popular-routes-container");
    let routes;
    try {
      routes = await Api.request("/routes/popular");
    } catch (err) {
      console.error("Popular routes error", err);
      container.innerHTML = `<div class="col-12 text-center text-muted py-3"><small>Popular routes currently unavailable</small></div>`;
      return;
    }
    if (!Array.isArray(routes) || routes.length === 0) {
      container.innerHTML = `<div class="col-12 text-center text-muted py-3">No popular routes available</div>`;
      return;
    }

    // Lowest fare with free seats on each route, from tomorrow's real search results
    const tomorrow = Utils.getTodayStr(1);
    const lowestFares = await Promise.all(routes.map(async r => {
      try {
        const q = new URLSearchParams({ from: r.from, to: r.to, date: tomorrow, passengers: 1 });
        const flights = await Api.request(`/flights/search?${q.toString()}`);
        const fares = (flights || []).flatMap(f => (f.cabins || []).filter(c => !c.soldOut).map(c => c.fare));
        return fares.length ? Math.min(...fares) : null;
      } catch {
        return null;
      }
    }));

    container.innerHTML = routes.map((r, i) => `
      <div class="col-md-6 col-lg-3 reveal" style="--d: ${(i * 0.1).toFixed(1)}s;">
        <button type="button" class="route-card"
                data-from="${Utils.escapeHtml(r.from)}" data-from-city="${Utils.escapeHtml(r.fromCity)}"
                data-to="${Utils.escapeHtml(r.to)}" data-to-city="${Utils.escapeHtml(r.toCity)}"
                aria-label="Search ${Utils.escapeHtml(r.fromCity)} to ${Utils.escapeHtml(r.toCity)}">
          <span class="d-flex justify-content-between align-items-center w-100">
            <span class="sold-chip"><i class="bi bi-graph-up-arrow"></i>${Number(r.ticketsSold)} sold</span>
            <span class="small text-muted">${Utils.escapeHtml(r.fromCity)} to ${Utils.escapeHtml(r.toCity)}</span>
          </span>
          <span class="route-codes w-100">
            <span>${Utils.escapeHtml(r.from)}</span>
            <span class="route-track" aria-hidden="true"><span class="mini-plane">${Motion.planeSvg(26, "#F47B20", "#FFFFFF")}</span></span>
            <span>${Utils.escapeHtml(r.to)}</span>
          </span>
          <span class="d-flex justify-content-between align-items-baseline w-100 pt-2 border-top">
            ${lowestFares[i] !== null
              ? `<span class="small text-muted">from <strong class="fs-4 fw-bold text-dark">${Utils.formatCurrency(lowestFares[i])}</strong></span>`
              : `<span class="small text-muted">See fares</span>`}
            <span class="small fw-bold text-shsu">Search this route</span>
          </span>
        </button>
      </div>
    `).join("");

    container.querySelectorAll(".route-card").forEach(card => {
      card.addEventListener("click", () => selectPopularRoute(card.dataset.from, card.dataset.fromCity, card.dataset.to, card.dataset.toCity));
    });
    Motion.reveal(container);

    // Hero: the lowest of these fares, counting up
    const known = lowestFares.filter(f => f !== null);
    if (known.length > 0) {
      const lowest = Math.min(...known);
      document.getElementById("hero-fare").classList.remove("d-none");
      Motion.countUp(document.getElementById("hero-fare-amount"), lowest, {
        delay: 300,
        format: n => "$" + Math.round(n).toLocaleString("en-US")
      });
    }
  }

  // Fills the search form with a popular route
  function selectPopularRoute(origAirportCode, origCity, destAirportCode, destCity) {
    originInput.value = `${origCity} - ${origAirportCode}`;
    originCode.value = origAirportCode;
    destInput.value = `${destCity} - ${destAirportCode}`;
    destCode.value = destAirportCode;
    showTab("tab-book");
    window.scrollTo({ top: 0, behavior: "smooth" });
  }

  // Search panel tabs, with the sliding orange indicator and arrow-key support
  function setupSearchTabs() {
    const tabs = [...document.querySelectorAll(".search-tab")];
    tabs.forEach((tab, i) => {
      tab.addEventListener("click", () => showTab(tab.id));
      tab.addEventListener("keydown", e => {
        if (e.key !== "ArrowRight" && e.key !== "ArrowLeft") return;
        const next = tabs[(i + (e.key === "ArrowRight" ? 1 : tabs.length - 1)) % tabs.length];
        showTab(next.id);
        next.focus();
      });
    });
    moveIndicator();
    window.addEventListener("resize", moveIndicator);
  }

  function showTab(tabId) {
    document.querySelectorAll(".search-tab").forEach(tab => {
      const on = tab.id === tabId;
      tab.classList.toggle("active", on);
      tab.setAttribute("aria-selected", on ? "true" : "false");
      tab.tabIndex = on ? 0 : -1;
      document.getElementById(tab.getAttribute("aria-controls")).classList.toggle("d-none", !on);
    });
    moveIndicator();
  }

  function moveIndicator() {
    const active = document.querySelector(".search-tab.active");
    const indicator = document.getElementById("tab-indicator");
    if (!active || !indicator) return;
    indicator.style.left = `${active.offsetLeft}px`;
    indicator.style.width = `${active.offsetWidth}px`;
  }
});
