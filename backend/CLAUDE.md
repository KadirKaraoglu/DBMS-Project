# Backend guide

This file is the single source of truth for whoever works on the backend, and for any Claude session opened in this folder. It lists the product rules the code must follow, how the code is organised and what is already built. The frontend has its own guide: `../frontend/CLAUDE.md`.

- **Setup:** `../README.md`, section 5 (Docker MySQL, `.\mvnw.cmd spring-boot:run`).
- **API contract:** `../API.md`. Every endpoint follows it exactly. If an endpoint changes, `API.md` changes in the same commit; a finished endpoint is marked **ready**.
- **Work plan:** `../is-plani.md` (tasks F1-F12, S1-S4, Q1-Q2, R1-R6). The team assigns the tasks; do not pick owners on your own.
- **Swagger:** `http://localhost:8080/swagger-ui.html`. Log in with `POST /api/auth/login`, paste the token into "Authorize".

## Working rules

- **Git:** no branches and no pull requests. Commit straight to `main`; run `git pull --rebase` before every push. Never force push or rewrite history. CI is not waited for.
- **Language:** everything in the repository is English: code, comments, commit messages, API messages, test data, documents.
- **Secrets** (JWT key, Gmail app password, Google client ID, admin password) live only in `application-local.properties`, which is never committed. A new setting goes into `application-local.properties.example` without a real value.
- **Migrations:** a migration that has run is never changed. Changes go into a new file (`V3__...`, `V4__...`). `spring.jpa.hibernate.ddl-auto=validate` stays: entities must match the tables exactly.
- **Schema and ERD:** the composite keys of the ERD stay as they are (the instructor wants to see them). Do not change the schema or `pom.xml` without asking the team first.
- **Features are vertical:** controller, service, repository and DTOs of a feature are written together. Every endpoint gets its access rule when it is written.
- **Tests** are written later as their own task (Q1); features are not blocked on them.
- **Deadline:** about 2026-11-30. A feature that works is done; keep moving.

## Product summary

COSC 3318 (DBMS) team project: the reservation system of a fictional airline, **SHSU Airlines**. US domestic flights only, money in USD, every time in Texas time (`America/Chicago`, shown as "CT"). Users are customers and admins; without signing in, people can only search flights. No age-based prices; everyone has their own seat. Target: desktop Chrome, demo on localhost only.

Red lines: card numbers never reach the server, test data contains no real people, no secret ever goes into git.

## Business rules

### Flights and search

- Search by departure airport, arrival airport, date, passenger count; round trips also by return date. The cabin is chosen in the result list.
- On sale: status `SCHEDULED` or `DELAYED` and at least 1 hour before departure. Past dates cannot be searched.
- Fares come from `flight_cabin_fare` and are fixed; the fare at the moment of sale is written to `ticket.price_paid`.
- A cabin with fewer free seats than passengers is "Sold out". Round trip: two separate choices, prices added up, no discount.
- A delay changes only `departure_time`, `arrival_time` and the status. `dep_date` is the timetable date and never changes, even if the delay passes midnight. The original time is not stored.
- "Now" always comes from the `Clock` bean (`America/Chicago`).
- Only `ONE_WAY` and `ROUND_TRIP`; `MULTI_CITY` stays in the schema but is not used.

### Bookings and tickets

- Booking steps: search → flight and cabin → passengers → seat (seat map) → extras → review → payment. The booking is created at Review; the 15-minute countdown starts then.
- The seat is required at booking; the cabin comes from the seat. An active ticket always has a seat.
- An unpaid (`PENDING`) booking holds its seats for 15 minutes. When the time runs out, the booking and its tickets are cancelled and the seats are freed.
- Passenger: first name, last name, date of birth required. Earlier passengers are offered from the user's past bookings. Emails go to the account holder.
- The return leaves at least 1 hour after the outbound lands.
- Cancellation: only the whole booking, until 24 hours before the first flight, full refund. When an admin cancels a flight, every booking on it is cancelled and refunded and the account holders are emailed.
- Check-in opens 24 hours and closes 1 hour before departure. The passenger can change seat within the same cabin and gets a boarding pass.
- Flight status is changed by the admin by hand. When a flight becomes `DEPARTED`, its `CHECKED_IN` tickets become `BOARDED`.
- Status flow: booking `PENDING` → `CONFIRMED` or `CANCELLED`; ticket `ISSUED` → `CHECKED_IN` → `BOARDED`, or `CANCELLED`.
- PNR: 6 characters without 0, O, 1, I. Ticket number: 13 digits.
- Every time limit (hold 15 min, cancellation 24 h, check-in 24 h to 1 h, sales close 1 h) comes from `AppProperties`, never from the code.

### Payment and email

- No Stripe. Payment is simulated: no card number, only "Pay" and "Simulate failure". Every attempt is its own `payment` row, `SUCCEEDED` or `FAILED`; a refund sets it to `REFUNDED`. `method` is always `CARD`.
- The server calculates the amount: the sum of the tickets' and extras' `price_paid`, no tax line.
- Email over Gmail SMTP, sent in the background. Types: `BOOKING_CONFIRMED`, `BOOKING_CANCELLED`, `FLIGHT_DELAYED`, `FLIGHT_CANCELLED`. Simple HTML, no attachments. A failed email never breaks the booking; it is stored as `FAILED` and not retried.
- Sending is off by default (the content is written to the log) and turned on for the demo.

### Accounts and security

- Sign-up with email and password (at least 8 characters, a letter and a digit), BCrypt. No email verification, no "forgot password".
- Google sign-in links to the account with the same email. JWT valid 2 hours, no refresh; the frontend keeps it in `sessionStorage`. Logout happens only in the browser.
- 5 wrong passwords lock the email for 15 minutes (kept in memory).
- The admin account is created at startup from `app.admin.*`; nobody can become admin from the UI. Roles: `CUSTOMER`, `ADMIN`.
- A customer cannot delete their account or change their email; they can change their passenger details and password.
- Admin manages airports, routes, aircraft, flights with fares, crew and assignments, extra services; sees, searches and cancels (with refund) every booking. Aircraft types and seat maps come from the test data only.
- Every query is parameterised. CORS allows only `http://localhost:5500`.
- Names (passenger, crew) accept only letters, spaces, periods, hyphens and apostrophes; phone only digits, spaces and `+ ( ) - .` (`dto/InputPatterns`). This keeps HTML out of values the admin sees (stored XSS, report Section 9.6).

### Extras, baggage, loyalty, crew

- Extras only during booking, per ticket, paid together with the tickets; refunded on cancellation. Test data: Meal 15, Priority boarding 12, Wi-Fi 10, Extra checked bag 35 USD.
- `ticket_extra_service.price_paid` = unit price × quantity, with the member discount applied.
- Baggage: per ticket 1 free bag + one per "Extra checked bag" bought. The customer enters type and weight at check-in, at most 23 kg; the system makes a 10-character tag. Types: `SUITCASE`, `DUFFEL_BAG`, `SPORTS_EQUIPMENT`, `OTHER`.
- Loyalty: the customer joins from the profile ("Join"; passenger details must be filled in). Member number `FF` + 8 digits. Miles only for the account holder's own ticket, when it becomes `BOARDED`, equal to `route.distance_miles`; nothing before joining. Miles are never spent.
- Tiers rise with the balance and never drop: 5,000 `SILVER`, 15,000 `GOLD`, 30,000 `PLATINUM`. Extras discount 10% / 20% / 30% by the tier at booking time; no discount on tickets. Thresholds and rates are in `AppProperties`.
- Duty roles: `CAPTAIN`, `FIRST_OFFICER`, `PURSER`, `FLIGHT_ATTENDANT`. A pilot flies only the types they are qualified for. No person and no aircraft is on two overlapping flights. `BOARDING` needs at least one captain, one first officer and one cabin crew member.
- Once tickets are sold, a flight's aircraft can only change to one of the same type. Crew is never shown to customers.

### Traps in the schema

- The 9-passenger limit and "the same passenger twice on one flight" are not stopped by the schema; the service checks them.
- `uk_ticket_seat` also counts cancelled tickets: cancelling a ticket clears its seat columns, otherwise the seat can never be sold again.
- The schema does not check that a seat belongs to the flight's aircraft type: the service does.
- `ticket` has no cabin column: the cabin is read from the seat (`seat.cabin_code`).

### Data

- `V1__create_tables.sql`: 25 tables. `V2__seed_data.sql`: 10 airports (IAH, DFW hubs), routes, A320 and 737-800 with seat maps, 12 aircraft (`N301SH`-`N312SH`), flights with fares from 30 days before to 60 days after the day the database was created, extra services, demo accounts. Reset with `docker compose down -v`.
- `V3__seed_bookings_crew_loyalty.sql`: about 320 bookings and 670 tickets (confirmed, cancelled by the customer, expired holds, cancelled with the flight; boarded, checked in, issued), extras, bags, payments (some failed first, refunds), emails, 40 customer accounts (users 1001-1040, password as the demo accounts), loyalty (Alex Morgan Gold with 16,014 miles, 13 other members). Crew: 10 captains, 10 first officers, 10 pursers, 20 flight attendants; assignments for 7 days from the day it ran, one crew per aircraft and day, so one aircraft of each type has no crew each day and three flights miss their first officer. Deterministic and relative to the day it runs; it skips seats already taken and checks its own rules before it writes.
- `V4__report_views.sql`: three views that count the way the API does (a sold seat is a ticket that is not `CANCELLED`; revenue is payments still `SUCCEEDED`). `v_flight_load`: per flight `seats_sold`, `seats_total`, `load_percent` (same as `GET /admin/flights`). `v_daily_revenue`: per payment day `successful_payments`, `revenue`, `refunded`, `failed_attempts` (the dashboard reads its revenue from here). `v_popular_routes`: per airport pair `tickets_sold`, `ticket_revenue` (its top 4 are `GET /routes/popular`). No triggers or stored procedures.
- Demo accounts: see README. Flight numbers are stored as `SH101` and shown as `SH 101`.

## How the code is organised

Package `com.dbmsproject.airline_reservation_system`:

| Package | What goes there |
|---|---|
| `entities` | JPA entities, one per table, plus the enums. Composite keys with `@EmbeddedId` + `@MapsId`; ISA with `@Inheritance(strategy = JOINED)`. `@Getter @Setter @NoArgsConstructor`, never `@Data`. Every `@ManyToOne` is `LAZY`. |
| `repository` | `IXRepository extends JpaRepository`. JPQL queries live here. |
| `service` + `service/impl` | `IXService` interface + `XServiceImpl`. All business rules. |
| `controller` + `controller/impl` | `IXController` interface + `XControllerImpl` with `@RestController`. Paths start with `/api`. |
| `dto` | Java records: `DtoX` for answers, `DtoXUI` for requests (with Bean Validation). Entities are never returned as JSON. |
| `security` | JWT, login lock, admin account at startup. |
| `config` | `SecurityConfig` (access rules), `AppProperties` (all limits), `TimeConfig` (`Clock`). |
| `common` | `Formats` (dates, CT times, `SH 101`, money for messages), `FlightRules`, `error` (the shared error format). |

Conventions:

- Constructor injection with `@Autowired`.
- The signed-in user's id comes only from the token: `@AuthenticationPrincipal Long userId`. Never take a user id from the request.
- A customer only reaches their own data: load it with the user id in the query (`findByPnrAndUser_UserId`). Someone else's record answers `404`, same as a missing one.
- "Now" is `TimeConfig.now(clock)`. Limits come from `AppProperties`.
- Errors: `ApiException.conflict("SEAT_TAKEN", "message for the user")`, `notFound`, `badRequest`, `unauthorized`; `FieldException` for a check tied to one form field. `GlobalExceptionHandler` turns them into the `API.md` error JSON.
- Rows with an assigned id (PNR, composite keys) are saved with `EntityManager.persist`, not `save()`, which would run a `merge`.
- Lists are built with a few queries for the whole list, never one query per row.
- Access rules are in `SecurityConfig`: public paths are listed there, `/api/admin/**` needs `ADMIN`, every other `/api` path needs a signed-in user.

## Already built (F1-F6)

Every endpoint marked **ready** in `API.md`: sign-up, login, `/me`, reference data, flight search, seat map, booking, payment, My Trips, cancellation, booking emails.

Building blocks the remaining features should reuse:

- `IReservationService.cancelReservation(reservation, refund)`: cancels a booking, frees the seats, refunds successful payments. Use it for admin cancellations and flight cancellation (F9).
- `IEmailService.queue(reservation, EmailType.X)`: records the email and sends it after the transaction commits. The content of all four types is ready (`EmailContentBuilder`), including `FLIGHT_DELAYED` and `FLIGHT_CANCELLED` for F9.
- `ReservationViewBuilder.buildDetail(reservation)`: the booking JSON of `GET /reservations/{pnr}`. Admin booking screens return the same, plus the email.
- `ReservationViewBuilder.isCheckInOpen(...)`, `checkInOpensAt(...)`, `checkInClosesAt(...)`: the check-in window for F7.
- `AppProperties.loyalty().discountFor(tier)`: the extras discount.
- `ReservationViewBuilder.buildSummaries(Map<Long, UserAccount>, ...)`: My Trips rows for bookings of several users at once (the admin lists use it).
- `IFlightCrewAssignmentRepository`: a flight's crew (`findForFlight`) and whether its crew is busy elsewhere (`crewBusy`). `AdminFlightServiceImpl.boardingBlockers` holds the `BOARDING` crew rule; F12 reuses both.
- `IFlightRepository.aircraftBusy(...)`: whether an aircraft is on an overlapping flight.
- `HoldExpiryJob`: cancels unpaid bookings after the hold time (every 30 seconds).
- `ILoyaltyService` (F11): `join`, `getMilesFlights`, `creditMiles`. Joining inserts the `loyalty_account` row with a native query, because Hibernate cannot change an existing `UserAccount` into its `LoyaltyAccount` subtype. Load a user with `findById` before an `instanceof LoyaltyAccount` check: a lazy `reservation.getUser()` proxy is always a plain `UserAccount`.
- `GoogleTokenVerifier` (F10, `security`): checks a Google ID token against `app.google.client-id` and returns the verified email; `409 GOOGLE_NOT_CONFIGURED` while the client ID is empty.

## Project status (2026-11-19)

Delivery is about **2026-11-30**, so less than two weeks are left. Task details are in `../is-plani.md`, endpoints in `../API.md`.

### Where we are

- **Done:** requirements analysis, the database schema (`V1`, 25 tables), every entity, the API contract and shared API structure, seed data part 1 (`V2`), seed data part 2 (`V3`), report views (`V4`), and features F1-F12: all 58 endpoints in `API.md` are ready. The logo and the screen mockups on the design canvas are approved.
- **Also done:** the 10 SQL test scenarios (S2, `../sql/scenarios/`).
- **Not started:** the frontend (it can start now), the database diagram (S3), application tests, the security evaluation and **the whole report**.

### How much is left, by grade

| Grade group | Weight | Done | Left |
|---|---|---|---|
| Design and report: Introduction, User Requirements, ERD, Relational Schemas, Future Work, Conclusion, Work Distribution | 55% | The ERD and the schema exist as files | Every report section is still to write (R1-R6). This is the largest part of the grade. |
| SQL: SQL Implementation, SQL Test | 20% | Schema (`V1`), seed data (`V2`, `V3`), report views (`V4`), 10 scenario files (`sql/scenarios/`) | Scenario screenshots for the report, the database diagram compared with the ERD |
| Application, tests, security | 25% | All 58 endpoints | Every frontend page, application tests, security evaluation |

### Who does what

The work is split into four parts. Each part has one owner; the report is written by everyone. The owner of each part is written into the Owner column of `../is-plani.md` by the team.

**Frontend**
- **Waits for the backend:** frontend work, including T6, starts only when every endpoint in `API.md` is **ready**. Until then the frontend owner takes no other task.
- T6 frontend skeleton: folder layout, shared `styles.css`, top bar, the API helper (base URL, JWT, error box).
- Every page in `../frontend/CLAUDE.md` ("Pages and the endpoints they use"), following the approved mockups, against the real API and the real test data (no fake data). Team decision: page work starts once all endpoints are ready.
- Boarding pass with QR code, admin panel, design canvas exports (PDF/PNG) into the repository.
- Guide: `../frontend/CLAUDE.md`.

**Backend part 1: check-in and the admin side**
1. F7 check-in and seat change: `POST /tickets/{ticketNo}/check-in`, `PUT /tickets/{ticketNo}/seat`.
2. F8 baggage: `POST /tickets/{ticketNo}/bags`, `DELETE /tickets/{ticketNo}/bags/{tagNo}`.
3. `V3` seed data: about 300 bookings, 600 tickets, payments, crew and assignments, loyalty accounts (see "Data" above). The admin screens and the SQL scenarios need it.
4. F9 admin flight management: dashboard, airports, routes, aircraft types, aircraft, flights with fares, flight status changes (delay and cancellation emails, `DEPARTED` → `BOARDED`), admin bookings, `GET /admin/emails`.
5. F12 admin crew: crew CRUD, available crew, assignments, the `BOARDING` crew check.
6. S4 report views (`V4`): `v_flight_load`, `v_daily_revenue`, `v_popular_routes`; the dashboard can read them.

**Backend part 2: loyalty, Google sign-in, SQL test, tests and security**
1. F11 loyalty: `POST /me/loyalty`, `GET /me/loyalty/flights`, and the method that gives miles and raises the tier when a ticket becomes `BOARDED`. Agreed name: `ILoyaltyService.creditMiles(List<Ticket> boardedTickets)` (the interface already exists in `service/`, with its rules in the Javadoc). F11 writes `LoyaltyServiceImpl`; part 1 calls it from the `DEPARTED` status change. **Done.**
2. F10 Google sign-in: `POST /auth/google` (ID token check with `google-api-client`, already in `pom.xml`). **Done.** Off until `app.google.client-id` is set (README, "Google sign-in").
3. S2 SQL scenarios: 10 files under `sql/scenarios/`, each with inserts, queries and the expected result, run in MySQL Workbench with screenshots for the report. **Done** (files and checks); the screenshots are taken for the report. See `../sql/scenarios/README.md`.
4. S3 database diagram: reverse engineer from `localhost:3307` in Workbench and compare it with the ERD.
5. Q2 security evaluation: SQL injection, authentication, authorization and password storage tests, with evidence for the report.
6. Q1 application tests: real end-to-end scenarios with screenshots, including error cases (10 passengers, a taken seat, a failed payment). Done last, once the frontend works.

**Everyone: the report (R1-R6)**
- R1 Introduction, R2 User Requirements, R3 ERD and design rationale, R4 Relational Schemas, R5 Future Work and Conclusion, R6 Work Distribution. Drafts of R2, R3 and R4 can be prepared with Claude from the requirements and the schema; the team reviews and finishes them.
- Each owner also writes the report text for their own part: the SQL owner the SQL sections, the security owner the security section, and so on.
- R6 lists the four parts above and who did each.

### Order and hand-offs

- Part 1 starts with F7 and F8 (small, customer side), then `V3`, then the admin side. Part 2 starts with F11 and F10, then the SQL work.
- The frontend starts when both backend parts have marked all their endpoints **ready**; finishing the endpoints quickly matters more than anything else in the backend parts.
- When an endpoint is finished, mark it **ready** in `API.md` in the same commit, so the frontend knows it can be connected.
- Q1 screenshots and the final report are the last week's work; leave that week free of new features.
