/**
 * Shared Top Navigation Bar Component
 * Automatically injects the brand navbar and synchronizes authentication state.
 */

document.addEventListener("DOMContentLoaded", () => {
  renderNavbar();
  renderFooter();
});

function renderNavbar() {
  const mountPoint = document.getElementById("navbar-mount");
  if (!mountPoint) return;

  const currentUser = Api.getCurrentUser();
  const currentPath = window.location.pathname;
  const isInsideAdmin = currentPath.includes("/admin/");
  const assetPrefix = isInsideAdmin ? "../" : "";

  let authLinksHtml = "";
  if (currentUser) {
    const displayName = currentUser.passenger
      ? `${currentUser.passenger.firstName} ${currentUser.passenger.lastName}`
      : currentUser.email.split("@")[0];

    const loyalty = currentUser.loyalty || currentUser.loyaltyAccount;
    const loyaltyBadge = loyalty
      ? `<span class="badge bg-warning text-dark ms-1"><i class="bi bi-star-fill me-1"></i>${loyalty.tier}</span>`
      : "";

    const isAdmin = currentUser.role === "ADMIN";

    authLinksHtml = `
      <div class="dropdown">
        <button class="btn btn-outline-secondary dropdown-toggle d-flex align-items-center gap-2 py-1 px-3" type="button" data-bs-toggle="dropdown" aria-expanded="false">
          <i class="bi bi-person-circle fs-5 text-secondary"></i>
          <span class="fw-semibold" id="navbar-user-name">${Utils.escapeHtml(displayName)}</span>
          <span id="navbar-user-badge">${loyaltyBadge}</span>
        </button>
        <ul class="dropdown-menu dropdown-menu-end shadow-sm">
          <li class="dropdown-header text-muted small">${Utils.escapeHtml(currentUser.email)}</li>
          <li><a class="dropdown-item" href="${assetPrefix}profile.html"><i class="bi bi-person me-2"></i>My Profile</a></li>
          <li><a class="dropdown-item" href="${assetPrefix}my-trips.html"><i class="bi bi-ticket-perforated me-2"></i>My Trips</a></li>
          ${isAdmin ? `<li><hr class="dropdown-divider"></li><li><a class="dropdown-item text-shsu" href="${assetPrefix}admin/dashboard.html"><i class="bi bi-speedometer2 me-2"></i>Admin Dashboard</a></li>` : ""}
          <li><hr class="dropdown-divider"></li>
          <li><button class="dropdown-item text-danger" onclick="Api.logout()"><i class="bi bi-box-arrow-right me-2"></i>Log Out</button></li>
        </ul>
      </div>
    `;
  } else {
    authLinksHtml = `
      <div class="d-flex align-items-center gap-2">
        <a href="${assetPrefix}login.html" class="btn btn-outline-shsu btn-sm">Log In</a>
        <a href="${assetPrefix}register.html" class="btn btn-shsu btn-sm">Sign Up</a>
      </div>
    `;
  }

  mountPoint.innerHTML = `
    <nav class="navbar navbar-expand-lg shsu-navbar sticky-top">
      <div class="container">
        <a class="brand-wrapper" href="${assetPrefix}index.html">
          <img src="${assetPrefix}assets/logo.svg" alt="SHSU Airlines" class="brand-logo" style="height: 32px;">
          <span class="brand-text">AIRLINES</span>
        </a>

        <button class="navbar-toggler border-0" type="button" data-bs-toggle="collapse" data-bs-target="#shsuNavbarContent">
          <span class="navbar-toggler-icon"></span>
        </button>

        <div class="collapse navbar-collapse" id="shsuNavbarContent">
          <ul class="navbar-nav me-auto mb-2 mb-lg-0 ms-lg-4">
            <li class="nav-item">
              <a class="nav-link ${currentPath.endsWith("index.html") || currentPath.endsWith("/") ? "active" : ""}" href="${assetPrefix}index.html">
                <i class="bi bi-search me-1"></i>Search Flights
              </a>
            </li>
            <li class="nav-item">
              <a class="nav-link ${currentPath.includes("my-trips") ? "active" : ""}" href="${assetPrefix}my-trips.html">
                <i class="bi bi-briefcase me-1"></i>My Trips
              </a>
            </li>
            <li class="nav-item">
              <a class="nav-link ${currentPath.includes("profile") ? "active" : ""}" href="${assetPrefix}profile.html">
                <i class="bi bi-person-badge me-1"></i>Profile & Loyalty
              </a>
            </li>
          </ul>

          <div class="d-flex align-items-center gap-3">
            ${authLinksHtml}
          </div>
        </div>
      </div>
    </nav>
  `;

  if (currentUser && (!currentUser.passenger || !currentUser.loyalty) && Api.getToken()) {
    Api.request("/me").then(me => {
      if (me) {
        Api.setCurrentUser(me);
        const nameEl = document.getElementById("navbar-user-name");
        const badgeEl = document.getElementById("navbar-user-badge");
        if (nameEl && me.passenger) {
          nameEl.textContent = `${me.passenger.firstName} ${me.passenger.lastName}`;
        }
        const meLoyalty = me.loyalty || me.loyaltyAccount;
        if (badgeEl && meLoyalty && meLoyalty.tier) {
          badgeEl.innerHTML = `<span class="badge bg-warning text-dark ms-1"><i class="bi bi-star-fill me-1"></i>${meLoyalty.tier}</span>`;
        }
      }
    }).catch(() => {});
  }
}

function renderFooter() {
  const mountPoint = document.getElementById("footer-mount");
  if (!mountPoint) return;

  const isInsideAdmin = window.location.pathname.includes("/admin/");
  const assetPrefix = isInsideAdmin ? "../" : "";

  mountPoint.innerHTML = `
    <footer class="bg-white border-top py-4 mt-5">
      <div class="container">
        <div class="row align-items-center">
          <div class="col-md-6 text-center text-md-start mb-3 mb-md-0">
            <div class="d-flex align-items-center justify-content-center justify-content-md-start gap-2 mb-2">
              <img src="${assetPrefix}assets/logo.svg" alt="SHSU Airlines" style="height: 22px;">
              <span class="fw-bold small text-secondary">SHSU AIRLINES</span>
            </div>
            <p class="text-muted small mb-0">
              COSC 3318 Database Management Project • Central Time (CT) System
            </p>
          </div>
          <div class="col-md-6 text-center text-md-end">
            <p class="text-muted small mb-0">
              Designed & Developed by Group 3 • Desktop Demo Edition
            </p>
          </div>
        </div>
      </div>
    </footer>
  `;
}

window.renderNavbar = renderNavbar;
window.renderFooter = renderFooter;
