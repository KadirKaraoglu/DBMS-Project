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

  // 2. Handle Trip Type Toggle
  tripTypeRadios.forEach(radio => {
    radio.addEventListener("change", () => {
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

  // 4. Swap button
  if (swapBtn) {
    swapBtn.addEventListener("click", () => {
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
    try {
      const routes = await Api.request("/routes/popular");
      if (!routes || routes.length === 0) {
        container.innerHTML = `<div class="col-12 text-center text-muted py-3">No popular routes available</div>`;
        return;
      }

      container.innerHTML = routes.map(r => `
        <div class="col-md-6 col-lg-3">
          <div class="card card-custom h-100 p-3 cursor-pointer" onclick="selectPopularRoute('${r.from}', '${r.fromCity}', '${r.to}', '${r.toCity}')">
            <div class="d-flex justify-content-between align-items-center mb-2">
              <span class="badge bg-light text-dark border"><i class="bi bi-fire text-warning me-1"></i>${r.ticketsSold} sold</span>
              <span class="text-muted small">Route</span>
            </div>
            <h5 class="fw-bold mb-1">${Utils.escapeHtml(r.fromCity)} to ${Utils.escapeHtml(r.toCity)}</h5>
            <div class="d-flex align-items-center justify-content-between mt-3 pt-2 border-top">
              <span class="fw-bold text-secondary small">${r.from} → ${r.to}</span>
              <span class="text-shsu small fw-semibold">Select <i class="bi bi-arrow-right"></i></span>
            </div>
          </div>
        </div>
      `).join("");
    } catch (err) {
      console.error("Popular routes error", err);
      container.innerHTML = `<div class="col-12 text-center text-muted py-3"><small>Popular routes currently unavailable</small></div>`;
    }
  }

  // Expose popular route click helper
  window.selectPopularRoute = (origAirportCode, origCity, destAirportCode, destCity) => {
    originInput.value = `${origCity} - ${origAirportCode}`;
    originCode.value = origAirportCode;
    destInput.value = `${destCity} - ${destAirportCode}`;
    destCode.value = destAirportCode;
    window.scrollTo({ top: 0, behavior: "smooth" });
  };
});
