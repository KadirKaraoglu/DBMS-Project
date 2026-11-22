/**
 * Payment Simulation Logic
 * Strictly adheres to API.md:
 * - POST /reservations/{pnr}/payments with { "outcome": "SUCCESS" } or { "outcome": "FAILURE" }
 * - Failure returns HTTP 200 with status: "FAILED" (checked directly, not via catch)
 * - Countdown computed from holdExpiresAt; reloads booking on expiry
 * - Reservation details from GET /reservations/{pnr} (totals.total, totals.tickets, totals.extras, payments[])
 */

document.addEventListener("DOMContentLoaded", async () => {
  const urlParams = new URLSearchParams(window.location.search);
  const pnr = urlParams.get("pnr") || sessionStorage.getItem("active_booking_pnr");

  if (!pnr) {
    window.location.href = "index.html";
    return;
  }

  const pnrDisplay = document.getElementById("booking-pnr-display");
  const statusBadge = document.getElementById("booking-status-badge");
  const breakdownContainer = document.getElementById("order-breakdown-container");
  const totalAmountDisplay = document.getElementById("payment-total-amount");
  const payBtnAmount = document.getElementById("pay-button-amount");
  const timerDisplay = document.getElementById("payment-timer-display");
  const paySuccessBtn = document.getElementById("pay-success-btn");
  const payFailBtn = document.getElementById("pay-fail-btn");
  const attemptsContainer = document.getElementById("payment-attempts-container");
  const attemptsList = document.getElementById("payment-attempts-list");

  pnrDisplay.textContent = pnr;

  let reservation = null;
  let timerInterval = null;

  await loadBooking();

  // Load and render booking details
  async function loadBooking() {
    Utils.clearAlert("#payment-alert-box");
    try {
      reservation = await Api.request(`/reservations/${pnr}`);
      renderBooking();
      startHoldCountdown();
    } catch (err) {
      Utils.showAlert("#payment-alert-box", err);
    }
  }

  function renderBooking() {
    if (!reservation) return;

    // Check status
    if (reservation.status === "CONFIRMED") {
      window.location.href = `confirmation.html?pnr=${pnr}`;
      return;
    }

    if (reservation.status === "CANCELLED") {
      statusBadge.className = "badge bg-danger text-white";
      statusBadge.textContent = "Cancelled / Expired";
      paySuccessBtn.disabled = true;
      payFailBtn.disabled = true;
      if (timerInterval) clearInterval(timerInterval);
      timerDisplay.textContent = "00:00";
      Utils.showAlert("#payment-alert-box", "This reservation has expired or was cancelled.", "danger");
      return;
    }

    statusBadge.className = "badge bg-warning text-dark";
    statusBadge.textContent = "Pending Payment";

    // Build breakdown rows from totals & tickets
    let html = "";
    const totals = reservation.totals || {};
    const ticketsTotal = totals.tickets !== undefined ? totals.tickets : 0;
    const extrasTotal = totals.extras !== undefined ? totals.extras : 0;
    const grandTotal = totals.total !== undefined ? totals.total : 0;

    // Flights summary
    if (reservation.flights && reservation.flights.length > 0) {
      reservation.flights.forEach(f => {
        html += `
          <div class="d-flex justify-content-between mb-2">
            <span>Flight <strong>${Utils.formatFlightNo(f.flightNo)}</strong> (${f.from} → ${f.to})</span>
            <span class="text-muted small">${Utils.formatDateTime(f.departureTime)}</span>
          </div>
        `;
      });
    }

    // Tickets & Extras summary lines
    html += `
      <div class="d-flex justify-content-between mt-3 pt-2 border-top">
        <span>Flight Tickets Subtotal</span>
        <span class="fw-semibold">${Utils.formatCurrency(ticketsTotal)}</span>
      </div>
      <div class="d-flex justify-content-between my-1">
        <span>Extra Services Subtotal</span>
        <span class="fw-semibold">${Utils.formatCurrency(extrasTotal)}</span>
      </div>
    `;

    breakdownContainer.innerHTML = html;
    totalAmountDisplay.textContent = Utils.formatCurrency(grandTotal);
    payBtnAmount.textContent = Utils.formatCurrency(grandTotal);

    // Payment attempts list
    if (reservation.payments && reservation.payments.length > 0) {
      attemptsContainer.style.display = "block";
      attemptsList.innerHTML = reservation.payments.map(p => `
        <div class="d-flex justify-content-between align-items-center py-2 border-bottom small">
          <div>
            <span class="badge ${p.status === 'SUCCEEDED' ? 'bg-success' : p.status === 'REFUNDED' ? 'bg-warning text-dark' : 'bg-danger'} me-1">
              ${p.status}
            </span>
            <span class="text-muted ms-1">${Utils.formatDateTime(p.attemptedAt)}</span>
          </div>
          <span class="fw-bold">${Utils.formatCurrency(p.amount)}</span>
        </div>
      `).join("");
    } else {
      attemptsContainer.style.display = "none";
    }
  }

  function startHoldCountdown() {
    if (timerInterval) clearInterval(timerInterval);
    if (!reservation || !reservation.holdExpiresAt || reservation.status !== "PENDING") {
      timerDisplay.textContent = "--:--";
      return;
    }

    // Central Time parsing
    // holdExpiresAt e.g. "2026-11-20T14:54:00"
    const expStr = reservation.holdExpiresAt;
    const [dPart, tPart] = expStr.split("T");
    const [y, mo, da] = dPart.split("-").map(Number);
    const [h, mi, s = 0] = tPart.split(":").map(Number);
    // Reference timestamp
    const targetTime = Date.UTC(y, mo - 1, da, h, mi, s);

    function update() {
      // Calculate current Texas time in UTC milliseconds representation
      const now = new Date();
      // Formatter in America/Chicago
      const formatter = new Intl.DateTimeFormat("en-CA", {
        timeZone: (window.CONFIG && CONFIG.TIMEZONE) ? CONFIG.TIMEZONE : "America/Chicago",
        year: "numeric", month: "2-digit", day: "2-digit",
        hour: "2-digit", minute: "2-digit", second: "2-digit", hour12: false
      });
      const p = formatter.formatToParts(now);
      const ny = parseInt(p.find(x => x.type === "year").value, 10);
      const nm = parseInt(p.find(x => x.type === "month").value, 10);
      const nd = parseInt(p.find(x => x.type === "day").value, 10);
      const nh = parseInt(p.find(x => x.type === "hour").value, 10);
      const nmi = parseInt(p.find(x => x.type === "minute").value, 10);
      const ns = parseInt(p.find(x => x.type === "second").value, 10);
      const currentCtTime = Date.UTC(ny, nm - 1, nd, nh, nmi, ns);

      const diff = targetTime - currentCtTime;

      if (diff <= 0) {
        clearInterval(timerInterval);
        timerDisplay.textContent = "00:00";
        paySuccessBtn.disabled = true;
        payFailBtn.disabled = true;
        Utils.showAlert("#payment-alert-box", "Seat hold has expired. Reloading reservation status...", "warning");
        loadBooking();
        return;
      }

      const totalSecs = Math.floor(diff / 1000);
      const mins = Math.floor(totalSecs / 60);
      const secs = totalSecs % 60;
      timerDisplay.textContent = `${String(mins).padStart(2, "0")}:${String(secs).padStart(2, "0")}`;
    }

    update();
    timerInterval = setInterval(update, 1000);
  }

  // Pay Success Button (calls POST /reservations/{pnr}/payments with { "outcome": "SUCCESS" })
  paySuccessBtn.addEventListener("click", async () => {
    paySuccessBtn.disabled = true;
    payFailBtn.disabled = true;
    paySuccessBtn.innerHTML = `<span class="spinner-border spinner-border-sm me-2"></span>Processing Payment...`;
    Utils.clearAlert("#payment-alert-box");

    try {
      const res = await Api.request(`/reservations/${pnr}/payments`, {
        method: "POST",
        body: JSON.stringify({ outcome: "SUCCESS" })
      });

      if (res && res.status === "SUCCEEDED") {
        window.location.href = `confirmation.html?pnr=${pnr}`;
      } else {
        // Unexpected non-success
        paySuccessBtn.disabled = false;
        payFailBtn.disabled = false;
        paySuccessBtn.innerHTML = `<i class="bi bi-credit-card-2-front-fill me-2"></i>Pay ${payBtnAmount.textContent} (Simulate Success)`;
        Utils.showAlert("#payment-alert-box", "Payment was not completed. Status: " + (res ? res.status : "Unknown"), "warning");
        await loadBooking();
      }
    } catch (err) {
      paySuccessBtn.disabled = false;
      payFailBtn.disabled = false;
      paySuccessBtn.innerHTML = `<i class="bi bi-credit-card-2-front-fill me-2"></i>Pay ${payBtnAmount.textContent} (Simulate Success)`;
      Utils.showAlert("#payment-alert-box", err);
      await loadBooking();
    }
  });

  // Simulate Failure Button (calls POST /reservations/{pnr}/payments with { "outcome": "FAILURE" })
  payFailBtn.addEventListener("click", async () => {
    paySuccessBtn.disabled = true;
    payFailBtn.disabled = true;
    payFailBtn.innerHTML = `<span class="spinner-border spinner-border-sm me-2"></span>Simulating Decline...`;
    Utils.clearAlert("#payment-alert-box");

    try {
      const res = await Api.request(`/reservations/${pnr}/payments`, {
        method: "POST",
        body: JSON.stringify({ outcome: "FAILURE" })
      });

      paySuccessBtn.disabled = false;
      payFailBtn.disabled = false;
      payFailBtn.innerHTML = `<i class="bi bi-x-octagon me-2"></i>Simulate Failure`;

      // API returns 200 with status: "FAILED"
      if (res && res.status === "FAILED") {
        Utils.showAlert("#payment-alert-box", "Payment was simulated as DECLINED. You can retry while your seat hold is active.", "warning");
      }
      await loadBooking();
    } catch (err) {
      paySuccessBtn.disabled = false;
      payFailBtn.disabled = false;
      payFailBtn.innerHTML = `<i class="bi bi-x-octagon me-2"></i>Simulate Failure`;
      Utils.showAlert("#payment-alert-box", err);
      await loadBooking();
    }
  });
});
