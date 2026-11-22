// Airline Configuration and Environment Settings
const CONFIG = {
  AIRLINE_NAME: "SHSU Airlines",
  API_BASE_URL: "http://localhost:8080/api",
  GOOGLE_CLIENT_ID: "", // Configurable Google Client ID
  TIMEZONE: "America/Chicago",
  TIMEZONE_LABEL: "CT",
  CURRENCY_SYMBOL: "$",
  // Mock mode is enabled by default so frontend functions flawlessly even if Docker/Backend is not currently running.
  // When backend is active, it automatically falls back or can be toggled.
  USE_MOCK_FALLBACK: true,
  HOLD_DURATION_MINUTES: 15
};

window.CONFIG = CONFIG;
