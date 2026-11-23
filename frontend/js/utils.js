/**
 * Utility functions for SHSU Airlines
 * Strictly follows CLAUDE.md & API.md guidelines:
 * - Central Time formatting without browser timezone drift
 * - USD currency formatting ($1,234.00)
 * - Flight number formatting (SH101 -> SH 101)
 * - Error banner & inline validation display
 */

const Utils = {
  /**
   * Escapes a value before it goes into HTML (innerHTML, template strings).
   * Names, emails and messages come from users; without this, a name like
   * <img src=x onerror=...> would run as code on every page that shows it.
   */
  escapeHtml(value) {
    if (value === null || value === undefined) return "";
    return String(value)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  },

  /**
   * Calculates Texas Central Time today date string (YYYY-MM-DD).
   * Does NOT use UTC toISOString to prevent date shift after 6 PM CT.
   */
  getTodayStr(offsetDays = 0) {
    const tz = (window.CONFIG && CONFIG.TIMEZONE) ? CONFIG.TIMEZONE : "America/Chicago";
    const formatter = new Intl.DateTimeFormat("en-CA", {
      timeZone: tz,
      year: "numeric",
      month: "2-digit",
      day: "2-digit"
    });
    const parts = formatter.formatToParts(new Date());
    const year = parseInt(parts.find(p => p.type === "year").value, 10);
    const month = parseInt(parts.find(p => p.type === "month").value, 10);
    const day = parseInt(parts.find(p => p.type === "day").value, 10);

    const d = new Date(Date.UTC(year, month - 1, day + offsetDays));
    const y = d.getUTCFullYear();
    const m = String(d.getUTCMonth() + 1).padStart(2, "0");
    const da = String(d.getUTCDate()).padStart(2, "0");
    return `${y}-${m}-${da}`;
  },

  /**
   * Formats ISO date-time string (e.g. "2026-11-20T06:15:00" or "2026-11-20T06:15")
   * without browser timezone shift. Output: "Fri, Nov 20, 2026, 6:15 AM CT"
   */
  formatDateTime(isoStr) {
    if (!isoStr) return "";
    const [datePart, timePart = "00:00"] = isoStr.split("T");
    const formattedDate = this.formatDate(datePart);
    const formattedTime = this.formatTime(timePart);
    return `${formattedDate}, ${formattedTime}`;
  },

  /**
   * Formats ISO date "YYYY-MM-DD" into "Fri, Nov 20, 2026"
   */
  formatDate(dateStr) {
    if (!dateStr) return "";
    const cleanDate = dateStr.includes("T") ? dateStr.split("T")[0] : dateStr;
    const [year, month, day] = cleanDate.split("-").map(Number);
    const d = new Date(Date.UTC(year, month - 1, day));
    const dayNames = ["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"];
    const monthNames = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"];
    return `${dayNames[d.getUTCDay()]}, ${monthNames[d.getUTCMonth()]} ${day}, ${year}`;
  },

  /**
   * Formats time string (either "06:15:00", "06:15", or full "2026-11-20T06:15:00")
   * into "6:15 AM CT"
   */
  formatTime(timeOrIso) {
    if (!timeOrIso) return "";
    const timeStr = timeOrIso.includes("T") ? timeOrIso.split("T")[1] : timeOrIso;
    const [hStr, mStr] = timeStr.split(":");
    const h = parseInt(hStr, 10);
    const m = parseInt(mStr || "0", 10);
    const period = h >= 12 ? "PM" : "AM";
    const hour12 = h % 12 === 0 ? 12 : h % 12;
    const minPadded = String(m).padStart(2, "0");
    const label = (window.CONFIG && CONFIG.TIMEZONE_LABEL) ? CONFIG.TIMEZONE_LABEL : "CT";
    return `${hour12}:${minPadded} ${period} ${label}`;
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
    const clean = String(flightNo).trim();
    if (clean.startsWith("SH") && !clean.includes(" ")) {
      return "SH " + clean.substring(2);
    }
    return clean;
  },

  /**
   * Calculates flight duration between departure and arrival ISO strings or times.
   * Example: "2026-11-20T13:50:00" and "2026-11-20T15:00:00" -> "1h 10m"
   */
  formatDuration(depIso, arrIso) {
    if (!depIso || !arrIso) return "";
    const depTime = depIso.includes("T") ? depIso.split("T")[1] : depIso;
    const arrTime = arrIso.includes("T") ? arrIso.split("T")[1] : arrIso;

    const [dh, dm] = depTime.split(":").map(Number);
    const [ah, am] = arrTime.split(":").map(Number);

    let diffMinutes = (ah * 60 + am) - (dh * 60 + dm);
    if (diffMinutes < 0) diffMinutes += 24 * 60; // Next day arrival
    const hours = Math.floor(diffMinutes / 60);
    const mins = diffMinutes % 60;
    return `${hours}h ${mins}m`;
  },

  /**
   * Calculates remaining hold seconds between now and an ISO date in Central Time (America/Chicago).
   * Prevents premature expiration on machines outside Texas / US Central time zone.
   */
  getRemainingHoldSeconds(expiresAtIso) {
    if (!expiresAtIso) return 0;
    try {
      const expStr = expiresAtIso.includes("Z") ? expiresAtIso.replace("Z", "") : expiresAtIso;
      const [dPart, tPart] = expStr.split("T");
      const [y, mo, da] = dPart.split("-").map(Number);
      const [h, mi, s = 0] = tPart.split(":").map(Number);
      const targetUtc = Date.UTC(y, mo - 1, da, h, mi, Math.floor(s));

      const now = new Date();
      const tz = (window.CONFIG && CONFIG.TIMEZONE) ? CONFIG.TIMEZONE : "America/Chicago";
      const formatter = new Intl.DateTimeFormat("en-CA", {
        timeZone: tz,
        year: "numeric", month: "2-digit", day: "2-digit",
        hour: "2-digit", minute: "2-digit", second: "2-digit", hour12: false
      });
      const parts = formatter.formatToParts(now);
      const ny = parseInt(parts.find(x => x.type === "year").value, 10);
      const nmo = parseInt(parts.find(x => x.type === "month").value, 10);
      const nda = parseInt(parts.find(x => x.type === "day").value, 10);
      const nh = parseInt(parts.find(x => x.type === "hour").value, 10);
      const nmi = parseInt(parts.find(x => x.type === "minute").value, 10);
      const ns = parseInt(parts.find(x => x.type === "second").value, 10);
      const currentCtUtc = Date.UTC(ny, nmo - 1, nda, nh, nmi, ns);

      return Math.floor((targetUtc - currentCtUtc) / 1000);
    } catch (e) {
      console.warn("Error calculating hold seconds", e);
      return 0;
    }
  },

  /**
   * Creates an alert message banner above a form or inside a container.
   * Accepts either an error string or API error object { message, fieldErrors }.
   */
  showAlert(container, errorOrMessage, type = "danger") {
    if (typeof container === "string") {
      container = document.querySelector(container);
    }
    if (!container) return;

    this.clearAlert(container);

    let messageText = "An error occurred.";
    let fieldErrors = [];

    if (typeof errorOrMessage === "string") {
      messageText = errorOrMessage;
    } else if (errorOrMessage && typeof errorOrMessage === "object") {
      messageText = errorOrMessage.message || "An unexpected error occurred.";
      if (Array.isArray(errorOrMessage.fieldErrors)) {
        fieldErrors = errorOrMessage.fieldErrors;
      }
    }

    const alertDiv = document.createElement("div");
    alertDiv.className = `alert alert-${type} alert-dismissible fade show custom-alert shadow-sm`;
    alertDiv.role = "alert";

    const iconClass = type === "success" ? "bi-check-circle-fill" : "bi-exclamation-triangle-fill";
    let content = `<div><i class="bi ${iconClass} me-2"></i><strong>${this.escapeHtml(messageText)}</strong></div>`;

    if (fieldErrors.length > 0) {
      content += `<ul class="mb-0 mt-2 ps-3 small">`;
      fieldErrors.forEach(err => {
        content += `<li>${this.escapeHtml(err.message || err.field || err)}</li>`;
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
   * Renders inline validation errors under specific form inputs
   */
  showFieldErrors(form, fieldErrors) {
    if (!form || !Array.isArray(fieldErrors)) return;
    fieldErrors.forEach(err => {
      const field = form.querySelector(`[name="${err.field}"]`) || form.querySelector(`#${err.field}`);
      if (field) {
        field.classList.add("is-invalid");
        let feedback = field.parentNode.querySelector(".invalid-feedback");
        if (!feedback) {
          feedback = document.createElement("div");
          feedback.className = "invalid-feedback";
          field.parentNode.appendChild(feedback);
        }
        feedback.textContent = err.message;
      }
    });
  }
};

window.Utils = Utils;
