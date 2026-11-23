# Airline Reservation System – frontend guide

This file is the single source of truth for whoever builds the frontend, and for any Claude session opened in this folder. It lists every product decision that affects the UI. The backend team keeps it up to date while the requirements analysis continues; if something here is unclear or missing, ask the backend team instead of guessing.

- **Setup:** `../README.md`, section 4 (Docker for MySQL and the API, VS Code with Live Server on `localhost:5500`).
- **Language:** Everything in the system is English: UI text, code, code comments, commit messages. No Turkish anywhere.
- **Git:** To move fast, the team commits straight to `main` (no branches or pull requests). Run `git pull --rebase` before every push. Never commit secrets.
- **Project status and who does what:** `../backend/CLAUDE.md`, section "Project status" (what is done, what is left, the four parts of the work).
- **API:** `../API.md` is the contract between frontend and backend: every endpoint with example requests and responses. Endpoints marked "ready" work on the API; build pages for those first.
- **Status (2026-11-11):** Requirements analysis is finished; every decision below is final. Sign-up, login, search, booking, payment, emails and My Trips are ready on the API (steps 1-5 below); the rest follow in the order shown in "Backend progress". **Frontend work starts once all endpoints are ready**, using the real API and the real test data. Until then there is no frontend work, not even the skeleton (T6).

## Product

A reservation system for a fictional airline, built as a team project for a database course (COSC 3318). The demo runs only on localhost.

- US domestic flights only. Prices are in USD (`$1,234.00`).
- **All times are Texas time (US Central, `America/Chicago`).** Show them exactly as the API returns them and label them `CT`. Never convert to the browser's time zone.
- Users are **customers** and **admins**. Without logging in, a visitor can only search flights.
- No age-based pricing: every passenger, including children and infants, gets their own seat and pays the same fare.
- Target: desktop Chrome. On a phone it only has to look roughly right.
- Airline name: **SHSU Airlines**. Read it from the config file, never hard-code it in pages.

## Technology

- Plain HTML, CSS and JavaScript. No build step.
- Served by VS Code Live Server at `http://localhost:5500`. The API only accepts requests from exactly this origin (not `127.0.0.1:5500`).
- REST API at `http://localhost:8080`, JSON in and out. Keep the base URL in one config file.
- API documentation (Swagger UI): `http://localhost:8080/swagger-ui.html`. Endpoints appear there as the backend features are built.

## Working with the backend

### How to work with the API

- **Never invent API data.** The frontend is built after the backend is complete, against the real API and the real test data. A page is finished only when it works with the real API.
- `../API.md` is the contract: request and response JSON, error codes, access. If something you need is missing or unclear there, ask the backend team; do not guess a field name.
- To see what changed, run `git pull --rebase` and look at `git log --oneline`. Every finished endpoint flips from **planned** to **ready** in `API.md` in the same commit.

### Keeping the local API up to date

| When | Command (in the repository root) |
|---|---|
| After every `git pull` that touched `backend/` | `docker compose --profile api up -d --build` |
| The API container stops and `docker logs airline-api` says `Migration checksum mismatch` or `Validate failed` | `docker compose --profile api down -v`, then `docker compose --profile api up -d --build` (deletes your local data; the test data is created again) |
| Flight dates in the test data look old | Same as above: `down -v`, then `up -d --build` |

### Backend progress

Endpoints are built in this order. The table tells you which pages can be connected next; `API.md` is always the final word.

| Step | Backend work | Endpoints | Pages it unlocks |
|---|---|---|---|
| done | Shared API structure, database entities | – | – |
| done | Test data | – | Real airports, flights, bookings and demo accounts in your local database |
| done | Sign-up, login, authorization | `/auth/register`, `/auth/login`, `/me`, `/me/passenger`, `/me/password`, `/me/passengers` | Login, sign-up, top bar login state, profile (without loyalty) |
| done | Flight search | `/airports`, `/cabin-classes`, `/routes/popular`, `/flights/search` | Home page, search results |
| done | Booking and payment, booking emails | `/flights/{flightNo}/{depDate}/seats`, `POST /reservations` (with extras), `/reservations/{pnr}/payments`, `/extra-services` | Passengers, seat map, review, countdown, payment, confirmation |
| done | My Trips and cancellation | `GET /reservations`, `GET /reservations/{pnr}`, `/reservations/{pnr}/cancel` | My Trips, booking detail, Pay now / Release seats |
| done | Check-in, extra services, baggage | `/extra-services`, `/tickets/{ticketNo}/check-in`, `/tickets/{ticketNo}/seat`, `/tickets/{ticketNo}/bags` | Extras step, check-in, seat change, boarding pass, baggage form |
| done | Admin: flights and crew | everything under `/admin` except emails | Admin dashboard, all management screens, flight detail |
| done | Loyalty | `/me/loyalty`, `/me/loyalty/flights` | Loyalty part of the profile |
| done | Emails | `/admin/emails` | Failed emails list, the count on the dashboard |
| done | Google sign-in | `/auth/google` | Google button on the login page |

**Every endpoint in `API.md` is ready (2026-11-19): page work starts now.** Follow the page order in "Pages and the endpoints they use".

### Calling the API

- Base URL `http://localhost:8080/api`, kept in one config file together with the airline name. Put every `fetch` behind one small helper that adds `Authorization: Bearer <token>` and handles errors the same way everywhere.
- **Every error has the same JSON:** `status`, `code`, `message`, `fieldErrors`. Show `message` as it is (it is written for the user) in the red box above the form. For `VALIDATION_FAILED`, also show each `fieldErrors[i].message` under the field named in `fieldErrors[i].field`.
- `401 UNAUTHORIZED`: clear the token and go to the login page (remember the page the user was on). A wrong current password on the password form is not a 401: it comes as `400 VALIDATION_FAILED` with a field error under `currentPassword`. `403 FORBIDDEN`: a customer reached an admin page; send them home. `423 ACCOUNT_LOCKED`: show `message`, it says when to try again. `409`: a business rule (for example `SEAT_TAKEN`); show `message` and let the user fix their choice.
- Date-times arrive as `"2026-11-20T06:15:00"` with no time zone. They are already Central Time: parse the parts yourself and format them as `Mon, Nov 20, 2026` and `6:15 AM CT`. Do not pass them through `new Date()` with a time zone conversion.
- Money arrives as a number (`119.00`); show it as `$119.00`, with thousands separators (`$1,234.00`).
- **Escape every API value that goes into HTML** (`innerHTML`, template strings) with `Utils.escapeHtml(value)`: names, emails, cities, messages. Use `textContent` where no HTML is needed. `Utils.showAlert` already escapes its message. Without this, a name like `<img src=x onerror=...>` runs as code in the admin's browser.
- A flight is identified by flight number and date in URLs: `/flights/SH101/2026-11-20`.
- The 15-minute hold: the booking response has `holdExpiresAt`; count down to it. When it reaches zero, reload the booking; the API will show it as cancelled.

### Pages and the endpoints they use

| Page | Endpoints |
|---|---|
| Home (search form, Popular routes) | `GET /airports`, `GET /routes/popular` |
| Search results (outbound and return lists) | `GET /flights/search`, `GET /cabin-classes` |
| Login, sign-up | `POST /auth/login`, `POST /auth/register`, later `POST /auth/google` |
| Booking: passengers | `GET /me`, `GET /me/passengers` |
| Booking: seats | `GET /flights/{flightNo}/{depDate}/seats` |
| Booking: extras | `GET /extra-services`, `GET /me` (loyalty tier for the discount) |
| Booking: review | `POST /reservations` (creates the booking and starts the 15-minute hold) |
| Payment | `GET /reservations/{pnr}`, `POST /reservations/{pnr}/payments` |
| Confirmation | `GET /reservations/{pnr}` |
| My Trips | `GET /reservations` |
| Booking detail | `GET /reservations/{pnr}`, `POST /reservations/{pnr}/cancel` |
| Check-in, boarding pass, baggage | `POST /tickets/{ticketNo}/check-in`, `PUT /tickets/{ticketNo}/seat`, `GET /flights/{flightNo}/{depDate}/seats`, `POST` and `DELETE /tickets/{ticketNo}/bags` |
| Profile and loyalty | `GET /me`, `PUT /me/passenger`, `PUT /me/password`, `POST /me/loyalty`, `GET /me/loyalty/flights` |
| Admin dashboard | `GET /admin/dashboard` |
| Admin management screens | `/admin/airports`, `/admin/routes`, `/admin/aircraft-types`, `/admin/aircraft`, `/admin/flights`, `/admin/crew`, `/admin/extra-services`, `/admin/reservations`, `/admin/emails` |
| Admin flight detail | `GET /admin/flights/{flightNo}/{depDate}`, `.../status`, `.../available-crew`, `.../crew` |

## Visual language

- **Logo:** the word "SHSU" where the crossbar of the H is an airplane taking off, cutting through the middle of the letters. Files: `assets/logo.svg` (on white) and `assets/logo-white.svg` (on the brand orange), see `assets/README.md`. Used in the top bar, the boarding pass and the emails. Do not use the university's official logo.
- **Colors:** SHSU orange and white. Bright orange `#F47B20` for the logo, accents and large areas; darker orange `#C2570C` for button backgrounds with white text (white on `#F47B20` is too faint to read). Text dark grey, background white and very light grey. Status badges green, yellow, red.
- **Light theme only.**
- **Font:** Inter from Google Fonts, falling back to the system font.
- **CSS:** Bootstrap 5 from a CDN, with its colors overridden by our own CSS variables, plus one `styles.css`. The seat map and the boarding pass get their own CSS.
- **Icons:** Bootstrap Icons from a CDN.
- **Dates and times:** US style, `Mon, Nov 9, 2026` and `2:35 PM CT`. Keep all formatting in one JS file.
- **Tone:** short, warm, professional ("Your trip is confirmed"). Error messages say what happened and what to do next ("This seat was just taken. Please pick another one.").
- **Home page photo:** one royalty-free photo in `assets/`, with its source and license noted next to it.
- **Accessibility:** every field has a label, forms work with the keyboard, contrast at least 4.5:1.
- **Mockups (approved):** all main screens are drawn on a shared design canvas: https://claude.ai/artifact/J6QnXZRaad8zKw2G5JrpbA . Ask Kadir to share it with you if the link does not open. Screens: Home, Search results, Seat selection, Payment, Confirmation, My Trips, Booking detail, Boarding pass, Admin dashboard, Admin flight detail. Use Play to click through them. Build the pages to match them; exported images may be added to `mockups/` later.
- **Motion (approved 2026-11-22, canvas page "Animated v2"):** plain CSS keyframes in the "Motion" section of `styles.css` plus `js/motion.js` (count-up, scroll reveal, departure-board PNR, home route map); no animation library. Entrances rise 18 px and fade in (`.anim-rise` with `--d` for the delay, or `.reveal` for scroll). Home: dark hero with the route network drawing itself and planes flying the long routes, the lowest fare of the popular routes counting up, a search panel with sliding tabs (Book a flight / Check in / My trips) and trip toggle. Results: plane loader and skeleton cards while searching, cards stagger in, the chosen fare pops, the total bar slides up and counts. Confirmation: check mark draws, the plane takes off along the logo's trail, the PNR flips like a departure board. Under `prefers-reduced-motion` nothing moves and the final state shows.
- Mockup details to copy: a 7-step indicator on every booking page (Outbound flight, Return flight, Passengers, Seats, Extras, Review, Payment); the seat map shaped like a fuselage with row numbers and seat letters; status badges as pills (green Confirmed / Checked in, yellow Pending / Delayed, red Cancelled / Failed, grey Scheduled / Issued / Sold out); admin tables with uppercase grey column headers.
- Prices, flight numbers (`SH 101`), cabin names and names of people in the mockups are sample data. Real values come from the test data (see "Test data" below).

## Screens and navigation

- There will be a **live demo**, so the screens matter for the grade.
- **One HTML file per screen** (`index.html`, `my-trips.html`, ...). The top bar is injected by a shared JS file. The booking steps run inside a single page, with the state kept in `sessionStorage`, so a reload does not lose the flow.
- **Customer side:** fixed top bar with the logo, Search, My Trips, Profile and, on the right, Login or the user's email with Logout.
- **Admin side:** a separate panel with a left sidebar menu.
- **Home page:** a large search form and below it "Popular routes" (the 4 best-selling routes from the API); clicking one fills in the form.
- While a request is running, disable its button and show a small spinner. Show API error messages in a red box above the form.

## Authentication

- Sign-up asks only for email and password. Passenger details are collected on the first booking.
- Password rule: at least 8 characters, at least one letter and one digit. Validate in the form too, but the API is the final check.
- No email verification, no "forgot password".
- **Google sign-in:** the page gets a Google ID token (Google Identity Services) and sends it to the backend, which returns our own JWT. If an account with the same email already exists, the user is signed into that account. The button needs the Google client ID (the same value as the backend's `app.google.client-id`, see README "Google sign-in"); keep it in the frontend config file next to the base URL. A Google client ID is public by design, but do not commit a team member's own ID without asking the team. If the API answers `409 GOOGLE_NOT_CONFIGURED`, show its message; email and password sign-in always works.
- The JWT is valid for 2 hours. Store it in `sessionStorage` (cleared when the tab closes) and send it as `Authorization: Bearer <token>`. When the API answers `401`, clear the token and send the user to the login page.
- Logout only deletes the token in the browser.
- After 5 wrong passwords the account is locked for 15 minutes; show the API's message.
- Admin accounts are not created from the UI. There is no "make admin" screen. The local demo admin is `admin@example.com` / `AdminPass1` (created when the API starts, also in Docker).
- Customers cannot delete their account and cannot change their email.

## Flight search

- Form fields: origin airport, destination airport, departure date, number of passengers (1–9), trip type (one way / round trip), return date for round trips.
- Airports are picked from a suggestion list while typing, matching city or code, shown as `New York - JFK`. Search works on airports, not cities.
- Past dates cannot be selected. There is no upper date limit.
- Only one way and round trip. There is no multi-city option.
- Results are sorted by departure time by default and can be sorted by price. No paging.
- Filters: departure time of day (morning, afternoon, evening, night), price range, "only flights with seats left in cabin X".
- If nothing is found, show "No flights found" with **Previous day** and **Next day** buttons.
- Every result shows all cabins with their fares side by side; the cabin is chosen in the result list, not in the form.
- A cabin with no free seats shows **Sold out** and cannot be selected.
- Flights that are cancelled, departed or less than 1 hour from departure do not appear.
- A delayed flight is still sold; show its new times and a "Delayed" badge. The original time is not stored, so there is no "was 1:05 PM" text.
- Round trip: the outbound and the return flight are chosen from two separate lists. The total is the sum of both; there is no discount. The return must depart at least 1 hour after the outbound lands; the API rejects anything else.

## Booking

- Booking requires login. A visitor who picks a flight is sent to login or sign-up and then returns to the booking with the chosen flights.
- Up to 9 passengers per booking.
- Steps, in this order: search → choose flight(s) and cabin → passengers → seats → extra services → summary → payment.
- The booking is created when the customer confirms the summary. If a chosen seat was taken by someone else in the meantime, the API rejects the booking; go back to the seat step and show the message.
- For each passenger: first name, last name, date of birth (required, must be in the past); email and phone (optional).
- The account holder and passengers from their earlier bookings appear in a list and can be added with one click. New passengers can also be entered.
- **Seat selection is mandatory during booking**, on every flight, for every passenger. The cabin follows from the seat.
- **Seat map:** show the aircraft's seats as a visual map (rows and letters), each cabin in its own color, occupied seats grey and not clickable. Only seats in the cabin chosen in the search results can be selected. The seat layout comes from the API.
- After the booking is created (at the summary step) the seats are held for **15 minutes** while it waits for payment. Show a countdown. When it runs out the booking is cancelled and the seats are released.
- Booking reference (PNR): 6 characters, uppercase letters and digits. Ticket numbers have 13 digits.
- Booking statuses: `PENDING` (awaiting payment), `CONFIRMED`, `CANCELLED`. Ticket statuses: `ISSUED`, `CHECKED_IN`, `BOARDED`, `CANCELLED`.

## Extra services

- Offered only during booking, never later. Chosen separately for each passenger on each flight. Only "Extra checked bag" (`XBAG`) takes a quantity (a 0–9 dropdown, the API's limit); Meal, Priority boarding and Wi-Fi are a checkbox (once per ticket).
- Test data: Meal, Priority boarding, Wi-Fi, Extra checked bag.
- Loyalty members get a discount on extra services (not on fares): Silver 10%, Gold 20%, Platinum 30%, based on the account holder's tier when the booking is created. Show the original and the discounted price; the API calculates the final amounts.
- Extras are paid together with the tickets and refunded when the booking is cancelled.

## Payment

- **Simulated payment page. Never ask for a card number, expiry date or CVC.** The page shows the amount and two buttons: **Pay** and **Simulate failure**.
- Show the price per flight as "fare × passengers", the extra services, and the total. No tax lines.
- A failed payment can be retried while the hold is still running.
- The amount is always calculated by the server; the page only displays it.
- After a successful payment show a **confirmation page**: the PNR in large letters, a summary of flights and passengers, the amount paid and a "View in My Trips" button.

## My Trips

- Visible only after login. There is no lookup by PNR without an account.
- Three tabs: **Upcoming**, **Past**, **Cancelled**. Each booking is a card with the PNR, route, date and a status badge.
- A `PENDING` booking shows the remaining hold time with **Pay now** (back to the payment page) and **Release seats** (cancels it right away; nothing was paid).
- The booking detail page shows flights, passengers, seats, extra services, bags and **every payment attempt**, including failed ones, plus Cancel and Check-in buttons when allowed.
- Cancellation: only the whole booking, only until 24 hours before the first flight; the full amount is refunded. Hide or disable the button after that.
- If the airline cancels a flight, the whole booking is cancelled and refunded automatically, and the customer gets an email.
- **Online check-in** opens 24 hours before departure and closes 1 hour before. During check-in the passenger may change seat within the same cabin, using the same seat map (other cabins disabled). Afterwards a printable boarding pass is shown: passenger name, flight, date, departure time, seat, cabin, PNR, ticket number and a QR code of the ticket number (use a small QR library from a CDN). There is no gate.
- **Baggage** is added during check-in: bag type and weight for each bag. Every passenger has 1 free checked bag per flight, plus one more per "Extra checked bag" bought. Maximum 23 kg per bag. The tag number is generated by the API; show it after saving. The API rejects bags over the allowance or the weight limit.

## Profile

- A customer can edit their own passenger details (first name, last name, date of birth, phone) and change their password. Email cannot change.

## Loyalty program

- Not automatic: the customer joins with a **Join** button on the profile page. Their passenger details must be filled in first (the card holder name comes from there); otherwise ask them to complete the profile.
- Shown on the profile: member number (`FF` + 8 digits), tier (Basic, Silver, Gold, Platinum), miles balance, and the list of flights that earned miles.
- Miles are earned only for the account holder's own ticket, once the flight has departed, equal to the route distance. Flights before joining earn nothing.
- `POST /me/loyalty` answers `201` with the new membership; then reload `GET /me`. `GET /me/loyalty/flights` lists the holder's own flown tickets (empty for non-members). The database keeps no join date, so flights flown before joining also appear in that list; the balance from `GET /me` is the number to show as earned miles.
- Tiers rise automatically and never drop: 5,000 miles Silver, 15,000 Gold, 30,000 Platinum.
- Miles cannot be spent. The only tier benefit is the extra services discount.

## Admin screens

- **Dashboard** as the first page: today's flights and their status, load factor per flight, revenue of the last 7 days, latest bookings, number of failed emails.
- Every management screen follows the same pattern: list with a search box, add and edit in a modal, a confirmation before deleting. If a row cannot be deleted because other records use it, show the API's readable message.
- Flights are added one at a time (route, date, times, aircraft, fare per cabin). No bulk creation.
- **Flight detail:** passenger manifest (passenger, seat, ticket status, number of bags), assigned crew, seats sold per cabin, and the status buttons.

- Manage airports, routes, aircraft, flights and their fares, crew members and flight assignments, extra services.
- Crew assignment duty roles: pilots `CAPTAIN` or `FIRST_OFFICER`, cabin crew `PURSER` or `FLIGHT_ATTENDANT`. The API rejects a pilot not qualified for the aircraft type and anyone already on an overlapping flight; show its message.
- A flight can be set to `BOARDING` only when it has at least one captain, one first officer and one cabin crew member.
- An aircraft cannot be on two overlapping flights. Once tickets are sold, a flight's aircraft can only be replaced by one of the same type.
- Crew members are never shown to customers.
- Aircraft types and seat maps come from test data only; there is no seat map editor.
- Change a flight's status by hand (`SCHEDULED`, `BOARDING`, `DELAYED`, `DEPARTED`, `ARRIVED`, `CANCELLED`). For a delay, enter the new departure and arrival times.
- See all bookings, search by PNR or email, cancel a booking with a full refund.
- See the list of emails that failed to send.

## Emails (sent by the backend)

Booking confirmation, cancellation and refund, flight delay, flight cancelled by the airline. Simple HTML with the airline name in orange (no logo image: many mail apps block images), no attachments. Sending is off by default and the email is written to the API log; it is turned on for the demo.

## Test data (what you will see locally)

- Airports: IAH and DFW as hubs, plus AUS, SAT, LAX, JFK, ORD, DEN, ATL, SEA. About 22 routes, 2 flights a day on each.
- Flights exist from 30 days before to 60 days after the day the database was created. Searching outside that window returns no flights; that is expected. To refresh the dates, recreate the database (`docker compose --profile api down -v`, then up again).
- Flight numbers are stored as `SH101`; show them as `SH 101`.
- Cabins: `BUS` Business and `ECO` Economy. Aircraft: Airbus A320 and Boeing 737-800; seat maps come from the API.
- Extra services: Meal $15, Priority boarding $12, Wi-Fi $10, Extra checked bag $35.
- Bag types: `SUITCASE`, `DUFFEL_BAG`, `SPORTS_EQUIPMENT`, `OTHER` (show them as "Suitcase", "Duffel bag", "Sports equipment", "Other").
- Demo customer accounts are listed in the main README. Do not show them on the login page.
- Everyone in the test data is fictional; emails end in `@example.com`.

## Open questions

None right now. If something you need is not in this file or in `../API.md`, ask the backend team instead of guessing.

