/**
 * Search Results Logic: Outbound & Return flight selection, filtering, cabin selection
 */

document.addEventListener("DOMContentLoaded", async () => {
  const urlParams = new URLSearchParams(window.location.search);
  const origin = urlParams.get("origin") || "IAH";
  const dest = urlParams.get("dest") || "DFW";
  let depDate = urlParams.get("depDate") || MockData.getTodayStr(1);
  let returnDate = urlParams.get("returnDate");
  const tripType = urlParams.get("tripType") || (returnDate ? "ROUND_TRIP" : "ONE_WAY");
  const passengers = parseInt(urlParams.get("passengers") || "1", 10);

  // State
  let outboundFlights = [];
  let returnFlights = [];
  let selectedOutbound = null; // { flight, cabinCode, fare }
  let selectedReturn = null;   // { flight, cabinCode, fare }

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
  const resetFiltersBtn = document.getElementById("reset-filters-btn");

  totalPassengersLabel.textContent = passengers;
  routeTitle.textContent = `${origin} to ${dest}`;
  routeSubtitle.textContent = `${tripType === "ROUND_TRIP" ? "Round Trip" : "One Way"} • ${passengers} Passenger${passengers > 1 ? "s" : ""} • Texas Time (CT)`;

  if (tripType === "ROUND_TRIP") {
    tripTabsContainer.classList.remove("d-none");
  }

  // Load flights
  await loadFlights();

  // Filter & Sort Listeners
  sortSelect.addEventListener("change", renderAll);
  timeFilter.addEventListener("change", renderAll);
  cabinFilter.addEventListener("change", renderAll);
  resetFiltersBtn.addEventListener("click", () => {
    sortSelect.value = "time_asc";
    timeFilter.value = "ALL";
    cabinFilter.value = "ALL";
    renderAll();
  });

  // Day navigation buttons
  document.getElementById("outbound-prev-day").addEventListener("click", () => shiftDate("outbound", -1));
  document.getElementById("outbound-next-day").addEventListener("click", () => shiftDate("outbound", 1));
  document.getElementById("return-prev-day").addEventListener("click", () => shiftDate("return", -1));
  document.getElementById("return-next-day").addEventListener("click", () => shiftDate("return", 1));

  // Continue to booking button
  continueBtn.addEventListener("click", () => {
    if (!selectedOutbound) return;
    if (tripType === "ROUND_TRIP" && !selectedReturn) return;

    // Check return flight departs at least 1 hour after outbound lands
    if (tripType === "ROUND_TRIP") {
      const outArr = selectedOutbound.flight.arrivalTime;
      const retDep = selectedReturn.flight.departureTime;
      // If same date check hour
      if (selectedOutbound.flight.depDate === selectedReturn.flight.depDate) {
        const [oh, om] = outArr.split(":").map(Number);
        const [rh, rm] = retDep.split(":").map(Number);
        const diff = (rh * 60 + rm) - (oh * 60 + om);
        if (diff < 60) {
          alert("Return flight must depart at least 1 hour after the outbound flight arrives.");
          return;
        }
      }
    }

    const bookingPayload = {
      tripType,
      passengersCount: passengers,
      outbound: selectedOutbound,
      returnFlight: selectedReturn,
      totalFarePerPerson: (selectedOutbound.fare + (selectedReturn ? selectedReturn.fare : 0)),
      totalFlightFares: (selectedOutbound.fare + (selectedReturn ? selectedReturn.fare : 0)) * passengers
    };

    sessionStorage.setItem("pending_booking_selection", JSON.stringify(bookingPayload));

    // Redirect to booking page (or login if required)
    window.location.href = "booking.html";
  });

  async function loadFlights() {
    outboundList.innerHTML = `<div class="text-center py-5"><div class="spinner-border text-warning" role="status"></div><p class="text-muted mt-2">Searching outbound flights...</p></div>`;
    document.getElementById("outbound-header").textContent = `Outbound: ${origin} → ${dest} (${Utils.formatDate(depDate)})`;

    try {
      outboundFlights = await Api.request(`/flights/search?origin=${origin}&destination=${dest}&date=${depDate}&passengers=${passengers}`);
    } catch (e) {
      outboundFlights = MockData.searchFlights(origin, dest, depDate, passengers);
    }

    if (tripType === "ROUND_TRIP") {
      returnList.innerHTML = `<div class="text-center py-5"><div class="spinner-border text-warning" role="status"></div><p class="text-muted mt-2">Searching return flights...</p></div>`;
      document.getElementById("return-header").textContent = `Return: ${dest} → ${origin} (${Utils.formatDate(returnDate)})`;

      try {
        returnFlights = await Api.request(`/flights/search?origin=${dest}&destination=${origin}&date=${returnDate}&passengers=${passengers}`);
      } catch (e) {
        returnFlights = MockData.searchFlights(dest, origin, returnDate, passengers);
      }
    }

    renderAll();
  }

  function renderAll() {
    renderFlightList("outbound", outboundFlights, outboundList, selectedOutbound);
    if (tripType === "ROUND_TRIP") {
      renderFlightList("return", returnFlights, returnList, selectedReturn);
    }
    updateSummaryBar();
  }

  function filterAndSort(flights) {
    let list = [...flights];

    // Filter: Time of Day
    const timeVal = timeFilter.value;
    if (timeVal !== "ALL") {
      list = list.filter(f => {
        const hour = parseInt(f.departureTime.split(":")[0], 10);
        if (timeVal === "MORNING") return hour >= 5 && hour < 12;
        if (timeVal === "AFTERNOON") return hour >= 12 && hour < 18;
        if (timeVal === "EVENING") return hour >= 18 && hour <= 23;
        return true;
      });
    }

    // Filter: Cabin availability
    const cabinVal = cabinFilter.value;
    if (cabinVal !== "ALL") {
      list = list.filter(f => {
        const fareObj = f.fares.find(fare => fare.cabinCode === cabinVal);
        return fareObj && fareObj.availableSeats >= passengers;
      });
    }

    // Sort
    const sortVal = sortSelect.value;
    if (sortVal === "time_asc") {
      list.sort((a, b) => a.departureTime.localeCompare(b.departureTime));
    } else if (sortVal === "price_asc") {
      list.sort((a, b) => {
        const minA = Math.min(...a.fares.map(f => f.fare));
        const minB = Math.min(...b.fares.map(f => f.fare));
        return minA - minB;
      });
    }

    return list;
  }

  function renderFlightList(type, rawFlights, container, currentSelected) {
    const flights = filterAndSort(rawFlights);

    if (flights.length === 0) {
      container.innerHTML = `
        <div class="card card-custom text-center py-5 px-3">
          <i class="bi bi-airplane-engines fs-1 text-muted mb-2"></i>
          <h5 class="fw-bold">No flights found</h5>
          <p class="text-muted small mb-3">No matching flights on this date with your selected filters.</p>
          <div class="d-flex justify-content-center gap-2">
            <button class="btn btn-outline-secondary btn-sm" onclick="shiftDate('${type}', -1)"><i class="bi bi-chevron-left me-1"></i>Previous Day</button>
            <button class="btn btn-outline-secondary btn-sm" onclick="shiftDate('${type}', 1)">Next Day<i class="bi bi-chevron-right ms-1"></i></button>
          </div>
        </div>
      `;
      return;
    }

    container.innerHTML = flights.map(flight => {
      const isDelayed = flight.status === "DELAYED";
      const statusBadge = isDelayed
        ? `<span class="badge-pill-custom badge-delayed"><i class="bi bi-exclamation-circle-fill"></i> Delayed</span>`
        : "";

      const durationStr = Utils.formatDuration(flight.departureTime, flight.arrivalTime);

      const cabinsHtml = flight.fares.map(fareObj => {
        const isSoldOut = fareObj.availableSeats < passengers;
        const isSelected = currentSelected &&
          currentSelected.flight.flightNo === flight.flightNo &&
          currentSelected.cabinCode === fareObj.cabinCode;

        return `
          <div class="col-sm-6">
            <div class="cabin-option-box ${isSelected ? "selected" : ""} ${isSoldOut ? "sold-out" : ""}"
                 ${!isSoldOut ? `onclick="selectFlight('${type}', '${flight.flightNo}', '${fareObj.cabinCode}')"` : ""}>
              <div class="d-flex justify-content-between align-items-center mb-1">
                <span class="fw-bold ${fareObj.cabinCode === 'BUS' ? 'text-primary' : 'text-dark'}">
                  ${fareObj.cabinName}
                </span>
                ${isSoldOut
                  ? `<span class="badge-pill-custom badge-sold_out">Sold Out</span>`
                  : `<span class="badge bg-light text-muted border small">${fareObj.availableSeats} seats left</span>`}
              </div>
              <div class="d-flex justify-content-between align-items-end mt-2">
                <div>
                  <small class="text-muted d-block" style="font-size: 0.72rem;">per passenger</small>
                  <span class="fs-5 fw-bold ${isSelected ? 'text-shsu' : 'text-dark'}">${Utils.formatCurrency(fareObj.fare)}</span>
                </div>
                ${isSelected
                  ? `<span class="badge bg-success"><i class="bi bi-check-lg me-1"></i>Selected</span>`
                  : !isSoldOut ? `<span class="btn btn-sm btn-outline-secondary py-0 px-2" style="font-size: 0.75rem;">Select</span>` : ""}
              </div>
            </div>
          </div>
        `;
      }).join("");

      return `
        <div class="flight-card">
          <div class="row align-items-center g-3">
            <!-- Flight Route, Time & Aircraft -->
            <div class="col-lg-6">
              <div class="d-flex align-items-center gap-2 mb-2">
                <span class="badge bg-secondary">${Utils.formatFlightNo(flight.flightNo)}</span>
                <span class="text-muted small">${flight.aircraftModel || "Aircraft"}</span>
                ${statusBadge}
              </div>

              <div class="d-flex align-items-center justify-content-between text-center px-2 py-1">
                <div class="text-start">
                  <div class="flight-time text-dark">${Utils.formatTime(flight.departureTime)}</div>
                  <div class="fw-bold text-secondary small">${flight.originAirport}</div>
                  <div class="text-muted small">${flight.originCity}</div>
                </div>

                <div class="flight-route-visual px-3 flex-grow-1">
                  <div class="flight-line"></div>
                  <small class="text-muted text-nowrap fw-semibold">${durationStr}</small>
                  <div class="flight-line"></div>
                </div>

                <div class="text-end">
                  <div class="flight-time text-dark">${Utils.formatTime(flight.arrivalTime)}</div>
                  <div class="fw-bold text-secondary small">${flight.destinationAirport}</div>
                  <div class="text-muted small">${flight.destinationCity}</div>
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

  // Selection Handler
  window.selectFlight = (type, flightNo, cabinCode) => {
    const list = type === "outbound" ? outboundFlights : returnFlights;
    const flight = list.find(f => f.flightNo === flightNo);
    if (!flight) return;

    const fareObj = flight.fares.find(f => f.cabinCode === cabinCode);
    if (!fareObj || fareObj.availableSeats < passengers) return;

    if (type === "outbound") {
      selectedOutbound = { flight, cabinCode, fare: fareObj.fare, cabinName: fareObj.cabinName };
      outboundStatusBadge.className = "badge bg-success ms-2";
      outboundStatusBadge.textContent = `${Utils.formatFlightNo(flight.flightNo)} (${fareObj.cabinName})`;

      // If round trip, automatically switch tab to return tab if return not yet picked
      if (tripType === "ROUND_TRIP" && !selectedReturn) {
        const bsTab = new bootstrap.Tab(returnTab);
        bsTab.show();
      }
    } else {
      selectedReturn = { flight, cabinCode, fare: fareObj.fare, cabinName: fareObj.cabinName };
      returnStatusBadge.className = "badge bg-success ms-2";
      returnStatusBadge.textContent = `${Utils.formatFlightNo(flight.flightNo)} (${fareObj.cabinName})`;
    }

    renderAll();
  };

  function updateSummaryBar() {
    let total = 0;
    let summaryParts = [];

    if (selectedOutbound) {
      total += selectedOutbound.fare * passengers;
      summaryParts.push(`Outbound: ${Utils.formatFlightNo(selectedOutbound.flight.flightNo)} (${selectedOutbound.cabinName} - ${Utils.formatCurrency(selectedOutbound.fare)})`);
    }

    if (selectedReturn) {
      total += selectedReturn.fare * passengers;
      summaryParts.push(`Return: ${Utils.formatFlightNo(selectedReturn.flight.flightNo)} (${selectedReturn.cabinName} - ${Utils.formatCurrency(selectedReturn.fare)})`);
    }

    runningTotalPrice.textContent = Utils.formatCurrency(total);

    if (tripType === "ONE_WAY") {
      if (selectedOutbound) {
        selectedSummaryText.textContent = summaryParts.join(" • ");
        continueBtn.removeAttribute("disabled");
      } else {
        selectedSummaryText.textContent = "Please select your outbound flight.";
        continueBtn.setAttribute("disabled", "disabled");
      }
    } else {
      if (selectedOutbound && selectedReturn) {
        selectedSummaryText.textContent = summaryParts.join(" • ");
        continueBtn.removeAttribute("disabled");
      } else if (selectedOutbound) {
        selectedSummaryText.textContent = "Outbound selected. Please select your return flight.";
        continueBtn.setAttribute("disabled", "disabled");
      } else {
        selectedSummaryText.textContent = "Please select your outbound flight first.";
        continueBtn.setAttribute("disabled", "disabled");
      }
    }
  }

  // Date Shift helper
  window.shiftDate = (type, days) => {
    if (type === "outbound") {
      const cur = new Date(depDate + "T00:00:00");
      cur.setDate(cur.getDate() + days);
      depDate = cur.toISOString().split("T")[0];
    } else {
      const cur = new Date(returnDate + "T00:00:00");
      cur.setDate(cur.getDate() + days);
      returnDate = cur.toISOString().split("T")[0];
    }
    loadFlights();
  };
});
