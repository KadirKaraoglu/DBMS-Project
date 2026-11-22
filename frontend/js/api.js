/**
 * API Client for SHSU Airlines
 * Strictly adheres to API.md and frontend/CLAUDE.md:
 * - Single source of truth for REST calls to http://localhost:8080/api
 * - Automatically injects Authorization: Bearer <token>
 * - Standardized error handling ({ status, code, message, fieldErrors })
 * - Never invents data or falls back to mock data
 */

const Api = (() => {
  const TOKEN_KEY = "shsu_auth_token";
  const USER_KEY = "shsu_auth_user";

  function getToken() {
    return sessionStorage.getItem(TOKEN_KEY);
  }

  function setToken(token) {
    if (token) {
      sessionStorage.setItem(TOKEN_KEY, token);
    } else {
      sessionStorage.removeItem(TOKEN_KEY);
    }
  }

  function getCurrentUser() {
    const raw = sessionStorage.getItem(USER_KEY);
    try {
      return raw ? JSON.parse(raw) : null;
    } catch {
      return null;
    }
  }

  function setCurrentUser(user) {
    if (user) {
      sessionStorage.setItem(USER_KEY, JSON.stringify(user));
    } else {
      sessionStorage.removeItem(USER_KEY);
    }
  }

  function logout() {
    sessionStorage.removeItem(TOKEN_KEY);
    sessionStorage.removeItem(USER_KEY);
    window.location.href = "login.html";
  }

  /**
   * Primary fetch wrapper
   */
  async function request(endpoint, options = {}) {
    const baseUrl = (window.CONFIG && CONFIG.API_BASE_URL) ? CONFIG.API_BASE_URL : "http://localhost:8080/api";
    const url = `${baseUrl}${endpoint}`;

    const headers = {
      ...(options.headers || {})
    };

    // Include Content-Type for JSON payloads
    if (options.body && typeof options.body === "string" && !headers["Content-Type"]) {
      headers["Content-Type"] = "application/json";
    }

    const token = getToken();
    if (token) {
      headers["Authorization"] = `Bearer ${token}`;
    }

    let response;
    try {
      response = await fetch(url, {
        ...options,
        headers
      });
    } catch (networkErr) {
      console.error("Network/connection error calling API:", networkErr);
      throw {
        status: 0,
        code: "NETWORK_ERROR",
        message: "Unable to reach airline server. Please ensure the backend is running at http://localhost:8080.",
        fieldErrors: []
      };
    }

    // Handle 204 No Content
    if (response.status === 204) {
      return null;
    }

    // Try parsing response body
    let data = null;
    const contentType = response.headers.get("content-type");
    if (contentType && contentType.includes("application/json")) {
      try {
        data = await response.json();
      } catch (jsonErr) {
        data = null;
      }
    } else {
      try {
        data = await response.text();
      } catch {
        data = null;
      }
    }

    if (!response.ok) {
      // 401 Unauthorized handling
      if (response.status === 401) {
        const isAuthPage = window.location.pathname.endsWith("login.html") || window.location.pathname.endsWith("register.html");
        if (!isAuthPage) {
          sessionStorage.removeItem(TOKEN_KEY);
          sessionStorage.removeItem(USER_KEY);
          const currentPath = window.location.pathname.split("/").pop() + window.location.search;
          window.location.href = `login.html?returnUrl=${encodeURIComponent(currentPath)}`;
        }
      }

      // 403 Forbidden handling (customer trying to access admin)
      if (response.status === 403) {
        if (window.location.pathname.includes("/admin/")) {
          window.location.href = "../index.html";
        }
      }

      const standardError = {
        status: response.status,
        code: (data && data.code) ? data.code : `HTTP_${response.status}`,
        message: (data && data.message) ? data.message : (typeof data === "string" && data ? data : "Request failed."),
        fieldErrors: (data && Array.isArray(data.fieldErrors)) ? data.fieldErrors : []
      };

      throw standardError;
    }

    return data;
  }

  return {
    getToken,
    setToken,
    getCurrentUser,
    setCurrentUser,
    logout,
    request
  };
})();

window.Api = Api;
