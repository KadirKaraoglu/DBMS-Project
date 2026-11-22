/**
 * API Client for SHSU Airlines
 * Handles authentication headers, standardized error formatting,
 * session storage for JWT, and seamless mock fallback when backend is offline.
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
    return raw ? JSON.parse(raw) : null;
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
    const url = `${CONFIG.API_BASE_URL}${endpoint}`;
    const headers = {
      "Content-Type": "application/json",
      ...(options.headers || {})
    };

    const token = getToken();
    if (token) {
      headers["Authorization"] = `Bearer ${token}`;
    }

    try {
      const response = await fetch(url, {
        ...options,
        headers
      });

      if (response.status === 401) {
        setToken(null);
        setCurrentUser(null);
        const returnUrl = encodeURIComponent(window.location.pathname + window.location.search);
        window.location.href = `login.html?returnUrl=${returnUrl}`;
        throw { status: 401, code: "UNAUTHORIZED", message: "Please log in to continue." };
      }

      if (response.status === 403) {
        window.location.href = "index.html";
        throw { status: 403, code: "FORBIDDEN", message: "Access denied." };
      }

      const data = await response.json().catch(() => null);

      if (!response.ok) {
        throw data || {
          status: response.status,
          code: "REQUEST_FAILED",
          message: `Request failed with status ${response.status}`,
          fieldErrors: []
        };
      }

      return data;
    } catch (err) {
      // If server is not reachable and mock fallback is allowed, route to Mock handler
      if (CONFIG.USE_MOCK_FALLBACK && (!err.status || err.name === "TypeError")) {
        console.warn(`[API] Backend offline at ${url}. Using mock response for ${endpoint}`);
        return handleMockRequest(endpoint, options);
      }
      throw err;
    }
  }

  /**
   * Mock request router when backend is offline
   */
  async function handleMockRequest(endpoint, options = {}) {
    const method = (options.method || "GET").toUpperCase();
    const body = options.body ? JSON.parse(options.body) : null;

    // Simulate network delay
    await new Promise(r => setTimeout(r, 200));

    // GET /airports
    if (endpoint === "/airports" && method === "GET") {
      return MockData.airports;
    }

    // GET /routes/popular
    if (endpoint === "/routes/popular" && method === "GET") {
      return MockData.popularRoutes;
    }

    // GET /cabin-classes
    if (endpoint === "/cabin-classes" && method === "GET") {
      return MockData.cabinClasses;
    }

    // GET /extra-services
    if (endpoint === "/extra-services" && method === "GET") {
      return MockData.extraServices;
    }

    // GET /flights/search?origin=...&destination=...&date=...&passengers=...
    if (endpoint.startsWith("/flights/search") && method === "GET") {
      const url = new URL(`http://dummy${endpoint}`);
      const origin = url.searchParams.get("origin");
      const destination = url.searchParams.get("destination");
      const date = url.searchParams.get("date");
      const passengers = parseInt(url.searchParams.get("passengers") || "1", 10);
      return MockData.searchFlights(origin, destination, date, passengers);
    }

    // GET /flights/{flightNo}/{depDate}/seats
    const seatMatch = endpoint.match(/^\/flights\/([^\/]+)\/([^\/]+)\/seats$/);
    if (seatMatch && method === "GET") {
      return MockData.generateSeatMap("B738");
    }

    // POST /auth/login
    if (endpoint === "/auth/login" && method === "POST") {
      const { email, password } = body;
      if (!email || !password) {
        throw { status: 400, code: "VALIDATION_FAILED", message: "Email and password are required." };
      }
      if (password === "wrongpass") {
        throw { status: 401, code: "UNAUTHORIZED", message: "Invalid email or password." };
      }
      const mockToken = "mock_jwt_token_" + Date.now();
      const role = email.toLowerCase().includes("admin") ? "ADMIN" : "CUSTOMER";
      const user = {
        userId: email === "alex.morgan@example.com" ? 1 : 2,
        email: email,
        role: role,
        passenger: email === "alex.morgan@example.com" ? {
          passengerId: 1,
          firstName: "Alex",
          lastName: "Morgan",
          dateOfBirth: "1994-03-18",
          email: "alex.morgan@example.com",
          phone: "555-0142"
        } : null,
        loyaltyAccount: email === "alex.morgan@example.com" ? {
          memberNo: "FF10023456",
          tier: "GOLD",
          milesBalance: 18500
        } : null
      };
      setToken(mockToken);
      setCurrentUser(user);
      return { token: mockToken, user: user };
    }

    // POST /auth/register
    if (endpoint === "/auth/register" && method === "POST") {
      const { email, password } = body;
      if (password.length < 8 || !/\d/.test(password) || !/[a-zA-Z]/.test(password)) {
        throw {
          status: 400,
          code: "VALIDATION_FAILED",
          message: "Validation failed",
          fieldErrors: [{ field: "password", message: "Use at least 8 characters with a letter and a digit." }]
        };
      }
      const mockToken = "mock_jwt_token_" + Date.now();
      const user = { userId: 99, email: email, role: "CUSTOMER", passenger: null, loyaltyAccount: null };
      setToken(mockToken);
      setCurrentUser(user);
      return { token: mockToken, user: user };
    }

    // GET /me
    if (endpoint === "/me" && method === "GET") {
      const user = getCurrentUser();
      if (!user) {
        throw { status: 401, code: "UNAUTHORIZED", message: "Please log in." };
      }
      return user;
    }

    // POST /reservations
    if (endpoint === "/reservations" && method === "POST") {
      const chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
      let pnr = "";
      for (let i = 0; i < 6; i++) pnr += chars.charAt(Math.floor(Math.random() * chars.length));

      const now = new Date();
      const holdExpires = new Date(now.getTime() + CONFIG.HOLD_DURATION_MINUTES * 60 * 1000);

      const reservation = {
        pnr: pnr,
        status: "PENDING",
        createdAt: now.toISOString(),
        holdExpiresAt: holdExpires.toISOString(),
        tripType: body.tripType || "ONE_WAY",
        totalAmount: body.totalAmount || 154.00,
        flights: body.flights || [],
        passengers: body.passengers || [],
        payments: []
      };

      const existing = JSON.parse(localStorage.getItem("mock_reservations") || "[]");
      existing.unshift(reservation);
      localStorage.setItem("mock_reservations", JSON.stringify(existing));
      return reservation;
    }

    // GET /reservations/{pnr}
    const resMatch = endpoint.match(/^\/reservations\/([A-Z0-9]+)$/);
    if (resMatch && method === "GET") {
      const pnr = resMatch[1];
      const existing = JSON.parse(localStorage.getItem("mock_reservations") || "[]");
      const found = existing.find(r => r.pnr === pnr);
      if (!found) throw { status: 404, code: "NOT_FOUND", message: `Booking ${pnr} not found.` };
      return found;
    }

    // POST /reservations/{pnr}/payments
    const payMatch = endpoint.match(/^\/reservations\/([A-Z0-9]+)\/payments$/);
    if (payMatch && method === "POST") {
      const pnr = payMatch[1];
      const existing = JSON.parse(localStorage.getItem("mock_reservations") || "[]");
      const res = existing.find(r => r.pnr === pnr);
      if (!res) throw { status: 404, code: "NOT_FOUND", message: "Booking not found" };

      if (body.simulateFailure) {
        res.payments.push({
          paymentId: Date.now(),
          amount: res.totalAmount,
          method: "SIMULATED_CARD",
          status: "FAILED",
          paidAt: new Date().toISOString()
        });
        localStorage.setItem("mock_reservations", JSON.stringify(existing));
        throw { status: 400, code: "PAYMENT_FAILED", message: "Payment simulation failed. You can try again." };
      }

      res.status = "CONFIRMED";
      res.holdExpiresAt = null;
      res.payments.push({
        paymentId: Date.now(),
        amount: res.totalAmount,
        method: "SIMULATED_CARD",
        status: "SUCCEEDED",
        paidAt: new Date().toISOString()
      });
      localStorage.setItem("mock_reservations", JSON.stringify(existing));
      return { status: "SUCCEEDED", pnr: pnr, message: "Payment successful" };
    }

    // GET /reservations (My Trips)
    if (endpoint === "/reservations" && method === "GET") {
      return JSON.parse(localStorage.getItem("mock_reservations") || "[]");
    }

    // POST /reservations/{pnr}/cancel
    const cancelMatch = endpoint.match(/^\/reservations\/([A-Z0-9]+)\/cancel$/);
    if (cancelMatch && method === "POST") {
      const pnr = cancelMatch[1];
      const existing = JSON.parse(localStorage.getItem("mock_reservations") || "[]");
      const res = existing.find(r => r.pnr === pnr);
      if (res) {
        res.status = "CANCELLED";
        if (res.payments && res.payments.length > 0) {
          res.payments.forEach(p => { if (p.status === "SUCCEEDED") p.status = "REFUNDED"; });
        }
        localStorage.setItem("mock_reservations", JSON.stringify(existing));
        return { status: "CANCELLED", message: `Booking ${pnr} has been cancelled and refunded.` };
      }
      throw { status: 404, code: "NOT_FOUND", message: "Booking not found." };
    }

    // Default mock response
    return { success: true };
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
