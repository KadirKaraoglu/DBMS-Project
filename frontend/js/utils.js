/**
 * Utility functions for SHSU Airlines
 * Strictly follows CLAUDE.md guidelines:
 * - Central Time formatting without timezone offset conversions
 * - USD currency formatting ($1,234.00)
 * - Flight number formatting (SH101 -> SH 101)
 */

const Utils = {
  /**
   * Formats ISO date-time string (e.g. "2026-11-20T06:15:00" or "2026-11-20T06:15")
   * without browser timezone shift. Output: "Mon, Nov 20, 2026, 6:15 AM CT"
   */
  formatDateTime(isoStr) {
    if (!isoStr) return "";
    const [datePart, timePart = "00:00"] = isoStr.split("T");
    const formattedDate = this.formatDate(datePart);
    const formattedTime = this.formatTime(timePart);
    return `${formattedDate}, ${formattedTime}`;
  },

  /**
   * Formats ISO date "YYYY-MM-DD" into "Mon, Nov 20, 2026"
   */
  formatDate(dateStr) {
    if (!dateStr) return "";
    const [year, month, day] = dateStr.split("-").map(Number);
    // Use UTC date to avoid local timezone drift
    const d = new Date(Date.UTC(year, month - 1, day));
    const dayNames = ["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"];
    const monthNames = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"];
    return `${dayNames[d.getUTCDay()]}, ${monthNames[d.getUTCMonth()]} ${day}, ${year}`;
  },

  /**
   * Formats time part "HH:MM:SS" or "HH:MM" into "6:15 AM CT"
   */
  formatTime(timeStr) {
    if (!timeStr) return "";
    const [h, m] = timeStr.split(":").map(Number);
    const period = h >= 12 ? "PM" : "AM";
    const hour12 = h % 12 === 0 ? 12 : h % 12;
    const minPadded = String(m).padStart(2, "0");
    return `${hour12}:${minPadded} ${period} ${CONFIG.TIMEZONE_LABEL}`;
  },

  /**
   * Formats money into USD ($1,234.00)
   */
  formatCurrency(amount) {
    const num = Number(amount) || 0;
    return "$" + num.toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  },

  /**
   * Formats flight number SH101 -> SH 101
   */
  formatFlightNo(flightNo) {
    if (!flightNo) return "";
    if (flightNo.startsWith("SH") && !flightNo.includes(" ")) {
      return "SH " + flightNo.substring(2);
    }
    return flightNo;
  },

  /**
   * Formats flight duration in minutes into "2h 35m"
   */
  formatDuration(depTimeStr, arrTimeStr) {
    if (!depTimeStr || !arrTimeStr) return "";
    const [dh, dm] = depTimeStr.split(":").map(Number);
    const [ah, am] = arrTimeStr.split(":").map(Number);
    let diffMinutes = (ah * 60 + am) - (dh * 60 + dm);
    if (diffMinutes < 0) diffMinutes += 24 * 60; // next day
    const hours = Math.floor(diffMinutes / 60);
    const mins = diffMinutes % 60;
    return `${hours}h ${mins}m`;
  },

  /**
   * Creates an alert message banner above a form or inside a container
   */
  showAlert(container, message, type = "danger", fieldErrors = []) {
    if (typeof container === "string") {
      container = document.querySelector(container);
    }
    if (!container) return;

    // Clear previous alerts
    this.clearAlert(container);

    const alertDiv = document.createElement("div");
    alertDiv.className = `alert alert-${type} alert-dismissible fade show custom-alert shadow-sm`;
    alertDiv.role = "alert";

    let content = `<div><i class="bi bi-exclamation-triangle-fill me-2"></i><strong>${message}</strong></div>`;
    if (fieldErrors && fieldErrors.length > 0) {
      content += `<ul class="mb-0 mt-2 ps-3">`;
      fieldErrors.forEach(err => {
        content += `<li>${err.message || err}</li>`;
      });
      content += `</ul>`;
    }

    content += `<button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Close"></button>`;
    alertDiv.innerHTML = content;
    container.prepend(alertDiv);
  },

  clearAlert(container) {
    if (typeof container === "string") {
      container = document.querySelector(container);
    }
    if (!container) return;
    const oldAlert = container.querySelector(".alert");
    if (oldAlert) oldAlert.remove();

    // Clear inline field errors
    container.querySelectorAll(".is-invalid").forEach(el => el.classList.remove("is-invalid"));
    container.querySelectorAll(".invalid-feedback").forEach(el => el.remove());
  },

  /**
   * Renders inline validation errors under inputs
   */
  showFieldErrors(form, fieldErrors) {
    if (!form || !fieldErrors) return;
    fieldErrors.forEach(err => {
      const field = form.querySelector(`[name="${err.field}"]`) || form.querySelector(`#${err.field}`);
      if (field) {
        field.classList.add("is-invalid");
        const feedback = document.createElement("div");
        feedback.className = "invalid-feedback";
        feedback.innerText = err.message;
        field.parentNode.appendChild(feedback);
      }
    });
  },

  /**
   * Toast notification helper
   */
  showToast(title, message, type = "success") {
    let container = document.getElementById("toast-container");
    if (!container) {
      container = document.createElement("div");
      container.id = "toast-container";
      container.className = "toast-container position-fixed bottom-0 end-0 p-3";
      document.body.appendChild(container);
    }

    const toastId = "toast_" + Date.now();
    const bgClass = type === "success" ? "text-bg-success" : type === "danger" ? "text-bg-danger" : "text-bg-primary";
    const toastHtml = `
      <div id="${toastId}" class="toast align-items-center ${bgClass} border-0" role="alert" aria-live="assertive" aria-atomic="true">
        <div class="d-flex">
          <div class="toast-body">
            <strong>${title}:</strong> ${message}
          </div>
          <button type="button" class="btn-close btn-close-white me-2 m-auto" data-bs-dismiss="toast" aria-label="Close"></button>
        </div>
      </div>
    `;
    container.insertAdjacentHTML("beforeend", toastHtml);
    const toastEl = document.getElementById(toastId);
    if (window.bootstrap) {
      const bsToast = new bootstrap.Toast(toastEl, { delay: 4000 });
      bsToast.show();
      toastEl.addEventListener("hidden.bs.toast", () => toastEl.remove());
    }
  }
};

window.Utils = Utils;
