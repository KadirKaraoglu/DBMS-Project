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
- `V3` (still to write, before the admin screens): about 300 bookings, 600 tickets, payments, crew (20 pilots, 30 cabin crew, 7 days of assignments, a few flights missing a second pilot), loyalty. Deterministic; miles calculated from the tickets.
- `V4`: views `v_flight_load`, `v_daily_revenue`, `v_popular_routes`. No triggers or stored procedures.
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
- `HoldExpiryJob`: cancels unpaid bookings after the hold time (every 30 seconds).

## Still to build

F7 check-in and seat change, F8 baggage (extras in booking are done), F9 admin flights, F10 Google sign-in, F11 loyalty, F12 admin crew; `V3` test data, S2 SQL scenarios, S3 database diagram, S4 report views (`V4`); Q1 application tests, Q2 security evaluation; the report (R1-R6). Details of each task are in `../is-plani.md`, endpoints in `../API.md`.
