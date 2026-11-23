// Admin Navigation & Auth Guard
(function() {
  const token = Api.getToken();
  const user = Api.getCurrentUser();
  if (!token) {
    const returnUrl = encodeURIComponent(window.location.pathname + window.location.search);
    window.location.href = `../login.html?returnUrl=${returnUrl}`;
    return;
  }
  if (!user || user.role !== "ADMIN") {
    // 403 FORBIDDEN: a customer reached an admin page; send them home.
    window.location.href = "../index.html";
    return;
  }

  document.addEventListener("DOMContentLoaded", () => {
    const mount = document.getElementById("admin-sidebar-mount");
    if (!mount) return;

    const path = window.location.pathname.split("/").pop() || "dashboard.html";

    const navItems = [
      { file: "dashboard.html", label: "Dashboard", icon: "bi-speedometer2" },
      { file: "flights.html", label: "Flights", icon: "bi-airplane" },
      { file: "crew.html", label: "Crew Members", icon: "bi-people" },
      { file: "airports.html", label: "Airports", icon: "bi-geo-alt" },
      { file: "routes.html", label: "Routes", icon: "bi-diagram-3" },
      { file: "aircraft.html", label: "Aircraft", icon: "bi-box-seam" },
      { file: "extra-services.html", label: "Extra Services", icon: "bi-bag-plus" },
      { file: "reservations.html", label: "Reservations", icon: "bi-ticket-perforated" },
      { file: "emails.html", label: "Failed Emails", icon: "bi-envelope-exclamation" }
    ];

    const linksHtml = navItems.map(item => {
      const isActive = path === item.file || (item.file === "flights.html" && path === "flight-detail.html");
      return `
        <a href="${item.file}" class="admin-nav-item ${isActive ? 'active' : ''}">
          <i class="bi ${item.icon}"></i>${item.label}
        </a>
      `;
    }).join("");

    mount.innerHTML = `
      <aside class="admin-sidebar d-flex flex-column justify-content-between" style="width: 250px; flex-shrink: 0; min-height: 100vh;">
        <div>
          <!-- Brand Header -->
          <div class="p-3 border-bottom border-secondary d-flex align-items-center gap-2">
            <img src="../assets/logo-white.svg" alt="SHSU Airlines" style="height: 28px;">
            <div>
              <span class="fw-bold tracking-wide text-white d-block" style="font-size: 0.95rem;">SHSU AIRLINES</span>
              <span class="badge bg-warning text-dark text-uppercase" style="font-size: 0.65rem;">Administration</span>
            </div>
          </div>

          <!-- Navigation Links -->
          <nav class="mt-3">
            ${linksHtml}
          </nav>
        </div>

        <!-- User Info & Exit -->
        <div class="p-3 border-top border-secondary">
          <div class="small text-light opacity-75 mb-1 text-truncate" title="${Utils.escapeHtml(user.email || 'Admin')}">
            <i class="bi bi-person-circle me-1"></i>${Utils.escapeHtml(user.email || 'admin@example.com')}
          </div>
          <div class="d-flex gap-2 mt-2">
            <a href="../index.html" class="btn btn-outline-light btn-sm w-50">
              <i class="bi bi-box-arrow-up-right me-1"></i>Site
            </a>
            <button type="button" class="btn btn-danger btn-sm w-50" id="admin-logout-btn">
              <i class="bi bi-power me-1"></i>Logout
            </button>
          </div>
        </div>
      </aside>
    `;

    const logoutBtn = document.getElementById("admin-logout-btn");
    if (logoutBtn) {
      logoutBtn.addEventListener("click", () => {
        Api.logout();
        window.location.href = "../login.html";
      });
    }
  });
})();
