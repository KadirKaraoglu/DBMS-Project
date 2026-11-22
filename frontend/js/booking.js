/**
 * Booking Flow Controller:
 * Handles 7-step progression, passengers form, interactive visual seat map,
 * extra services with loyalty discounts, 15-min seat hold, and POST /reservations creation.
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
  let currentStep = 3; // Step 1 & 2 are Outbound & Return selection done previously
  const passengersCount = bookingData.passengersCount;
  const safePaxCount = Math.max(1, parseInt(passengersCount || "1", 10));
  let phoneInputInstances = [];
  let passengers = [];
  let seatAssignments = { outbound: {}, return: {} }; // { passengerIndex: seatNo }
  let extrasSelected = []; // [ { passengerIndex, flightNo, serviceCode, quantity, price } ]
  let extraServicesCatalog = [];
  let availableSeatsOutbound = null;
  let availableSeatsReturn = null;
  let activeSeatPassengerIndex = 0;
  let activeSeatFlightType = "outbound"; // "outbound" or "return"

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

  // Loyalty Discount Calculation Rate
  let loyaltyDiscountRate = 0;
  if (currentUser.loyaltyAccount) {
    const tier = currentUser.loyaltyAccount.tier;
    if (tier === "SILVER") loyaltyDiscountRate = 0.10;
    else if (tier === "GOLD") loyaltyDiscountRate = 0.20;
    else if (tier === "PLATINUM") loyaltyDiscountRate = 0.30;

    const discountBadge = document.getElementById("loyalty-discount-badge");
    if (discountBadge && loyaltyDiscountRate > 0) {
      discountBadge.innerHTML = `<span class="badge bg-warning text-dark"><i class="bi bi-star-fill me-1"></i>${tier} Member: ${(loyaltyDiscountRate * 100)}% Off Extras</span>`;
    }
  }

  // Navigation functions
  window.goToStep = (step) => {
    currentStep = step;
    Object.keys(stepPanels).forEach(s => {
      if (parseInt(s, 10) === step) {
        stepPanels[s].classList.remove("d-none");
      } else {
        stepPanels[s].classList.add("d-none");
      }
    });

    // Update step indicators
    for (let i = 3; i <= 7; i++) {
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

  // Step 3: Passenger Form Handling
  function initPassengerForms() {
    passengersContainer.innerHTML = "";
    phoneInputInstances = [];

    for (let i = 0; i < safePaxCount; i++) {
      const isLead = i === 0;
      const phoneMarkup = (window.PhoneInput && typeof PhoneInput.renderMarkup === "function")
        ? PhoneInput.renderMarkup(i, isLead, "936-668-1234")
        : `<input type="tel" class="form-control" name="phone_${i}" id="phone_input_${i}" placeholder="936-668-1234" ${isLead ? 'required' : ''}>`;

      passengersContainer.innerHTML += `
        <div class="card p-3 mb-3 border bg-white">
          <h6 class="fw-bold text-secondary mb-3">
            <i class="bi bi-person-fill text-warning me-1"></i>Passenger ${i + 1} ${isLead ? '<span class="badge bg-light text-dark border ms-1">Lead Passenger</span>' : ''}
          </h6>
          <div class="row g-3">
            <div class="col-md-6">
              <label class="form-label small fw-bold">First Name <span class="text-danger">*</span></label>
              <input type="text" class="form-control" name="firstName_${i}" id="firstName_${i}" required>
            </div>
            <div class="col-md-6">
              <label class="form-label small fw-bold">Last Name <span class="text-danger">*</span></label>
              <input type="text" class="form-control" name="lastName_${i}" id="lastName_${i}" required>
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
                       required>
                <button class="btn btn-outline-secondary" type="button" id="dob_btn_${i}" title="Choose from calendar">
                  <i class="bi bi-calendar3"></i>
                </button>
                <input type="date" id="dob_picker_${i}" class="d-none" max="${MockData.getTodayStr(0)}">
              </div>
              <div class="text-muted" style="font-size: 0.72rem; margin-top: 2px;">MM/DD/YYYY (e.g. 05/14/1990)</div>
            </div>
            <div class="col-md-4">
              <label class="form-label small fw-bold">Email ${isLead ? '<span class="text-danger">*</span>' : '<small class="text-muted">(Optional)</small>'}</label>
              <input type="email" class="form-control" name="email_${i}" id="email_${i}" ${isLead ? 'required' : ''}>
            </div>
            <div class="col-md-4">
              <label class="form-label small fw-bold">Phone Number ${isLead ? '<span class="text-danger">*</span>' : '<small class="text-muted">(Optional)</small>'}</label>
              ${phoneMarkup}
            </div>
          </div>
        </div>
      `;
    }

    // Attach phone input handlers after rendering
    if (window.PhoneInput && typeof PhoneInput.attach === "function") {
      for (let i = 0; i < safePaxCount; i++) {
        try {
          phoneInputInstances[i] = PhoneInput.attach(i);
        } catch (err) {
          console.warn("PhoneInput.attach error for passenger", i, err);
        }
      }
    }

    // Attach MM/DD/YYYY date mask and calendar picker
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

    // Autofill lead passenger if account holder profile exists
    if (currentUser.passenger) {
      const fnEl = document.getElementById("firstName_0");
      const lnEl = document.getElementById("lastName_0");
      const dobEl = document.getElementById("dob_0");
      const emEl = document.getElementById("email_0");

      if (fnEl) fnEl.value = currentUser.passenger.firstName || "";
      if (lnEl) lnEl.value = currentUser.passenger.lastName || "";
      if (dobEl && currentUser.passenger.dateOfBirth) {
        const rawDob = currentUser.passenger.dateOfBirth;
        if (rawDob.includes("-")) {
          const [y, m, d] = rawDob.split("-");
          dobEl.value = `${m}/${d}/${y}`;
        } else {
          dobEl.value = rawDob;
        }
      }
      if (emEl) emEl.value = currentUser.passenger.email || currentUser.email || "";
      if (currentUser.passenger.phone && phoneInputInstances[0]) {
        phoneInputInstances[0].setValue(currentUser.passenger.phone);
      }
    } else {
      const emEl = document.getElementById("email_0");
      if (emEl) emEl.value = currentUser.email || "";
    }
  }

  passengersForm.addEventListener("submit", (e) => {
    e.preventDefault();
    passengers = [];

    for (let i = 0; i < safePaxCount; i++) {
      const fnEl = document.getElementById(`firstName_${i}`);
      const lnEl = document.getElementById(`lastName_${i}`);
      const dobEl = document.getElementById(`dob_${i}`);
      const emEl = document.getElementById(`email_${i}`);
      const phEl = document.getElementById(`phone_input_${i}`);

      const fn = fnEl ? fnEl.value.trim() : "";
      const ln = lnEl ? lnEl.value.trim() : "";
      const rawDob = dobEl ? dobEl.value.trim() : "";
      const em = emEl ? emEl.value.trim() : "";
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
        Utils.showAlert("#booking-alert-box", `Please enter a valid Date of Birth (MM/DD/YYYY) for Passenger ${i + 1}.`);
        if (dobEl) dobEl.focus();
        return;
      }

      passengers.push({
        passengerIndex: i,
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
      availableSeatsOutbound = MockData.generateSeatMap("B738");
    }

    if (bookingData.returnFlight) {
      try {
        availableSeatsReturn = await Api.request(`/flights/${bookingData.returnFlight.flight.flightNo}/${bookingData.returnFlight.flight.depDate}/seats`);
      } catch (e) {
        availableSeatsReturn = MockData.generateSeatMap("B738");
      }
    }
  }

  function renderSeatPassengerTabs() {
    const tabsContainer = document.getElementById("seat-passenger-tabs");
    tabsContainer.innerHTML = "";

    passengers.forEach((p, idx) => {
      const isSelected = idx === activeSeatPassengerIndex;
      const assignedOut = seatAssignments.outbound[idx];
      const assignedRet = bookingData.returnFlight ? seatAssignments.return[idx] : null;

      let label = `${p.firstName} (${assignedOut || 'No seat'}`;
      if (bookingData.returnFlight) {
        label += ` / Ret: ${assignedRet || 'No seat'}`;
      }
      label += `)`;

      tabsContainer.innerHTML += `
        <button type="button" class="btn btn-outline-secondary ${isSelected ? 'active btn-shsu' : ''}" onclick="selectSeatPassenger(${idx})">
          ${label}
        </button>
      `;
    });
  }

  window.selectSeatPassenger = (idx) => {
    activeSeatPassengerIndex = idx;
    renderSeatPassengerTabs();
    renderSeatMap();
  };

  function renderSeatMap() {
    const mapContainer = document.getElementById("seat-map-rows");
    const seatFlightLabel = document.getElementById("seat-flight-label");

    const currentFlight = activeSeatFlightType === "outbound" ? bookingData.outbound : bookingData.returnFlight;
    const seatMap = activeSeatFlightType === "outbound" ? availableSeatsOutbound : availableSeatsReturn;
    const targetCabin = currentFlight.cabinCode;

    seatFlightLabel.textContent = `${Utils.formatFlightNo(currentFlight.flight.flightNo)} (${currentFlight.cabinName})`;

    mapContainer.innerHTML = "";

    seatMap.rows.forEach(row => {
      const isBus = row.cabinCode === "BUS";
      const isRowCabinMatch = row.cabinCode === targetCabin;

      // Divider if transitioning from Business to Economy
      if (row.rowNo === seatMap.businessRows + 1) {
        mapContainer.innerHTML += `<div class="cabin-divider"><span>Economy Class</span></div>`;
      } else if (row.rowNo === 1) {
        mapContainer.innerHTML += `<div class="cabin-divider"><span>Business Class</span></div>`;
      }

      let seatsHtml = "";
      const letters = isBus ? ["A", "C", "D", "F"] : ["A", "B", "C", "D", "E", "F"];

      letters.forEach(letter => {
        const seatNo = `${row.rowNo}${letter}`;
        const seatObj = row.seats.find(s => s.colLetter === letter);
        const isOccupied = seatObj ? seatObj.occupied : false;

        // Check if assigned to any passenger
        const assignedPassenger = Object.keys(seatAssignments[activeSeatFlightType]).find(
          pidx => seatAssignments[activeSeatFlightType][pidx] === seatNo
        );
        const isSelectedForCurrentPax = seatAssignments[activeSeatFlightType][activeSeatPassengerIndex] === seatNo;

        let extraClass = isBus ? "business" : "economy";
        if (isOccupied) extraClass += " occupied";
        if (!isRowCabinMatch) extraClass += " disabled";
        if (isSelectedForCurrentPax) extraClass += " selected";
        else if (assignedPassenger !== undefined) extraClass += " occupied"; // assigned to another passenger in this booking

        seatsHtml += `
          <button type="button" class="seat-btn ${extraClass}"
            ${!isOccupied && isRowCabinMatch && assignedPassenger === undefined ? `onclick="pickSeat('${seatNo}')"` : 'disabled'}>
            ${seatNo}
          </button>
        `;

        // Aisle space
        if (isBus && letter === "C") seatsHtml += `<div class="aisle-gap"></div>`;
        else if (!isBus && letter === "C") seatsHtml += `<div class="aisle-gap"></div>`;
      });

      mapContainer.innerHTML += `
        <div class="seat-row">
          <div class="row-number">${row.rowNo}</div>
          ${seatsHtml}
          <div class="row-number">${row.rowNo}</div>
        </div>
      `;
    });
  }

  window.pickSeat = (seatNo) => {
    seatAssignments[activeSeatFlightType][activeSeatPassengerIndex] = seatNo;
    renderSeatPassengerTabs();
    renderSeatMap();

    // Auto-advance to next passenger if unassigned
    const nextUnassigned = passengers.findIndex((_, idx) => !seatAssignments[activeSeatFlightType][idx]);
    if (nextUnassigned !== -1) {
      activeSeatPassengerIndex = nextUnassigned;
      renderSeatPassengerTabs();
      renderSeatMap();
    }
  };

  document.getElementById("seats-next-btn").addEventListener("click", () => {
    // Validate all passengers have outbound seats
    for (let i = 0; i < passengersCount; i++) {
      if (!seatAssignments.outbound[i]) {
        alert(`Please select an outbound seat for ${passengers[i].firstName}.`);
        activeSeatFlightType = "outbound";
        activeSeatPassengerIndex = i;
        renderSeatPassengerTabs();
        renderSeatMap();
        return;
      }
    }

    // If roundtrip, check return seats
    if (bookingData.returnFlight) {
      for (let i = 0; i < passengersCount; i++) {
        if (!seatAssignments.return[i]) {
          alert(`Please select a return seat for ${passengers[i].firstName}.`);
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
    } catch (e) {
      extraServicesCatalog = MockData.extraServices;
    }
  }

  function renderExtrasList() {
    const container = document.getElementById("extras-container");
    container.innerHTML = "";

    extraServicesCatalog.forEach(srv => {
      const unitPrice = srv.unitPrice;
      const discountedPrice = loyaltyDiscountRate > 0 ? unitPrice * (1 - loyaltyDiscountRate) : unitPrice;

      container.innerHTML += `
        <div class="card p-3 mb-3 border">
          <div class="d-flex justify-content-between align-items-center">
            <div>
              <h5 class="fw-bold mb-1">${srv.name}</h5>
              <span class="text-muted small">Available per passenger per flight</span>
            </div>
            <div class="text-end">
              ${loyaltyDiscountRate > 0 ? `<small class="text-decoration-line-through text-muted d-block">${Utils.formatCurrency(unitPrice)}</small>` : ''}
              <span class="fs-5 fw-bold text-success">${Utils.formatCurrency(discountedPrice)}</span>
            </div>
          </div>

          <div class="mt-3 pt-2 border-top">
            <span class="small fw-bold text-secondary d-block mb-2">Select for Passengers:</span>
            <div class="row g-2">
              ${passengers.map((p, pidx) => {
                const isChecked = extrasSelected.some(e => e.passengerIndex === pidx && e.serviceCode === srv.serviceCode);
                return `
                  <div class="col-md-6">
                    <div class="form-check">
                      <input class="form-check-input" type="checkbox" id="extra_${srv.serviceCode}_${pidx}"
                        ${isChecked ? 'checked' : ''}
                        onchange="toggleExtra(${pidx}, '${srv.serviceCode}', ${discountedPrice}, '${srv.name}')">
                      <label class="form-check-label small" for="extra_${srv.serviceCode}_${pidx}">
                        ${p.firstName} ${p.lastName}
                      </label>
                    </div>
                  </div>
                `;
              }).join("")}
            </div>
          </div>
        </div>
      `;
    });
  }

  window.toggleExtra = (passengerIndex, serviceCode, price, serviceName) => {
    const idx = extrasSelected.findIndex(e => e.passengerIndex === passengerIndex && e.serviceCode === serviceCode);
    if (idx !== -1) {
      extrasSelected.splice(idx, 1);
    } else {
      extrasSelected.push({
        passengerIndex,
        serviceCode,
        price,
        serviceName,
        quantity: 1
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
    document.getElementById("review-outbound-route").textContent = `${outFlight.flight.originAirport} → ${outFlight.flight.destinationAirport}`;
    document.getElementById("review-outbound-time").textContent = `${Utils.formatTime(outFlight.flight.departureTime)} - ${Utils.formatTime(outFlight.flight.arrivalTime)}`;
    document.getElementById("review-outbound-cabin").textContent = outFlight.cabinName;

    if (bookingData.returnFlight) {
      const retCard = document.getElementById("review-return-card");
      retCard.classList.remove("d-none");
      const retFlight = bookingData.returnFlight;
      document.getElementById("review-return-flight").textContent = Utils.formatFlightNo(retFlight.flight.flightNo);
      document.getElementById("review-return-date").textContent = Utils.formatDate(retFlight.flight.depDate);
      document.getElementById("review-return-route").textContent = `${retFlight.flight.originAirport} → ${retFlight.flight.destinationAirport}`;
      document.getElementById("review-return-time").textContent = `${Utils.formatTime(retFlight.flight.departureTime)} - ${Utils.formatTime(retFlight.flight.arrivalTime)}`;
      document.getElementById("review-return-cabin").textContent = retFlight.cabinName;
    }

    const tbody = document.getElementById("review-passengers-table");
    tbody.innerHTML = passengers.map((p, idx) => {
      const seatOut = seatAssignments.outbound[idx];
      const seatRet = bookingData.returnFlight ? seatAssignments.return[idx] : null;
      const paxExtras = extrasSelected.filter(e => e.passengerIndex === idx).map(e => e.serviceName).join(", ") || "None";

      let seatsStr = `Out: <strong>${seatOut}</strong>`;
      if (seatRet) seatsStr += ` | Ret: <strong>${seatRet}</strong>`;

      return `
        <tr>
          <td><strong>${p.firstName} ${p.lastName}</strong><br><small class="text-muted">${p.email || 'No email'}</small></td>
          <td>${p.dateOfBirth}</td>
          <td>${seatsStr}</td>
          <td><small class="text-secondary">${paxExtras}</small></td>
        </tr>
      `;
    }).join("");
  }

  // Price Calculation
  function updatePriceSummary() {
    const flightFares = bookingData.totalFlightFares;
    let extrasTotal = 0;
    let originalExtrasTotal = 0;

    extrasSelected.forEach(e => {
      extrasTotal += e.price;
      const catalogItem = extraServicesCatalog.find(c => c.serviceCode === e.serviceCode);
      originalExtrasTotal += catalogItem ? catalogItem.unitPrice : e.price;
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

  // Step 6 Confirm: Create Booking
  document.getElementById("confirm-reservation-btn").addEventListener("click", async () => {
    const confirmBtn = document.getElementById("confirm-reservation-btn");
    confirmBtn.disabled = true;
    confirmBtn.innerHTML = `<span class="spinner-border spinner-border-sm me-2"></span>Reserving seats...`;

    const grandTotal = bookingData.totalFlightFares + extrasSelected.reduce((sum, e) => sum + e.price, 0);

    const reservationPayload = {
      tripType: bookingData.tripType,
      totalAmount: grandTotal,
      flights: [
        {
          flightNo: bookingData.outbound.flight.flightNo,
          depDate: bookingData.outbound.flight.depDate,
          originAirport: bookingData.outbound.flight.originAirport,
          destinationAirport: bookingData.outbound.flight.destinationAirport,
          departureTime: bookingData.outbound.flight.departureTime,
          arrivalTime: bookingData.outbound.flight.arrivalTime,
          cabinCode: bookingData.outbound.cabinCode,
          fare: bookingData.outbound.fare
        }
      ],
      passengers: passengers.map((p, idx) => ({
        firstName: p.firstName,
        lastName: p.lastName,
        dateOfBirth: p.dateOfBirth,
        email: p.email,
        phone: p.phone,
        ticket: {
          cabinCode: bookingData.outbound.cabinCode,
          seat: seatAssignments.outbound[idx],
          pricePaid: bookingData.outbound.fare,
          extras: extrasSelected.filter(e => e.passengerIndex === idx).map(e => ({
            serviceCode: e.serviceCode,
            name: e.serviceName,
            pricePaid: e.price,
            quantity: 1
          }))
        }
      }))
    };

    if (bookingData.returnFlight) {
      reservationPayload.flights.push({
        flightNo: bookingData.returnFlight.flight.flightNo,
        depDate: bookingData.returnFlight.flight.depDate,
        originAirport: bookingData.returnFlight.flight.originAirport,
        destinationAirport: bookingData.returnFlight.flight.destinationAirport,
        departureTime: bookingData.returnFlight.flight.departureTime,
        arrivalTime: bookingData.returnFlight.flight.arrivalTime,
        cabinCode: bookingData.returnFlight.cabinCode,
        fare: bookingData.returnFlight.fare
      });
    }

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
        Utils.showAlert("#booking-alert-box", err.message || "A selected seat was just taken. Please select another seat.");
        goToStep(4);
      } else {
        Utils.showAlert("#booking-alert-box", err.message || "Failed to create reservation. Please try again.");
      }
    }
  });

  // Initialize Flow and Preload Async Data
  try {
    initPassengerForms();
    await loadSeatMaps();
    await loadExtraServices();
    updatePriceSummary();
  } catch (initErr) {
    console.error("Booking page initialization error:", initErr);
  }
});
