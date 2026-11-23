/**
 * Booking Flow Controller
 * Fully strictly aligned with API.md & frontend/CLAUDE.md:
 * - 7-Step Indicator & wizard progression
 * - Passenger details with GET /me/passengers quick autofill
 * - Real seat map from GET /flights/{flightNo}/{depDate}/seats
 * - Flat seats[] grouping with A-C | aisle | D-F
 * - Support for both Outbound and Return seat selection
 * - Extras from GET /extra-services with loyalty.extrasDiscountPercent
 * - POST /reservations payload conforming strictly to API.md
 */

document.addEventListener("DOMContentLoaded", async () => {
  // 1. Require Authentication
  const currentUser = Api.getCurrentUser();
  if (!currentUser) {
    const returnUrl = encodeURIComponent("booking.html");
    window.location.href = `login.html?returnUrl=${returnUrl}`;
    return;
  }

  // 2. Load Selection State
  const rawSelection = sessionStorage.getItem("pending_booking_selection");
  if (!rawSelection) {
    window.location.href = "index.html";
    return;
  }
  const bookingData = JSON.parse(rawSelection);

  // Booking Flow State
  let currentStep = 3;
  const passengersCount = bookingData.passengersCount;
  const safePaxCount = Math.max(1, parseInt(passengersCount || "1", 10));

  let passengers = []; // [ { passengerIndex, passengerId, firstName, lastName, dateOfBirth, email, phone } ]
  let savedPassengersList = [];
  let seatAssignments = { outbound: {}, return: {} }; // { passengerIndex: { flightNo, depDate, row, letter } }
  let extrasSelected = []; // [ { passengerIndex, flightNo, depDate, serviceCode, quantity, price, serviceName } ]
  const QUANTITY_SERVICES = ["XBAG"]; // services sold with a quantity; the rest are once per ticket
  const MAX_EXTRA_QUANTITY = 9;       // same limit as the API
  let extraServicesCatalog = [];
  let availableSeatsOutbound = null;
  let availableSeatsReturn = null;
  let activeSeatPassengerIndex = 0;
  let activeSeatFlightType = "outbound"; // "outbound" or "return"
  let phoneInputInstances = [];
  let loyaltyDiscountPercent = 0;

  // Elements
  const stepPanels = {
    3: document.getElementById("step-passengers"),
    4: document.getElementById("step-seats"),
    5: document.getElementById("step-extras"),
    6: document.getElementById("step-review")
  };
  const stepNavs = {
    1: document.getElementById("step-nav-1"),
    2: document.getElementById("step-nav-2"),
    3: document.getElementById("step-nav-3"),
    4: document.getElementById("step-nav-4"),
    5: document.getElementById("step-nav-5"),
    6: document.getElementById("step-nav-6"),
    7: document.getElementById("step-nav-7")
  };

  const alertBox = document.getElementById("booking-alert-box");
  const passengersForm = document.getElementById("passengers-form");
  const passengersContainer = document.getElementById("passengers-inputs-container");
  const passengerBadgeCount = document.getElementById("passenger-badge-count");
  const summaryFareLabel = document.getElementById("summary-fare-label");
  const summaryFareTotal = document.getElementById("summary-fare-total");
  const summaryExtrasTotal = document.getElementById("summary-extras-total");
  const summaryGrandTotal = document.getElementById("summary-grand-total");
  const summaryDiscountRow = document.getElementById("summary-discount-row");
  const summaryDiscountTotal = document.getElementById("summary-discount-total");

  passengerBadgeCount.textContent = `${passengersCount} Passenger${passengersCount > 1 ? "s" : ""}`;
  summaryFareLabel.textContent = `Flight Fares (${passengersCount} pax)`;
  summaryFareTotal.textContent = Utils.formatCurrency(bookingData.totalFlightFares);

  // Update step nav for Return flight if One-Way
  if (!bookingData.returnFlight) {
    if (stepNavs[2]) stepNavs[2].classList.add("d-none");
  } else {
    if (stepNavs[2]) {
      stepNavs[2].classList.remove("d-none");
      stepNavs[2].classList.add("completed");
      stepNavs[2].querySelector(".step-number").innerHTML = '<i class="bi bi-check-lg"></i>';
    }
  }

  // Fetch updated user info & loyalty discount
  try {
    const me = await Api.request("/me");
    if (me) {
      Api.setCurrentUser(me);
      if (me.loyalty) {
        loyaltyDiscountPercent = me.loyalty.extrasDiscountPercent || 0;
        const discountBadge = document.getElementById("loyalty-discount-badge");
        if (discountBadge && loyaltyDiscountPercent > 0) {
          discountBadge.innerHTML = `<span class="badge bg-warning text-dark"><i class="bi bi-star-fill me-1"></i>${me.loyalty.tier} Member: ${loyaltyDiscountPercent}% Off Extras</span>`;
        }
      }
    }
  } catch (err) {
    console.warn("Could not refresh /me", err);
  }

  // Fetch saved passengers for 1-click addition
  try {
    const saved = await Api.request("/me/passengers");
    if (Array.isArray(saved)) {
      savedPassengersList = saved;
      renderSavedPassengersChips();
    }
  } catch (err) {
    console.warn("Could not fetch /me/passengers", err);
  }

  // Navigation functions
  window.goToStep = (step) => {
    currentStep = step;
    Utils.clearAlert(alertBox);

    Object.keys(stepPanels).forEach(s => {
      if (parseInt(s, 10) === step) {
        stepPanels[s].classList.remove("d-none");
      } else {
        stepPanels[s].classList.add("d-none");
      }
    });

    for (let i = 3; i <= 7; i++) {
      if (!stepNavs[i]) continue;
      stepNavs[i].className = "step-item";
      if (i < step) {
        stepNavs[i].classList.add("completed");
        stepNavs[i].querySelector(".step-number").innerHTML = '<i class="bi bi-check-lg"></i>';
      } else if (i === step) {
        stepNavs[i].classList.add("active");
        stepNavs[i].querySelector(".step-number").textContent = i;
      } else {
        stepNavs[i].querySelector(".step-number").textContent = i;
      }
    }

    window.scrollTo({ top: 0, behavior: "smooth" });
  };

  // Render Saved Passengers Chips
  function renderSavedPassengersChips() {
    const box = document.getElementById("saved-passengers-box");
    const chipsContainer = document.getElementById("saved-passengers-chips");
    if (!box || !chipsContainer || savedPassengersList.length === 0) return;

    box.classList.remove("d-none");
    chipsContainer.innerHTML = savedPassengersList.map((p, idx) => `
      <button type="button" class="btn btn-outline-secondary btn-sm rounded-pill" onclick="autofillSavedPassenger(${idx})">
        <i class="bi bi-person-plus me-1"></i>${Utils.escapeHtml(p.firstName)} ${Utils.escapeHtml(p.lastName)} ${p.isAccountHolder ? '(You)' : ''}
      </button>
    `).join("");
  }

  window.autofillSavedPassenger = (savedIdx) => {
    const saved = savedPassengersList[savedIdx];
    if (!saved) return;

    // Find the first unfilled passenger form
    let targetIdx = 0;
    for (let i = 0; i < safePaxCount; i++) {
      const fnEl = document.getElementById(`firstName_${i}`);
      if (!fnEl || !fnEl.value.trim()) {
        targetIdx = i;
        break;
      }
    }

    const fnEl = document.getElementById(`firstName_${targetIdx}`);
    const lnEl = document.getElementById(`lastName_${targetIdx}`);
    const dobEl = document.getElementById(`dob_${targetIdx}`);
    const emEl = document.getElementById(`email_${targetIdx}`);
    const pidEl = document.getElementById(`passengerId_${targetIdx}`);

    if (fnEl) fnEl.value = saved.firstName || "";
    if (lnEl) lnEl.value = saved.lastName || "";
    if (pidEl) pidEl.value = saved.passengerId || "";

    if (dobEl && saved.dateOfBirth) {
      if (saved.dateOfBirth.includes("-")) {
        const [y, m, d] = saved.dateOfBirth.split("-");
        dobEl.value = `${m}/${d}/${y}`;
      } else {
        dobEl.value = saved.dateOfBirth;
      }
    }

    if (emEl) emEl.value = saved.email || "";
    if (saved.phone && phoneInputInstances[targetIdx]) {
      phoneInputInstances[targetIdx].setValue(saved.phone);
    }
  };

  // Step 3: Passenger Form Handling
  function initPassengerForms() {
    passengersContainer.innerHTML = "";
    phoneInputInstances = [];

    for (let i = 0; i < safePaxCount; i++) {
      const isLead = i === 0;
      const phoneMarkup = (window.PhoneInput && typeof PhoneInput.renderMarkup === "function")
        ? PhoneInput.renderMarkup(i, false, "936-668-1234")
        : `<input type="tel" class="form-control" name="phone_${i}" id="phone_input_${i}" placeholder="936-668-1234">`;

      passengersContainer.innerHTML += `
        <div class="card p-3 mb-3 border bg-white shadow-sm">
          <input type="hidden" id="passengerId_${i}" value="">
          <h6 class="fw-bold text-secondary mb-3">
            <i class="bi bi-person-fill text-warning me-1"></i>Passenger ${i + 1} ${isLead ? '<span class="badge bg-light text-dark border ms-1">Lead Passenger</span>' : ''}
          </h6>
          <div class="row g-3">
            <div class="col-md-6">
              <label class="form-label small fw-bold">First Name <span class="text-danger">*</span></label>
              <input type="text" class="form-control" name="firstName_${i}" id="firstName_${i}" required oninput="document.getElementById('passengerId_${i}').value=''">
            </div>
            <div class="col-md-6">
              <label class="form-label small fw-bold">Last Name <span class="text-danger">*</span></label>
              <input type="text" class="form-control" name="lastName_${i}" id="lastName_${i}" required oninput="document.getElementById('passengerId_${i}').value=''">
            </div>
            <div class="col-md-4">
              <label class="form-label small fw-bold">Date of Birth <span class="text-danger">*</span></label>
              <div class="input-group">
                <input type="text"
                       class="form-control"
                       name="dob_${i}"
                       id="dob_${i}"
                       placeholder="MM/DD/YYYY"
                       maxlength="10"
                       inputmode="numeric"
                       required
                       oninput="document.getElementById('passengerId_${i}').value=''">
                <button class="btn btn-outline-secondary" type="button" id="dob_btn_${i}" title="Choose from calendar">
                  <i class="bi bi-calendar3"></i>
                </button>
                <input type="date" id="dob_picker_${i}" class="d-none" max="${Utils.getTodayStr(0)}">
              </div>
              <div class="text-muted" style="font-size: 0.72rem; margin-top: 2px;">MM/DD/YYYY (US Format)</div>
            </div>
            <div class="col-md-4">
              <label class="form-label small fw-bold">Email <small class="text-muted">(Optional)</small></label>
              <input type="email" class="form-control" name="email_${i}" id="email_${i}">
            </div>
            <div class="col-md-4">
              <label class="form-label small fw-bold">Phone Number <small class="text-muted">(Optional)</small></label>
              ${phoneMarkup}
            </div>
          </div>
        </div>
      `;
    }

    // Attach phone input handlers
    if (window.PhoneInput && typeof PhoneInput.attach === "function") {
      for (let i = 0; i < safePaxCount; i++) {
        try {
          phoneInputInstances[i] = PhoneInput.attach(i);
        } catch (err) {
          console.warn("PhoneInput.attach error for passenger", i, err);
        }
      }
    }

    // Attach MM/DD/YYYY date mask & picker
    for (let i = 0; i < safePaxCount; i++) {
      const dobInput = document.getElementById(`dob_${i}`);
      const dobBtn = document.getElementById(`dob_btn_${i}`);
      const dobPicker = document.getElementById(`dob_picker_${i}`);

      if (dobInput) {
        dobInput.addEventListener("input", (e) => {
          const cursor = dobInput.selectionStart;
          const prevLength = dobInput.value.length;
          const digits = dobInput.value.replace(/\D/g, "").slice(0, 8);
          let formatted = digits;
          if (digits.length > 2 && digits.length <= 4) {
            formatted = `${digits.slice(0, 2)}/${digits.slice(2)}`;
          } else if (digits.length > 4) {
            formatted = `${digits.slice(0, 2)}/${digits.slice(2, 4)}/${digits.slice(4)}`;
          }
          dobInput.value = formatted;
          if (e.inputType === "deleteContentBackward" && prevLength > formatted.length) {
            dobInput.setSelectionRange(cursor, cursor);
          }
        });
      }

      if (dobBtn && dobPicker && dobInput) {
        dobBtn.addEventListener("click", () => {
          if (typeof dobPicker.showPicker === "function") {
            dobPicker.showPicker();
          } else {
            dobPicker.click();
          }
        });

        dobPicker.addEventListener("change", () => {
          if (dobPicker.value) {
            const [y, m, d] = dobPicker.value.split("-");
            dobInput.value = `${m}/${d}/${y}`;
          }
        });
      }
    }

    // Autofill lead passenger if account holder info exists
    const accountHolder = savedPassengersList.find(p => p.isAccountHolder) || (currentUser && currentUser.passenger ? currentUser.passenger : null);
    if (accountHolder) {
      const fnEl = document.getElementById("firstName_0");
      const lnEl = document.getElementById("lastName_0");
      const dobEl = document.getElementById("dob_0");
      const emEl = document.getElementById("email_0");
      const pidEl = document.getElementById("passengerId_0");

      if (fnEl) fnEl.value = accountHolder.firstName || "";
      if (lnEl) lnEl.value = accountHolder.lastName || "";
      if (pidEl && accountHolder.passengerId) pidEl.value = accountHolder.passengerId;

      if (dobEl && accountHolder.dateOfBirth) {
        const raw = accountHolder.dateOfBirth;
        if (raw.includes("-")) {
          const [y, m, d] = raw.split("-");
          dobEl.value = `${m}/${d}/${y}`;
        } else {
          dobEl.value = raw;
        }
      }

      if (emEl) emEl.value = accountHolder.email || currentUser.email || "";
      if (accountHolder.phone && phoneInputInstances[0]) {
        phoneInputInstances[0].setValue(accountHolder.phone);
      }
    } else {
      const emEl = document.getElementById("email_0");
      if (emEl) emEl.value = currentUser.email || "";
    }
  }

  passengersForm.addEventListener("submit", (e) => {
    e.preventDefault();
    Utils.clearAlert(alertBox);
    passengers = [];

    for (let i = 0; i < safePaxCount; i++) {
      const fnEl = document.getElementById(`firstName_${i}`);
      const lnEl = document.getElementById(`lastName_${i}`);
      const dobEl = document.getElementById(`dob_${i}`);
      const emEl = document.getElementById(`email_${i}`);
      const pidEl = document.getElementById(`passengerId_${i}`);
      const phEl = document.getElementById(`phone_input_${i}`);

      const fn = fnEl ? fnEl.value.trim() : "";
      const ln = lnEl ? lnEl.value.trim() : "";
      const rawDob = dobEl ? dobEl.value.trim() : "";
      const em = emEl ? emEl.value.trim() : "";
      const pidVal = pidEl && pidEl.value ? parseInt(pidEl.value, 10) : null;
      const ph = phoneInputInstances[i] ? phoneInputInstances[i].getFullNumber() : (phEl ? phEl.value.trim() : "");

      // Convert MM/DD/YYYY to YYYY-MM-DD
      let dobIso = rawDob;
      if (rawDob.includes("/")) {
        const parts = rawDob.split("/");
        if (parts.length === 3) {
          const [m, d, y] = parts;
          dobIso = `${y.padStart(4, "20")}-${m.padStart(2, "0")}-${d.padStart(2, "0")}`;
        }
      }

      if (!rawDob || !rawDob.includes("/") || rawDob.length < 10) {
        Utils.showAlert(alertBox, `Please enter a valid Date of Birth (MM/DD/YYYY) for Passenger ${i + 1}.`);
        if (dobEl) dobEl.focus();
        return;
      }

      passengers.push({
        passengerIndex: i,
        passengerId: pidVal,
        firstName: fn,
        lastName: ln,
        dateOfBirth: dobIso,
        email: em || null,
        phone: ph || null
      });
    }

    renderSeatPassengerTabs();
    renderSeatMap();
    goToStep(4);
  });

  // Step 4: Seat Selection Handling
  async function loadSeatMaps() {
    try {
      availableSeatsOutbound = await Api.request(`/flights/${bookingData.outbound.flight.flightNo}/${bookingData.outbound.flight.depDate}/seats`);
    } catch (e) {
      console.error("Outbound seats error", e);
      availableSeatsOutbound = null;
    }

    if (bookingData.returnFlight) {
      try {
        availableSeatsReturn = await Api.request(`/flights/${bookingData.returnFlight.flight.flightNo}/${bookingData.returnFlight.flight.depDate}/seats`);
      } catch (e) {
        console.error("Return seats error", e);
        availableSeatsReturn = null;
      }
    }
  }

  function renderSeatPassengerTabs() {
    const tabsContainer = document.getElementById("seat-passenger-tabs");
    if (!tabsContainer) return;
    tabsContainer.innerHTML = "";

    // If round trip, show flight selector buttons first
    let flightToggleHtml = "";
    if (bookingData.returnFlight) {
      flightToggleHtml = `
        <div class="btn-group w-100 mb-3" role="group">
          <button type="button" class="btn ${activeSeatFlightType === 'outbound' ? 'btn-shsu' : 'btn-outline-secondary'}" onclick="switchSeatFlightType('outbound')">
            <i class="bi bi-airplane me-1"></i>Outbound (${Utils.formatFlightNo(bookingData.outbound.flight.flightNo)})
          </button>
          <button type="button" class="btn ${activeSeatFlightType === 'return' ? 'btn-shsu' : 'btn-outline-secondary'}" onclick="switchSeatFlightType('return')">
            <i class="bi bi-airplane-fill me-1" style="transform: scaleX(-1);"></i>Return (${Utils.formatFlightNo(bookingData.returnFlight.flight.flightNo)})
          </button>
        </div>
      `;
    }

    const paxTabs = passengers.map((p, idx) => {
      const isSelected = idx === activeSeatPassengerIndex;
      const assignedOut = seatAssignments.outbound[idx];
      const assignedRet = bookingData.returnFlight ? seatAssignments.return[idx] : null;

      const outSeatStr = assignedOut ? `${assignedOut.row}${assignedOut.letter}` : "No seat";
      const retSeatStr = assignedRet ? `${assignedRet.row}${assignedRet.letter}` : "No seat";

      let label = `${Utils.escapeHtml(p.firstName)} (Out: ${outSeatStr}`;
      if (bookingData.returnFlight) {
        label += ` / Ret: ${retSeatStr}`;
      }
      label += `)`;

      return `
        <button type="button" class="btn btn-outline-secondary ${isSelected ? 'active btn-shsu text-white' : ''}" onclick="selectSeatPassenger(${idx})">
          ${label}
        </button>
      `;
    }).join("");

    tabsContainer.innerHTML = `
      ${flightToggleHtml}
      <div class="btn-group w-100" role="group">
        ${paxTabs}
      </div>
    `;
  }

  window.switchSeatFlightType = (type) => {
    activeSeatFlightType = type;
    renderSeatPassengerTabs();
    renderSeatMap();
  };

  window.selectSeatPassenger = (idx) => {
    activeSeatPassengerIndex = idx;
    renderSeatPassengerTabs();
    renderSeatMap();
  };

  function renderSeatMap() {
    const mapContainer = document.getElementById("seat-map-rows");
    const seatFlightLabel = document.getElementById("seat-flight-label");
    if (!mapContainer) return;

    const currentFlight = activeSeatFlightType === "outbound" ? bookingData.outbound : bookingData.returnFlight;
    const seatMap = activeSeatFlightType === "outbound" ? availableSeatsOutbound : availableSeatsReturn;

    if (!seatMap || !seatMap.seats || seatMap.seats.length === 0) {
      mapContainer.innerHTML = `<div class="p-4 text-center text-muted">Seat map currently unavailable for this flight.</div>`;
      return;
    }

    const targetCabin = currentFlight.cabinCode;
    seatFlightLabel.textContent = `${Utils.formatFlightNo(currentFlight.flight.flightNo)} • ${currentFlight.flight.depDate} • ${seatMap.aircraftModel} (${currentFlight.cabinName})`;

    // Group flat seats[] by row number
    const rowsMap = new Map();
    seatMap.seats.forEach(s => {
      if (!rowsMap.has(s.row)) {
        rowsMap.set(s.row, { rowNo: s.row, cabinCode: s.cabinCode, seats: [] });
      }
      rowsMap.get(s.row).seats.push(s);
    });

    const sortedRows = Array.from(rowsMap.values()).sort((a, b) => a.rowNo - b.rowNo);

    mapContainer.innerHTML = "";
    let lastCabin = null;

    sortedRows.forEach(r => {
      // Divider when cabin changes
      if (r.cabinCode !== lastCabin) {
        const cabinName = r.cabinCode === "BUS" ? "Business Class" : "Economy Class";
        mapContainer.innerHTML += `<div class="cabin-divider my-2 text-center text-secondary fw-bold small border-bottom pb-1"><span>${Utils.escapeHtml(cabinName)}</span></div>`;
        lastCabin = r.cabinCode;
      }

      const isRowCabinMatch = r.cabinCode === targetCabin;
      const sortedSeats = [...r.seats].sort((a, b) => a.letter.localeCompare(b.letter));

      let seatsHtml = "";
      sortedSeats.forEach(s => {
        const seatNoStr = `${s.row}${s.letter}`;
        const isAssignedToOther = Object.keys(seatAssignments[activeSeatFlightType]).some(
          pidx => parseInt(pidx, 10) !== activeSeatPassengerIndex &&
                  seatAssignments[activeSeatFlightType][pidx] &&
                  seatAssignments[activeSeatFlightType][pidx].row === s.row &&
                  seatAssignments[activeSeatFlightType][pidx].letter === s.letter
        );
        const isSelectedForCurrent = seatAssignments[activeSeatFlightType][activeSeatPassengerIndex] &&
          seatAssignments[activeSeatFlightType][activeSeatPassengerIndex].row === s.row &&
          seatAssignments[activeSeatFlightType][activeSeatPassengerIndex].letter === s.letter;

        const isOccupied = !s.available || isAssignedToOther;
        const isClickable = !isOccupied && isRowCabinMatch;

        let extraClass = s.cabinCode === "BUS" ? "business" : "economy";
        if (isOccupied) extraClass += " occupied";
        if (!isRowCabinMatch) extraClass += " disabled";
        if (isSelectedForCurrent) extraClass += " selected";

        seatsHtml += `
          <button type="button" class="seat-btn ${extraClass}"
            ${isClickable ? `onclick="pickSeat(${s.row}, '${s.letter}')"` : 'disabled'}
            title="${seatNoStr} (${s.cabinCode}) ${isOccupied ? 'Occupied' : 'Available'}">
            ${s.letter}
          </button>
        `;

        // Insert Aisle Gap after C
        if (s.letter === "C") {
          seatsHtml += `<div class="aisle-gap" style="width: 24px; display: inline-block;"></div>`;
        }
      });

      mapContainer.innerHTML += `
        <div class="seat-row d-flex align-items-center justify-content-center gap-1 my-1">
          <div class="row-number fw-bold text-muted small" style="width: 28px; text-align: right;">${r.rowNo}</div>
          <div class="d-flex align-items-center">${seatsHtml}</div>
          <div class="row-number fw-bold text-muted small" style="width: 28px; text-align: left;">${r.rowNo}</div>
        </div>
      `;
    });
  }

  window.pickSeat = (row, letter) => {
    const currentFlight = activeSeatFlightType === "outbound" ? bookingData.outbound : bookingData.returnFlight;
    seatAssignments[activeSeatFlightType][activeSeatPassengerIndex] = {
      flightNo: currentFlight.flight.flightNo,
      depDate: currentFlight.flight.depDate,
      row: parseInt(row, 10),
      letter: letter
    };

    renderSeatPassengerTabs();
    renderSeatMap();

    // Auto-advance to next passenger without a seat on this flight
    const nextUnassigned = passengers.findIndex((_, idx) => !seatAssignments[activeSeatFlightType][idx]);
    if (nextUnassigned !== -1) {
      activeSeatPassengerIndex = nextUnassigned;
      renderSeatPassengerTabs();
      renderSeatMap();
    }
  };

  document.getElementById("seats-next-btn").addEventListener("click", () => {
    Utils.clearAlert(alertBox);

    // Validate outbound seats
    for (let i = 0; i < safePaxCount; i++) {
      if (!seatAssignments.outbound[i]) {
        Utils.showAlert(alertBox, `Please select an outbound seat for ${passengers[i].firstName}.`);
        activeSeatFlightType = "outbound";
        activeSeatPassengerIndex = i;
        renderSeatPassengerTabs();
        renderSeatMap();
        return;
      }
    }

    // Validate return seats if round trip
    if (bookingData.returnFlight) {
      for (let i = 0; i < safePaxCount; i++) {
        if (!seatAssignments.return[i]) {
          Utils.showAlert(alertBox, `Please select a return seat for ${passengers[i].firstName}.`);
          activeSeatFlightType = "return";
          activeSeatPassengerIndex = i;
          renderSeatPassengerTabs();
          renderSeatMap();
          return;
        }
      }
    }

    renderExtrasList();
    goToStep(5);
  });

  // Step 5: Extra Services Handling
  async function loadExtraServices() {
    try {
      extraServicesCatalog = await Api.request("/extra-services");
      if (!Array.isArray(extraServicesCatalog)) extraServicesCatalog = [];
    } catch (e) {
      console.error("Extra services error", e);
      extraServicesCatalog = [];
    }
  }

  function renderExtrasList() {
    const container = document.getElementById("extras-container");
    if (!container) return;
    container.innerHTML = "";

    const discountRate = loyaltyDiscountPercent > 0 ? (loyaltyDiscountPercent / 100) : 0;

    extraServicesCatalog.forEach(srv => {
      const unitPrice = srv.unitPrice;
      const discountedPrice = discountRate > 0 ? unitPrice * (1 - discountRate) : unitPrice;

      // Render per flight per passenger
      const flightsList = [
        { type: "outbound", flightNo: bookingData.outbound.flight.flightNo, depDate: bookingData.outbound.flight.depDate, label: "Outbound Flight" },
        ...(bookingData.returnFlight ? [{ type: "return", flightNo: bookingData.returnFlight.flight.flightNo, depDate: bookingData.returnFlight.flight.depDate, label: "Return Flight" }] : [])
      ];

      const flightCheckboxes = flightsList.map(fl => {
        const paxCheckboxes = passengers.map((p, pidx) => {
          const selected = extrasSelected.find(e =>
            e.passengerIndex === pidx &&
            e.flightNo === fl.flightNo &&
            e.depDate === fl.depDate &&
            e.serviceCode === srv.code
          );
          const isChecked = Boolean(selected);

          // Extra bags can be bought in any number; every other service is once per ticket.
          if (QUANTITY_SERVICES.includes(srv.code)) {
            const qty = selected ? selected.quantity : 0;
            const options = Array.from({ length: MAX_EXTRA_QUANTITY + 1 }, (_, n) =>
              `<option value="${n}" ${n === qty ? "selected" : ""}>${n}</option>`).join("");
            return `
              <div class="col-md-6">
                <div class="d-flex align-items-center gap-2">
                  <select class="form-select form-select-sm" style="width: 70px;"
                          id="extra_${srv.code}_${fl.flightNo}_${pidx}"
                          onchange="setExtraQuantity(${pidx}, '${fl.flightNo}', '${fl.depDate}', '${srv.code}', parseInt(this.value, 10))">
                    ${options}
                  </select>
                  <label class="small" for="extra_${srv.code}_${fl.flightNo}_${pidx}">
                    ${Utils.escapeHtml(p.firstName)} ${Utils.escapeHtml(p.lastName)} <small class="text-muted">(${fl.label})</small>
                  </label>
                </div>
              </div>
            `;
          }

          return `
            <div class="col-md-6">
              <div class="form-check">
                <input class="form-check-input" type="checkbox"
                       id="extra_${srv.code}_${fl.flightNo}_${pidx}"
                       ${isChecked ? 'checked' : ''}
                       onchange="setExtraQuantity(${pidx}, '${fl.flightNo}', '${fl.depDate}', '${srv.code}', this.checked ? 1 : 0)">
                <label class="form-check-label small" for="extra_${srv.code}_${fl.flightNo}_${pidx}">
                  ${Utils.escapeHtml(p.firstName)} ${Utils.escapeHtml(p.lastName)} <small class="text-muted">(${fl.label})</small>
                </label>
              </div>
            </div>
          `;
        }).join("");

        return `
          <div class="mb-2">
            <span class="small fw-semibold text-muted d-block mb-1">${fl.label} (${fl.flightNo}):</span>
            <div class="row g-2">${paxCheckboxes}</div>
          </div>
        `;
      }).join("");

      container.innerHTML += `
        <div class="card p-3 mb-3 border shadow-sm bg-white">
          <div class="d-flex justify-content-between align-items-center">
            <div>
              <h5 class="fw-bold mb-1">${Utils.escapeHtml(srv.name)}</h5>
              <span class="text-muted small">${QUANTITY_SERVICES.includes(srv.code) ? "Choose how many per passenger per flight" : "Available per passenger per flight"}</span>
            </div>
            <div class="text-end">
              ${discountRate > 0 ? `<small class="text-decoration-line-through text-muted d-block">${Utils.formatCurrency(unitPrice)}</small>` : ''}
              <span class="fs-5 fw-bold text-success">${Utils.formatCurrency(discountedPrice)}</span>
            </div>
          </div>

          <div class="mt-3 pt-2 border-top">
            ${flightCheckboxes}
          </div>
        </div>
      `;
    });
  }

  // Sets how many of a service a passenger takes on a flight; 0 removes it.
  window.setExtraQuantity = (passengerIndex, flightNo, depDate, serviceCode, quantity) => {
    const idx = extrasSelected.findIndex(e =>
      e.passengerIndex === passengerIndex &&
      e.flightNo === flightNo &&
      e.depDate === depDate &&
      e.serviceCode === serviceCode
    );
    if (idx !== -1) extrasSelected.splice(idx, 1);

    const srv = extraServicesCatalog.find(c => c.code === serviceCode);
    if (srv && quantity > 0) {
      const discountRate = loyaltyDiscountPercent > 0 ? (loyaltyDiscountPercent / 100) : 0;
      extrasSelected.push({
        passengerIndex,
        flightNo,
        depDate,
        serviceCode,
        price: srv.unitPrice * (1 - discountRate), // per unit, after the member discount
        serviceName: srv.name,
        quantity
      });
    }
    updatePriceSummary();
  };

  document.getElementById("extras-next-btn").addEventListener("click", () => {
    populateReviewStep();
    goToStep(6);
  });

  // Step 6: Review & Confirmation
  function populateReviewStep() {
    const outFlight = bookingData.outbound;
    document.getElementById("review-outbound-flight").textContent = Utils.formatFlightNo(outFlight.flight.flightNo);
    document.getElementById("review-outbound-date").textContent = Utils.formatDate(outFlight.flight.depDate);
    document.getElementById("review-outbound-route").textContent = `${outFlight.flight.from} → ${outFlight.flight.to}`;
    document.getElementById("review-outbound-time").textContent = `${Utils.formatTime(outFlight.flight.departureTime)} - ${Utils.formatTime(outFlight.flight.arrivalTime)}`;
    document.getElementById("review-outbound-cabin").textContent = outFlight.cabinName;

    if (bookingData.returnFlight) {
      const retCard = document.getElementById("review-return-card");
      retCard.classList.remove("d-none");
      const retFlight = bookingData.returnFlight;
      document.getElementById("review-return-flight").textContent = Utils.formatFlightNo(retFlight.flight.flightNo);
      document.getElementById("review-return-date").textContent = Utils.formatDate(retFlight.flight.depDate);
      document.getElementById("review-return-route").textContent = `${retFlight.flight.from} → ${retFlight.flight.to}`;
      document.getElementById("review-return-time").textContent = `${Utils.formatTime(retFlight.flight.departureTime)} - ${Utils.formatTime(retFlight.flight.arrivalTime)}`;
      document.getElementById("review-return-cabin").textContent = retFlight.cabinName;
    }

    const tbody = document.getElementById("review-passengers-table");
    tbody.innerHTML = passengers.map((p, idx) => {
      const seatOut = seatAssignments.outbound[idx] ? `${seatAssignments.outbound[idx].row}${seatAssignments.outbound[idx].letter}` : "-";
      const seatRet = (bookingData.returnFlight && seatAssignments.return[idx]) ? `${seatAssignments.return[idx].row}${seatAssignments.return[idx].letter}` : null;
      const paxExtras = extrasSelected.filter(e => e.passengerIndex === idx)
        .map(e => Utils.escapeHtml(e.serviceName) + (e.quantity > 1 ? ` ×${e.quantity}` : "")).join(", ") || "None";

      let seatsStr = `Out: <strong>${seatOut}</strong>`;
      if (seatRet) seatsStr += ` | Ret: <strong>${seatRet}</strong>`;

      return `
        <tr>
          <td><strong>${Utils.escapeHtml(p.firstName)} ${Utils.escapeHtml(p.lastName)}</strong><br><small class="text-muted">${Utils.escapeHtml(p.email || 'No email')}</small></td>
          <td>${p.dateOfBirth}</td>
          <td>${seatsStr}</td>
          <td><small class="text-secondary">${paxExtras}</small></td>
        </tr>
      `;
    }).join("");
  }

  // Price Calculation for preview
  function updatePriceSummary() {
    const flightFares = bookingData.totalFlightFares;
    let extrasTotal = 0;
    let originalExtrasTotal = 0;

    extrasSelected.forEach(e => {
      extrasTotal += e.price * e.quantity;
      const catalogItem = extraServicesCatalog.find(c => c.code === e.serviceCode);
      originalExtrasTotal += (catalogItem ? catalogItem.unitPrice : e.price) * e.quantity;
    });

    const discountAmount = originalExtrasTotal - extrasTotal;
    if (discountAmount > 0) {
      summaryDiscountRow.classList.remove("d-none");
      summaryDiscountTotal.textContent = `-${Utils.formatCurrency(discountAmount)}`;
    } else {
      summaryDiscountRow.classList.add("d-none");
    }

    summaryExtrasTotal.textContent = Utils.formatCurrency(extrasTotal);
    summaryGrandTotal.textContent = Utils.formatCurrency(flightFares + extrasTotal);
  }

  // Step 6 Confirm: POST /reservations
  const confirmBtn = document.getElementById("confirm-reservation-btn") || document.getElementById("confirm-booking-btn");
  if (confirmBtn) {
    confirmBtn.addEventListener("click", async () => {
      confirmBtn.disabled = true;
      confirmBtn.innerHTML = `<span class="spinner-border spinner-border-sm me-2"></span>Creating Booking...`;
      Utils.clearAlert(alertBox);

    // Build JSON payload strictly matching API.md
    const reservationPayload = {
      tripType: bookingData.tripType,
      flights: [
        {
          flightNo: bookingData.outbound.flight.flightNo,
          depDate: bookingData.outbound.flight.depDate
        },
        ...(bookingData.returnFlight ? [{
          flightNo: bookingData.returnFlight.flight.flightNo,
          depDate: bookingData.returnFlight.flight.depDate
        }] : [])
      ],
      passengers: passengers.map((p, idx) => {
        const outSeat = seatAssignments.outbound[idx];
        const retSeat = bookingData.returnFlight ? seatAssignments.return[idx] : null;

        const passengerSeats = [
          {
            flightNo: outSeat.flightNo,
            depDate: outSeat.depDate,
            row: outSeat.row,
            letter: outSeat.letter
          },
          ...(retSeat ? [{
            flightNo: retSeat.flightNo,
            depDate: retSeat.depDate,
            row: retSeat.row,
            letter: retSeat.letter
          }] : [])
        ];

        const passengerExtras = extrasSelected.filter(e => e.passengerIndex === idx).map(e => ({
          flightNo: e.flightNo,
          depDate: e.depDate,
          serviceCode: e.serviceCode,
          quantity: e.quantity || 1
        }));

        if (p.passengerId) {
          return {
            passengerId: p.passengerId,
            seats: passengerSeats,
            extras: passengerExtras
          };
        } else {
          return {
            passengerId: null,
            firstName: p.firstName,
            lastName: p.lastName,
            dateOfBirth: p.dateOfBirth,
            email: p.email || null,
            phone: p.phone || null,
            seats: passengerSeats,
            extras: passengerExtras
          };
        }
      })
    };

    try {
      const reservation = await Api.request("/reservations", {
        method: "POST",
        body: JSON.stringify(reservationPayload)
      });

      // Clear pending selection
      sessionStorage.removeItem("pending_booking_selection");
      sessionStorage.setItem("active_booking_pnr", reservation.pnr);

      // Redirect to Payment
      window.location.href = `payment.html?pnr=${reservation.pnr}`;
    } catch (err) {
      confirmBtn.disabled = false;
      confirmBtn.innerHTML = `<i class="bi bi-lock-fill me-1"></i>Hold Seats & Proceed to Payment`;

      if (err.code === "SEAT_TAKEN") {
        // goToStep clears the alert box, so switch steps first and show the message after
        goToStep(4);
        Utils.showAlert(alertBox, err.message || "A selected seat was just taken. Please pick another seat.");
      } else {
        Utils.showAlert(alertBox, err);
      }
    }
  });
}

  // Initialize Page
  try {
    initPassengerForms();
    await loadSeatMaps();
    await loadExtraServices();
    updatePriceSummary();
  } catch (initErr) {
    console.error("Booking page initialization error:", initErr);
  }
});
