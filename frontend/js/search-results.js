/**
 * Search Results Logic: Outbound & Return flight selection, filtering, cabin selection
 * Strictly adheres to API.md:
 * - Query format: /flights/search?from=...&to=...&date=...&passengers=...&departAfter=...
 * - Cabin schema: { cabinCode, cabinName, fare, seatsLeft, soldOut }
 * - Flight schema: { flightNo, depDate, from, to, departureTime, arrivalTime, status, aircraftModel, cabins }
 * - Enforces departAfter on return flight (outbound arrivalTime + 1 hour)
 */

document.addEventListener("DOMContentLoaded", async () => {
  const urlParams = new URLSearchParams(window.location.search);
  const fromAirport = urlParams.get("from") || urlParams.get("origin") || "IAH";
  const toAirport = urlParams.get("to") || urlParams.get("dest") || "DFW";
  let depDate = urlParams.get("date") || urlParams.get("depDate") || Utils.getTodayStr(1);
  let returnDate = urlParams.get("returnDate") || Utils.getTodayStr(5);
  const tripType = urlParams.get("tripType") || (urlParams.get("returnDate") ? "ROUND_TRIP" : "ONE_WAY");
  const passengers = Math.max(1, Math.min(9, parseInt(urlParams.get("passengers") || "1", 10)));

  // State
  let airportsMap = {}; // { IAH: { city, name } }
  let outboundFlights = [];
  let returnFlights = [];
  let selectedOutbound = null; // { flight, cabinCode, cabinName, fare }
  let selectedReturn = null;   // { flight, cabinCode, cabinName, fare }
  let shownTotal = 0;          // total currently shown in the bar, for the count-up

  // Elements
  const routeTitle = document.getElementById("route-title");
  const routeSubtitle = document.getElementById("route-subtitle");
  const tripTabsContainer = document.getElementById("trip-tabs-container");
  const outboundTab = document.getElementById("outbound-tab");
  const returnTab = document.getElementById("return-tab");
  const outboundStatusBadge = document.getElementById("outbound-status-badge");
  const returnStatusBadge = document.getElementById("return-status-badge");
  const outboundList = document.getElementById("outbound-flights-list");
  const returnList = document.getElementById("return-flights-list");
  const runningTotalPrice = document.getElementById("running-total-price");
  const totalPassengersLabel = document.getElementById("total-passengers-label");
  const selectedSummaryText = document.getElementById("selected-summary-text");
  const continueBtn = document.getElementById("continue-booking-btn");
  const sortSelect = document.getElementById("sort-select");
  const timeFilter = document.getElementById("time-filter");
  const cabinFilter = document.getElementById("cabin-filter");
  const priceFilter = document.getElementById("price-filter");
  const resetFiltersBtn = document.getElementById("reset-filters-btn");

  totalPassengersLabel.textContent = passengers;
  routeTitle.textContent = `${fromAirport} to ${toAirport}`;
  routeSubtitle.textContent = `${tripType === "ROUND_TRIP" ? "Round Trip" : "One Way"} • ${passengers} Passenger${passengers > 1 ? "s" : ""} • Texas Central Time (CT)`;

  if (tripType === "ROUND_TRIP") {
    tripTabsContainer.classList.remove("d-none");
  }

  // Preload airports for city names
  try {
    const airports = await Api.request("/airports");
    if (Array.isArray(airports)) {
      airports.forEach(a => {
        airportsMap[a.code] = a;
      });
    }
  } catch (err) {
    console.warn("Could not load airport names", err);
  }

  // Initial load
  await loadOutboundFlights();
  if (tripType === "ROUND_TRIP") {
    await loadReturnFlights();
  }

  // Filter & Sort Listeners
  sortSelect.addEventListener("change", renderAll);
  timeFilter.addEventListener("change", renderAll);
  cabinFilter.addEventListener("change", renderAll);
  if (priceFilter) priceFilter.addEventListener("change", renderAll);
  resetFiltersBtn.addEventListener("click", () => {
    sortSelect.value = "time_asc";
    timeFilter.value = "ALL";
    cabinFilter.value = "ALL";
    if (priceFilter) priceFilter.value = "ALL";
    renderAll(true);
  });

  // Plane flying over a dashed arc, plus two shimmering placeholder cards
  function loadingHtml(text) {
    const skeletonCard = `
      <div class="card card-custom p-4 mb-3 bg-white" aria-hidden="true">
        <div class="row g-3 align-items-center">
          <div class="col-lg-6">
            <div class="skeleton mb-3" style="width: 90px; height: 22px;"></div>
            <div class="d-flex align-items-center gap-3">
              <div class="skeleton" style="width: 110px; height: 30px;"></div>
              <div class="skeleton flex-grow-1" style="height: 8px;"></div>
              <div class="skeleton" style="width: 110px; height: 30px;"></div>
            </div>
          </div>
          <div class="col-lg-6 d-flex gap-2">
            <div class="skeleton flex-fill" style="height: 96px; border-radius: 10px;"></div>
            <div class="skeleton flex-fill" style="height: 96px; border-radius: 10px;"></div>
          </div>
        </div>
      </div>`;
    return `
      <div class="card card-custom p-4 mb-3 bg-white text-center" role="status">
        <div class="plane-loader" aria-hidden="true">
          <svg class="track" viewBox="0 0 260 64" width="260" height="64">
            <path class="track-line" d="M10 50 Q130 -10 250 50"></path>
            <circle cx="10" cy="50" r="5" fill="#1F1F1F"></circle>
            <circle cx="250" cy="50" r="5" fill="#F47B20"></circle>
          </svg>
          <div class="loader-plane">${Motion.planeSvg(28, "#C2570C", "#FFFFFF")}</div>
        </div>
        <p class="fw-bold mt-2 mb-1">${Utils.escapeHtml(text)}</p>
        <p class="text-muted small mb-0">Checking fares and seats left in every cabin.</p>
      </div>
      ${skeletonCard}${skeletonCard}`;
  }

  // Day navigation buttons
  document.getElementById("outbound-prev-day").addEventListener("click", () => shiftDate("outbound", -1));
  document.getElementById("outbound-next-day").addEventListener("click", () => shiftDate("outbound", 1));
  document.getElementById("return-prev-day").addEventListener("click", () => shiftDate("return", -1));
  document.getElementById("return-next-day").addEventListener("click", () => shiftDate("return", 1));

  // Helper: Adds 1 hour to ISO date-time string ("2026-11-20T15:00:00" -> "2026-11-20T16:00:00")
  function addOneHourToIso(isoStr) {
    if (!isoStr || !isoStr.includes("T")) return "";
    const [dStr, tStr] = isoStr.split("T");
    const [h, m, s = 0] = tStr.split(":").map(Number);
    let newH = h + 1;
    let newD = dStr;
    if (newH >= 24) {
      newH -= 24;
      const [y, mo, da] = dStr.split("-").map(Number);
      const dt = new Date(Date.UTC(y, mo - 1, da + 1));
      newD = dt.toISOString().split("T")[0];
    }
    return `${newD}T${String(newH).padStart(2, "0")}:${String(m).padStart(2, "0")}:${String(s).padStart(2, "0")}`;
  }

  // Load Outbound Flights
  async function loadOutboundFlights() {
    const fromCityName = airportsMap[fromAirport] ? airportsMap[fromAirport].city : fromAirport;
    const toCityName = airportsMap[toAirport] ? airportsMap[toAirport].city : toAirport;
    outboundList.innerHTML = loadingHtml(`Searching flights from ${fromCityName} to ${toCityName}`);
    document.getElementById("outbound-header").textContent = `Outbound: ${fromAirport} → ${toAirport} (${Utils.formatDate(depDate)})`;

    try {
      const q = new URLSearchParams({
        from: fromAirport,
        to: toAirport,
        date: depDate,
        passengers: passengers
      });
      outboundFlights = await Api.request(`/flights/search?${q.toString()}`);
      if (!Array.isArray(outboundFlights)) outboundFlights = [];
    } catch (err) {
      console.error("Outbound search error:", err);
      outboundFlights = [];
      outboundList.innerHTML = `
        <div class="alert alert-danger my-3">
          <i class="bi bi-exclamation-triangle-fill me-2"></i><strong>${Utils.escapeHtml(err.message || "Failed to search outbound flights.")}</strong>
        </div>
      `;
      return;
    }

    renderFlightList("outbound", outboundFlights, outboundList, selectedOutbound, true);
  }

  // Load Return Flights
  async function loadReturnFlights() {
    const fromCityName = airportsMap[toAirport] ? airportsMap[toAirport].city : toAirport;
    const toCityName = airportsMap[fromAirport] ? airportsMap[fromAirport].city : fromAirport;
    returnList.innerHTML = loadingHtml(`Searching return flights from ${fromCityName} to ${toCityName}`);
    document.getElementById("return-header").textContent = `Return: ${toAirport} → ${fromAirport} (${Utils.formatDate(returnDate)})`;

    try {
      const q = new URLSearchParams({
        from: toAirport,
        to: fromAirport,
        date: returnDate,
        passengers: passengers
      });

      // If outbound is selected, enforce departAfter = arrivalTime + 1 hour
      if (selectedOutbound && selectedOutbound.flight && selectedOutbound.flight.arrivalTime) {
        const departAfter = addOneHourToIso(selectedOutbound.flight.arrivalTime);
        if (departAfter) {
          q.set("departAfter", departAfter);
        }
      }

      returnFlights = await Api.request(`/flights/search?${q.toString()}`);
      if (!Array.isArray(returnFlights)) returnFlights = [];
    } catch (err) {
      console.error("Return search error:", err);
      returnFlights = [];
      returnList.innerHTML = `
        <div class="alert alert-danger my-3">
          <i class="bi bi-exclamation-triangle-fill me-2"></i><strong>${Utils.escapeHtml(err.message || "Failed to search return flights.")}</strong>
        </div>
      `;
      return;
    }

    renderFlightList("return", returnFlights, returnList, selectedReturn, true);
  }

  // `animate` replays the card entrance (new results or filters), not after a fare click.
  function renderAll(animate) {
    const replay = animate === true || animate instanceof Event;
    renderFlightList("outbound", outboundFlights, outboundList, selectedOutbound, replay);
    if (tripType === "ROUND_TRIP") {
      renderFlightList("return", returnFlights, returnList, selectedReturn, replay);
    }
  }

  // Filter & Sort Logic
  function filterAndSort(flights) {
    if (!flights || !Array.isArray(flights)) return [];
    let list = [...flights];

    // 1. Time of day filter
    const timeVal = timeFilter.value;
    if (timeVal !== "ALL") {
      list = list.filter(f => {
        const timeStr = f.departureTime.includes("T") ? f.departureTime.split("T")[1] : f.departureTime;
        const hour = parseInt(timeStr.split(":")[0], 10);
        if (timeVal === "MORNING") return hour >= 5 && hour < 12;
        if (timeVal === "AFTERNOON") return hour >= 12 && hour < 18;
        if (timeVal === "EVENING") return hour >= 18;
        return true;
      });
    }

    // 2. Price range filter
    const priceVal = priceFilter ? priceFilter.value : "ALL";
    if (priceVal !== "ALL") {
      const maxPrice = parseFloat(priceVal);
      list = list.filter(f => {
        if (!Array.isArray(f.cabins) || f.cabins.length === 0) return false;
        return f.cabins.some(c => !c.soldOut && c.seatsLeft >= passengers && c.fare <= maxPrice);
      });
    }

    // 3. Cabin filter
    const cabinVal = cabinFilter.value;
    if (cabinVal !== "ALL") {
      list = list.filter(f => {
        if (!Array.isArray(f.cabins)) return false;
        const target = f.cabins.find(c => c.cabinCode === cabinVal);
        return target && !target.soldOut && target.seatsLeft >= passengers;
      });
    }

    // 4. Sorting
    const sortVal = sortSelect.value;
    if (sortVal === "time_asc") {
      list.sort((a, b) => a.departureTime.localeCompare(b.departureTime));
    } else if (sortVal === "price_asc") {
      list.sort((a, b) => {
        const minA = Math.min(...(a.cabins || []).map(c => c.fare));
        const minB = Math.min(...(b.cabins || []).map(c => c.fare));
        return minA - minB;
      });
    }

    return list;
  }

  function renderFlightList(type, rawFlights, container, currentSelected, animate) {
    const flights = filterAndSort(rawFlights);

    if (flights.length === 0) {
      container.innerHTML = `
        <div class="card card-custom p-5 text-center my-4 bg-white">
          <i class="bi bi-airplane-engines fs-1 text-muted mb-2"></i>
          <h5 class="fw-bold">No flights found</h5>
          <p class="text-muted small mb-3">No matching flights on this date with your selected criteria.</p>
          <div class="d-flex justify-content-center gap-2">
            <button class="btn btn-outline-secondary btn-sm" onclick="shiftDate('${type}', -1)"><i class="bi bi-chevron-left me-1"></i>Previous Day</button>
            <button class="btn btn-outline-secondary btn-sm" onclick="shiftDate('${type}', 1)">Next Day<i class="bi bi-chevron-right ms-1"></i></button>
          </div>
        </div>
      `;
      return;
    }

    container.innerHTML = flights.map((flight, index) => {
      const isDelayed = flight.status === "DELAYED";
      const statusBadge = isDelayed
        ? `<span class="badge bg-warning text-dark"><i class="bi bi-clock-history me-1"></i>Delayed</span>`
        : "";

      const durationStr = Utils.formatDuration(flight.departureTime, flight.arrivalTime);
      const fromCity = airportsMap[flight.from] ? airportsMap[flight.from].city : "";
      const toCity = airportsMap[flight.to] ? airportsMap[flight.to].city : "";

      const cabinsHtml = (flight.cabins || []).map(c => {
        const isSoldOut = c.soldOut || c.seatsLeft < passengers;
        const isSelected = currentSelected &&
          currentSelected.flight.flightNo === flight.flightNo &&
          currentSelected.cabinCode === c.cabinCode;

        return `
          <div class="col-sm-6">
            <div class="cabin-option-box ${isSelected ? "selected border-shsu bg-light" : ""} ${isSoldOut ? "sold-out opacity-50 bg-light" : "border"}"
                 style="padding: 12px; border-radius: 8px; cursor: ${isSoldOut ? 'not-allowed' : 'pointer'};"
                 ${!isSoldOut ? `onclick="selectFlight('${type}', '${flight.flightNo}', '${c.cabinCode}')"` : ""}>
              <div class="d-flex justify-content-between align-items-center mb-1">
                <span class="fw-bold ${c.cabinCode === 'BUS' ? 'text-shsu' : 'text-dark'}">
                  ${Utils.escapeHtml(c.cabinName)}
                </span>
                ${isSoldOut
                  ? `<span class="badge bg-secondary">Sold Out</span>`
                  : `<span class="badge bg-light text-muted border small">${c.seatsLeft} left</span>`}
              </div>
              <div class="d-flex justify-content-between align-items-end mt-2">
                <div>
                  <small class="text-muted d-block" style="font-size: 0.72rem;">per passenger</small>
                  <span class="fs-5 fw-bold ${isSelected ? 'text-shsu' : 'text-dark'}">${Utils.formatCurrency(c.fare)}</span>
                </div>
                ${isSelected
                  ? `<span class="badge bg-success"><i class="bi bi-check-lg me-1"></i>Selected</span>`
                  : !isSoldOut ? `<span class="btn btn-sm btn-outline-secondary py-0 px-2" style="font-size: 0.75rem;">Select</span>` : ""}
              </div>
              ${isSelected ? `<span class="pick-check" aria-hidden="true"><i class="bi bi-check-lg"></i></span>` : ""}
            </div>
          </div>
        `;
      }).join("");

      return `
        <div class="card card-custom flight-result p-3 mb-3 border shadow-sm bg-white${animate ? " anim-rise" : ""}" style="--d: ${(index * 0.1).toFixed(1)}s;">
          <div class="row align-items-center g-3">
            <!-- Flight Route, Time & Aircraft -->
            <div class="col-lg-6">
              <div class="d-flex align-items-center gap-2 mb-2">
                <span class="badge bg-secondary font-monospace">${Utils.formatFlightNo(flight.flightNo)}</span>
                <span class="text-muted small">${flight.aircraftModel || "Aircraft"}</span>
                ${statusBadge}
              </div>

              <div class="d-flex align-items-center justify-content-between text-center px-2 py-1">
                <div class="text-start">
                  <div class="fs-5 fw-bold text-dark">${Utils.formatTime(flight.departureTime)}</div>
                  <div class="fw-bold text-secondary small">${flight.from}</div>
                  <div class="text-muted small">${Utils.escapeHtml(fromCity)}</div>
                </div>

                <div class="px-3 flex-grow-1">
                  <div class="route-line" aria-hidden="true">
                    <span class="end from"></span>
                    <span class="route-plane">${Motion.planeSvg(26, "#F47B20", "#FFFFFF")}</span>
                    <span class="end to"></span>
                    <small class="duration text-muted fw-semibold">${durationStr}</small>
                  </div>
                  <span class="visually-hidden">Nonstop, ${durationStr}</span>
                </div>

                <div class="text-end">
                  <div class="fs-5 fw-bold text-dark">${Utils.formatTime(flight.arrivalTime)}</div>
                  <div class="fw-bold text-secondary small">${flight.to}</div>
                  <div class="text-muted small">${Utils.escapeHtml(toCity)}</div>
                </div>
              </div>
            </div>

            <!-- Cabin Selection Boxes -->
            <div class="col-lg-6">
              <div class="row g-2">
                ${cabinsHtml}
              </div>
            </div>
          </div>
        </div>
      `;
    }).join("");
  }

  // Global Flight Selection Handler
  window.selectFlight = (type, flightNo, cabinCode) => {
    const list = type === "outbound" ? outboundFlights : returnFlights;
    const flight = list.find(f => f.flightNo === flightNo);
    if (!flight) return;

    const cabin = (flight.cabins || []).find(c => c.cabinCode === cabinCode);
    if (!cabin || cabin.soldOut || cabin.seatsLeft < passengers) return;

    const selectionObj = {
      flight,
      cabinCode: cabin.cabinCode,
      cabinName: cabin.cabinName,
      fare: cabin.fare
    };

    if (type === "outbound") {
      selectedOutbound = selectionObj;
      outboundStatusBadge.textContent = `${flight.flightNo} (${cabin.cabinName})`;
      outboundStatusBadge.className = "badge bg-success ms-2";

      // If round trip, trigger reload of return flights with departAfter restriction
      if (tripType === "ROUND_TRIP") {
        selectedReturn = null;
        returnStatusBadge.textContent = "Not Selected";
        returnStatusBadge.className = "badge bg-secondary ms-2";
        loadReturnFlights().then(() => {
          // Switch tab to return automatically
          const returnTabEl = document.getElementById("return-tab");
          if (returnTabEl) {
            bootstrap.Tab.getOrCreateInstance(returnTabEl).show();
          }
        });
      }
    } else {
      selectedReturn = selectionObj;
      returnStatusBadge.textContent = `${flight.flightNo} (${cabin.cabinName})`;
      returnStatusBadge.className = "badge bg-success ms-2";
    }

    updateSummaryBar();
    renderAll();
  };

  function updateSummaryBar() {
    let totalPerPerson = 0;
    let summaryParts = [];

    if (selectedOutbound) {
      totalPerPerson += selectedOutbound.fare;
      summaryParts.push(`Outbound: <strong>${Utils.formatFlightNo(selectedOutbound.flight.flightNo)}</strong> (${Utils.escapeHtml(selectedOutbound.cabinName)} - ${Utils.formatCurrency(selectedOutbound.fare)})`);
    }

    if (tripType === "ROUND_TRIP") {
      if (selectedReturn) {
        totalPerPerson += selectedReturn.fare;
        summaryParts.push(`Return: <strong>${Utils.formatFlightNo(selectedReturn.flight.flightNo)}</strong> (${Utils.escapeHtml(selectedReturn.cabinName)} - ${Utils.formatCurrency(selectedReturn.fare)})`);
      } else {
        summaryParts.push(`<span class="text-warning">Please select a return flight</span>`);
      }
    }

    const grandTotal = totalPerPerson * passengers;
    Motion.countUp(runningTotalPrice, grandTotal, { from: shownTotal, duration: 600, format: n => Utils.formatCurrency(n) });
    shownTotal = grandTotal;
    document.getElementById("selection-bar").classList.toggle("is-empty", !selectedOutbound);

    if (summaryParts.length > 0) {
      selectedSummaryText.innerHTML = summaryParts.join(" | ");
    } else {
      selectedSummaryText.textContent = "Please select your outbound flight.";
    }

    const isReady = selectedOutbound && (tripType !== "ROUND_TRIP" || selectedReturn);
    continueBtn.disabled = !isReady;
  }

  // Day shift
  window.shiftDate = (type, days) => {
    if (type === "outbound") {
      const parts = depDate.split("-").map(Number);
      const d = new Date(Date.UTC(parts[0], parts[1] - 1, parts[2] + days));
      const today = Utils.getTodayStr(0);
      const newDateStr = d.toISOString().split("T")[0];
      if (newDateStr < today) return; // Cannot pick past dates
      depDate = newDateStr;
      loadOutboundFlights();
    } else {
      const parts = returnDate.split("-").map(Number);
      const d = new Date(Date.UTC(parts[0], parts[1] - 1, parts[2] + days));
      const newDateStr = d.toISOString().split("T")[0];
      if (newDateStr < depDate) return;
      returnDate = newDateStr;
      loadReturnFlights();
    }
  };

  // Continue to booking button
  continueBtn.addEventListener("click", () => {
    if (!selectedOutbound) return;
    if (tripType === "ROUND_TRIP" && !selectedReturn) return;

    const bookingPayload = {
      tripType,
      passengersCount: passengers,
      outbound: selectedOutbound,
      returnFlight: selectedReturn,
      totalFarePerPerson: (selectedOutbound.fare + (selectedReturn ? selectedReturn.fare : 0)),
      totalFlightFares: (selectedOutbound.fare + (selectedReturn ? selectedReturn.fare : 0)) * passengers
    };

    sessionStorage.setItem("pending_booking_selection", JSON.stringify(bookingPayload));

    // If not signed in, redirect to login with returnUrl
    const currentUser = Api.getCurrentUser();
    if (!currentUser) {
      window.location.href = `login.html?returnUrl=${encodeURIComponent("booking.html")}`;
    } else {
      window.location.href = "booking.html";
    }
  });
});
