/**
 * Payment Simulation Logic: Hold countdown, Pay Success / Failure buttons, and attempt logs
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
    try {
      reservation = await Api.request(`/reservations/${pnr}`);
      renderBooking();
      startHoldCountdown();
    } catch (err) {
      Utils.showAlert("#payment-alert-box", err.message || "Failed to load booking details.");
    }
  }

  function renderBooking() {
    if (!reservation) return;

    // Status
    if (reservation.status === "CONFIRMED") {
      window.location.href = `confirmation.html?pnr=${pnr}`;
      return;
    }

    if (reservation.status === "CANCELLED") {
      statusBadge.className = "badge-pill-custom badge-cancelled";
      statusBadge.textContent = "Cancelled / Expired";
      paySuccessBtn.disabled = true;
      payFailBtn.disabled = true;
      Utils.showAlert("#payment-alert-box", "This reservation has expired or was cancelled.", "danger");
      return;
    }

    statusBadge.className = "badge-pill-custom badge-pending";
    statusBadge.textContent = "Pending Payment";

    // Build breakdown rows
    const paxCount = reservation.passengers ? reservation.passengers.length : 1;
    let html = "";

    // Flights
    if (reservation.flights) {
      reservation.flights.forEach(f => {
        const fare = f.fare || 119.00;
        const sub = fare * paxCount;
        html += `
          <div class="d-flex justify-content-between mb-2">
            <span>Flight ${Utils.formatFlightNo(f.flightNo)} (${f.originAirport} → ${f.destinationAirport}) × ${paxCount} pax</span>
            <span class="fw-semibold">${Utils.formatCurrency(sub)}</span>
          </div>
        `;
      });
    }

    // Extras
    let extrasSum = 0;
    if (reservation.passengers) {
      reservation.passengers.forEach(p => {
        if (p.ticket && p.ticket.extras) {
          p.ticket.extras.forEach(ext => {
            extrasSum += ext.pricePaid;
            html += `
              <div class="d-flex justify-content-between mb-1 small text-muted">
                <span>↳ ${ext.name} (${p.firstName})</span>
                <span>${Utils.formatCurrency(ext.pricePaid)}</span>
              </div>
            `;
          });
        }
      });
    }

    breakdownContainer.innerHTML = html;
    const grandTotal = reservation.totalAmount || 154.00;
    totalAmountDisplay.textContent = Utils.formatCurrency(grandTotal);
    payBtnAmount.textContent = Utils.formatCurrency(grandTotal);

    // Payment attempts
    if (reservation.payments && reservation.payments.length > 0) {
      attemptsContainer.style.display = "block";
      attemptsList.innerHTML = reservation.payments.map(p => `
        <div class="d-flex justify-content-between align-items-center py-1 border-bottom small">
          <div>
            <span class="badge ${p.status === 'SUCCEEDED' ? 'bg-success' : p.status === 'REFUNDED' ? 'bg-warning text-dark' : 'bg-danger'} me-1">
              ${p.status}
            </span>
            <span class="text-muted">${Utils.formatDateTime(p.paidAt)}</span>
          </div>
          <span class="fw-bold">${Utils.formatCurrency(p.amount)}</span>
        </div>
      `).join("");
    }
  }

  function startHoldCountdown() {
    if (timerInterval) clearInterval(timerInterval);

    // 15-minute countdown from creation or holdExpiresAt
    let targetTime = reservation.holdExpiresAt
      ? new Date(reservation.holdExpiresAt).getTime()
      : Date.now() + 15 * 60 * 1000;

    function update() {
      const now = Date.now();
      const diff = targetTime - now;

      if (diff <= 0) {
        clearInterval(timerInterval);
        timerDisplay.textContent = "00:00";
        paySuccessBtn.disabled = true;
        payFailBtn.disabled = true;
        Utils.showAlert("#payment-alert-box", "Seat hold has expired. This booking has been cancelled.", "danger");
        return;
      }

      const mins = Math.floor(diff / 60000);
      const secs = Math.floor((diff % 60000) / 1000);
      timerDisplay.textContent = `${String(mins).padStart(2, "0")}:${String(secs).padStart(2, "0")}`;
    }

    update();
    timerInterval = setInterval(update, 1000);
  }

  // Pay Success Button
  paySuccessBtn.addEventListener("click", async () => {
    paySuccessBtn.disabled = true;
    payFailBtn.disabled = true;
    paySuccessBtn.innerHTML = `<span class="spinner-border spinner-border-sm me-2"></span>Processing Transaction...`;

    try {
      await Api.request(`/reservations/${pnr}/payments`, {
        method: "POST",
        body: JSON.stringify({ simulateFailure: false })
      });
      window.location.href = `confirmation.html?pnr=${pnr}`;
    } catch (err) {
      paySuccessBtn.disabled = false;
      payFailBtn.disabled = false;
      paySuccessBtn.innerHTML = `<i class="bi bi-credit-card-2-front-fill me-2"></i>Pay ${payBtnAmount.textContent} (Simulate Success)`;
      Utils.showAlert("#payment-alert-box", err.message || "Payment transaction failed.");
      loadBooking();
    }
  });

  // Simulate Failure Button
  payFailBtn.addEventListener("click", async () => {
    payFailBtn.disabled = true;
    payFailBtn.innerHTML = `<span class="spinner-border spinner-border-sm me-2"></span>Simulating Decline...`;

    try {
      await Api.request(`/reservations/${pnr}/payments`, {
        method: "POST",
        body: JSON.stringify({ simulateFailure: true })
      });
    } catch (err) {
      payFailBtn.disabled = false;
      payFailBtn.innerHTML = `<i class="bi bi-x-octagon me-2"></i>Simulate Failure`;
      Utils.showAlert("#payment-alert-box", "Simulated card transaction declined. Your seats are still held; you can retry payment.", "warning");
      loadBooking();
    }
  });
});
