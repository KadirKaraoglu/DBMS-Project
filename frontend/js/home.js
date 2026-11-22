/**
 * Home Page Logic: Airport autocomplete, popular routes, and search validation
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
  const searchBtn = document.getElementById("search-flights-btn");

  // 1. Set default dates
  const todayStr = MockData.getTodayStr(1);
  const nextWeekStr = MockData.getTodayStr(5);
  depDateInput.min = MockData.getTodayStr(0);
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

  // 3. Fetch Airports
  try {
    airportList = await Api.request("/airports");
  } catch (err) {
    console.warn("Could not load airports from backend, using MockData", err);
    airportList = MockData.airports;
  }

  // Setup Autocomplete
  setupAutocomplete(originInput, originCode, originSuggestions, airportList);
  setupAutocomplete(destInput, destCode, destSuggestions, airportList);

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

    const origin = originCode.value;
    const dest = destCode.value;
    const depDate = depDateInput.value;
    const returnDate = returnDateInput.value;
    const tripType = document.querySelector('input[name="tripType"]:checked').value;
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

    // Save search state to sessionStorage
    const searchParams = {
      origin,
      destination: dest,
      departureDate: depDate,
      returnDate: tripType === "ROUND_TRIP" ? returnDate : null,
      tripType,
      passengers: parseInt(passengers, 10)
    };
    sessionStorage.setItem("current_flight_search", JSON.stringify(searchParams));

    // Redirect to search results
    const query = new URLSearchParams({
      origin,
      dest,
      depDate,
      tripType,
      passengers
    });
    if (tripType === "ROUND_TRIP") query.set("returnDate", returnDate);

    window.location.href = `search-results.html?${query.toString()}`;
  });

  // Helpers
  function setupAutocomplete(input, hiddenCode, suggestionBox, list) {
    input.addEventListener("input", () => {
      const q = input.value.trim().toLowerCase();
      hiddenCode.value = "";
      if (!q) {
        suggestionBox.classList.add("d-none");
        return;
      }

      const matches = list.filter(a =>
        a.airportCode.toLowerCase().includes(q) ||
        a.city.toLowerCase().includes(q) ||
        a.name.toLowerCase().includes(q)
      );

      if (matches.length === 0) {
        suggestionBox.innerHTML = `<div class="list-group-item text-muted small py-2">No matching airports</div>`;
      } else {
        suggestionBox.innerHTML = matches.map(a => `
          <button type="button" class="list-group-item list-group-item-action py-2 d-flex justify-content-between align-items-center" data-code="${a.airportCode}" data-label="${a.city} - ${a.airportCode}">
            <div>
              <span class="fw-bold">${a.city}</span> <small class="text-muted">(${a.name})</small>
            </div>
            <span class="badge bg-secondary">${a.airportCode}</span>
          </button>
        `).join("");
      }

      suggestionBox.classList.remove("d-none");
    });

    suggestionBox.addEventListener("click", (e) => {
      const item = e.target.closest("button");
      if (!item) return;
      const code = item.dataset.code;
      const label = item.dataset.label;
      input.value = label;
      hiddenCode.value = code;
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
      if (!routes || routes.length === 0) throw new Error("Empty routes");

      container.innerHTML = routes.map(r => `
        <div class="col-md-6 col-lg-3">
          <div class="card card-custom h-100 p-3 cursor-pointer" onclick="selectPopularRoute('${r.originAirport}', '${r.originCity}', '${r.destinationAirport}', '${r.destinationCity}')">
            <div class="d-flex justify-content-between align-items-center mb-2">
              <span class="badge bg-light text-dark border">${r.flightCount} daily flights</span>
              <span class="text-muted small">from</span>
            </div>
            <h5 class="fw-bold mb-1">${r.originCity} to ${r.destinationCity}</h5>
            <div class="d-flex align-items-center justify-content-between mt-3 pt-2 border-top">
              <span class="fw-bold text-secondary small">${r.originAirport} → ${r.destinationAirport}</span>
              <span class="fs-5 fw-bold text-success">${Utils.formatCurrency(r.fromFare)}</span>
            </div>
          </div>
        </div>
      `).join("");
    } catch (err) {
      console.warn("Popular routes error", err);
      container.innerHTML = MockData.popularRoutes.map(r => `
        <div class="col-md-6 col-lg-3">
          <div class="card card-custom h-100 p-3 cursor-pointer" onclick="selectPopularRoute('${r.originAirport}', '${r.originCity}', '${r.destinationAirport}', '${r.destinationCity}')">
            <div class="d-flex justify-content-between align-items-center mb-2">
              <span class="badge bg-light text-dark border">${r.flightCount} daily flights</span>
              <span class="text-muted small">from</span>
            </div>
            <h5 class="fw-bold mb-1">${r.originCity} to ${r.destinationCity}</h5>
            <div class="d-flex align-items-center justify-content-between mt-3 pt-2 border-top">
              <span class="fw-bold text-secondary small">${r.originAirport} → ${r.destinationAirport}</span>
              <span class="fs-5 fw-bold text-success">${Utils.formatCurrency(r.fromFare)}</span>
            </div>
          </div>
        </div>
      `).join("");
    }
  }

  // Expose popular route click helper
  window.selectPopularRoute = (origCode, origCity, destAirportCode, destCity) => {
    originInput.value = `${origCity} - ${origCode}`;
    originCode.value = origCode;
    destInput.value = `${destCity} - ${destAirportCode}`;
    destCode.value = destAirportCode;
    window.scrollTo({ top: 0, behavior: "smooth" });
  };
});
