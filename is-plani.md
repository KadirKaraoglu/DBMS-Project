# Work Plan

This document lists the project's tasks in the order they should be done. **Nobody is assigned yet:** the team talks the tasks over and fills in the Owner column of the summary table.

Sizes (Small, Medium, Large) are rough estimates, only meant to share the work evenly.

## Where the grade comes from

Source: the COSC 3318 rubric. Application code alone is 15% of the grade.

| Group | Items | Points |
|---|---|---|
| Design and report | Introduction 5, User Requirements 5, ERD 20, Relational Schemas 20, Future Work 2, Conclusion 2, Work Distribution 1 | 55% |
| SQL | SQL Implementation 15, SQL Test 5 | 20% |
| Application, tests, security | Application Implementation 15, Application Tests 5, Security Evaluation 5 | 25% |

The instructor stresses two things: if the requirements or the ERD are simple, the grade will not be high even when the design matches them exactly. And for full marks, the application has to meet the written requirements completely. So every feature listed in R2 has to be built.

## Overall order

1. **Can start now:** T1, T2, T5, T6, S1, R1, R3, R4. These do not wait for anything.
2. **Once the entities are done:** F1 and F2, then F3 and F4. Most other features depend on them.
3. **In parallel:** F5-F12. Each can start once the task it depends on is merged.
4. **Once the main flow works:** S2, S3, S4, Q1, Q2.
5. **Last:** R5, R6.

## Summary

| Code | Task | Size | Needs first | Rubric | Owner |
|---|---|---|---|---|---|
| T1 | Flight entities (8 tables) | Large | - | Application | |
| T2 | User entities (3 tables) | Small | - | Application | |
| T3 | Crew entities (5 tables) | Medium | T1 | Application | |
| T4 | Reservation entities (9 tables) | Large | T1, T2 | Application | |
| T5 | Shared API structure | Small | - | Application | |
| T6 | Frontend skeleton | Medium | - | Application | |
| F1 | Sign-up, login and authorization | Large | T2, T5 | Application, Security | |
| F2 | Flight search | Medium | T1, T5 | Application | |
| F3 | Creating a reservation | Large | F1, F2, T4 | Application | |
| F4 | Payment (simulated) | Medium | F3 | Application | |
| F5 | Email notifications | Medium | F4 | Application | |
| F6 | My Trips and cancellation | Medium | F3 | Application | |
| F7 | Check-in and seat change | Large | F3 | Application | |
| F8 | Extra services and baggage | Medium | F3 | Application | |
| F9 | Admin: flight management | Large | F1 | Application | |
| F10 | Sign in with Google | Small | F1 | Application | |
| F11 | Loyalty account | Medium | F1, F4 | Application | |
| F12 | Admin: crew | Medium | T3, F9 | Application | |
| S1 | Test data (`V2__seed_data.sql`) | Medium | - | SQL Test | |
| S2 | Business scenario queries | Medium | S1 | SQL Test | |
| S3 | Database diagram and comparison with the ERD | Small | - | SQL Implementation | |
| S4 | Report views (`V4`) | Small | S1 | SQL Implementation | |
| Q1 | Application tests and screenshots | Medium | F1-F6 | Application Tests | |
| Q2 | Security evaluation | Medium | F1 | Security Evaluation | |
| R1 | Introduction | Small | - | Introduction | |
| R2 | User Requirements | Medium | Final feature list | User Requirements | |
| R3 | ERD and design rationale | Medium | - | ERD | |
| R4 | Relational Schemas | Large | - | Relational Schemas | |
| R5 | Future Work and Conclusion | Small | Other tasks | Future Work, Conclusion | |
| R6 | Work Distribution | Small | Other tasks | Work Distribution | |

## Foundation tasks

Features are built on top of these. Entities must match `V1__create_tables.sql` exactly: the application starts with `ddl-auto=validate` and fails on any mismatch. Composite keys use `@EmbeddedId` and `@MapsId`, ISA uses `@Inheritance(strategy = JOINED)`.

**T1. Flight entities.** `airport`, `route`, `aircraft_type`, `aircraft`, `cabin_class`, `seat`, `flight`, `flight_cabin_fare`. Most composite keys are here: `flight (flight_no, dep_date)`, `seat (type_code, row_no, col_letter)`. The pattern set here is the example the other entities follow.

**T2. User entities.** `passenger`, `user_account`, `loyalty_account`. There is an ISA between `user_account` and `loyalty_account`. Google users have an empty `password_hash`.

**T3. Crew entities.** `crew_member`, `pilot`, `cabin_crew`, `pilot_qualification`, `flight_crew_assignment`. There is an ISA from `crew_member` to `pilot` and `cabin_crew`. The column is `pilot_rank`, not `rank`.

**T4. Reservation entities.** `reservation`, `reservation_flight`, `passenger_reservation`, `ticket`, `extra_service`, `ticket_extra_service`, `baggage`, `payment`, `email_notification`. This is the most connected part: `ticket` is linked to the passenger reservation, the reservation flight and the seat.

**T5. Shared API structure.** Package layout (`controller`, `service`, `repository`, `dto`, `entity`), one error response format for every endpoint, and how validation errors are returned. Done before the features so everyone uses the same format.

**T6. Frontend skeleton.** Folder layout of `frontend/`, shared styles, the top bar, and a helper that manages the API address and the JWT in one place. Pages can be built with fake data until the endpoints are ready. The JSON format is agreed with the backend first. Decisions and mockups: `frontend/CLAUDE.md`.

## Features

A feature's controller, service, repository, DTOs and tests are written together, and its page is part of the same feature.

### Main flow (the demo needs these)

**F1. Sign-up, login and authorization.** Sign-up and login with email and password (at least 8 characters, a letter and a digit). Passwords are stored with BCrypt, login returns a JWT valid for 2 hours. The token is checked on every request. The current temporary "allow everything" setting is replaced with real rules: public paths, customer paths, admin-only paths. After 5 wrong passwords the account is locked for 15 minutes. The admin account is created at startup from `application-local.properties`.
- Tables: `user_account`, `passenger`
- Pages: sign-up, login

**F2. Flight search.** Flights by origin airport, destination airport, date and number of passengers, with the fare of every cabin; round trips use two separate lists. Only `SCHEDULED` and `DELAYED` flights at least 1 hour before departure are shown. Sort by departure time or price, filter by time of day, price and free seats.
- Tables: `airport`, `route`, `flight`, `flight_cabin_fare`, `cabin_class`
- Pages: search form, result list

**F3. Creating a reservation.** A `PENDING` reservation with the chosen flights and passengers. The seat is chosen during booking for every passenger on every flight; the cabin comes from the seat. A 6-character PNR (no 0, O, 1, I) and 13-digit ticket numbers are generated, and the cabin fare is written to the ticket. Seats are held for 15 minutes; when the hold runs out the reservation is cancelled and the seats are released.
- Rules checked in the service layer: at most 9 passengers per reservation; the schema does not stop the same passenger from getting two tickets on one flight; the seat must belong to the flight's aircraft type.
- Tables: `reservation`, `reservation_flight`, `passenger`, `passenger_reservation`, `ticket`
- Pages: passengers, seats, extras, review

**F4. Payment (simulated).** No real payment provider and no card details. The payment page shows the amount and two buttons, **Pay** and **Simulate failure**. Every attempt is its own `payment` row (`SUCCEEDED` or `FAILED`); a successful payment makes the reservation `CONFIRMED`. The server calculates the amount: the sum of the tickets' and extras' `price_paid`. A refund sets the payment to `REFUNDED`.
- Tables: `payment`, `reservation`
- Pages: payment, confirmation

**F5. Email notifications.** Gmail SMTP, sent in the background: booking confirmation, cancellation and refund, flight delay, flight cancelled by the airline. Every email is recorded as `QUEUED`, `SENT` or `FAILED`. A failed email never breaks the reservation and is not retried. Email is off by default (the content is written to the log) and turned on for the demo.
- Tables: `email_notification`
- No page

**F6. My Trips and cancellation.** The user's reservations (Upcoming, Past, Cancelled) and their details. Only the whole reservation can be cancelled, until 24 hours before the first flight, with a full refund. Users can only see their own reservations.
- Watch out: `uk_ticket_seat` also counts cancelled tickets. If the seat columns of a cancelled ticket are not cleared, that seat can never be sold again.
- Tables: `reservation`, `ticket`
- Pages: My Trips, booking detail

### More features (in the schema, after the main flow)

**F7. Check-in and seat change.** Check-in opens 24 hours and closes 1 hour before departure. The passenger can change seat within the same cabin, then sees a printable boarding pass. `check_in_time` is written and the ticket becomes `CHECKED_IN`. When the admin marks a flight `DEPARTED`, checked-in tickets become `BOARDED`. If two people pick the same seat at the same time, one of them gets a clear error.
- Tables: `seat`, `ticket`
- Pages: check-in, boarding pass

**F8. Extra services and baggage.** Extra services are added per ticket, only during booking, with the price at that moment; loyalty tiers get a discount on extras. Bags are added at check-in: 1 free checked bag per ticket plus one per "Extra checked bag" bought, at most 23 kg each.
- Tables: `extra_service`, `ticket_extra_service`, `baggage`
- Pages: extras step of the booking, baggage form at check-in

**F9. Admin: flight management.** Adding and editing airports, routes, aircraft, flights and fares, and updating flight status. Aircraft types and seat maps come from the test data only. Cancelling a flight cancels and refunds every booking on it. Admin only. Many small screens and endpoints, so the total is large.
- Tables: `airport`, `route`, `aircraft_type`, `aircraft`, `cabin_class`, `seat`, `flight`, `flight_cabin_fare`
- Pages: admin dashboard and management screens; if time runs out, the demo can use Swagger

**F10. Sign in with Google.** The frontend gets an ID token with Google Identity Services, the backend verifies it with `google-api-client` and returns its own JWT. If an account with the same email exists, the user is signed into it; otherwise an account is created with an empty `password_hash`.
- Tables: `user_account`
- Pages: Google button on the login page

**F11. Loyalty account.** The customer joins from the profile page. Miles are earned only for the account holder's own ticket, when it becomes `BOARDED`, equal to `route.distance_miles`. Tiers rise with the balance and never drop: 5,000 Silver, 15,000 Gold, 30,000 Platinum. Miles cannot be spent.
- Tables: `loyalty_account`
- Pages: profile

**F12. Admin: crew.** Pilots and cabin crew, the aircraft types a pilot may fly, assigning crew to flights. A pilot is assigned only to a type they are qualified for, nobody is on two overlapping flights, and a flight can go to `BOARDING` only with a captain, a first officer and at least one cabin crew member.
- Tables: `crew_member`, `pilot`, `cabin_crew`, `pilot_qualification`, `flight_crew_assignment`
- Pages: admin screens

## SQL tasks

**S1. Test data.** Split into two migrations. `V2__seed_data.sql` (done): airports, routes, 12 aircraft and their seat maps, about 4,000 flights with fares, extra services and the demo accounts. `V3__seed_bookings_crew_loyalty.sql` (done): bookings, tickets, extras, bags, payments, emails, crew with 7 days of assignments, and loyalty. Realistic data for every table. Flight dates are calculated from the day the database is created (30 days back to 60 days ahead), so the demo always has fresh flights. 10 airports, about 22 routes, 2 flights a day, two aircraft types, about 300 reservations, demo customer accounts. Everyone sees the same data and the frontend works with it. Does not wait for the entities, only for V1.

**S2. Business scenario queries.** The SQL Test item: one file per scenario under `sql/scenarios/`, with inserts, queries and the expected result. Scenarios: round-trip booking, failed then successful payment, cancellation and refund, check-in and baggage, sold-out cabin, flight cancellation, miles and tier upgrade, load factor, daily revenue, popular routes. They are run in MySQL Workbench and the screenshots go into the report.

**S3. Database diagram.** The SQL Implementation item: MySQL Workbench reverse-engineers a diagram from `localhost:3307`, and it is compared with the ERD and the schema. Known differences: `Issued for` (fixed in the ERD, see below), `pilot_rank` instead of `rank` (`RANK` is a reserved word in MySQL), and `MULTI_CITY`, which stays in the schema but is not used.

**S4. Report views.** A `V4` migration with three views used by the admin dashboard and the report: `v_flight_load`, `v_daily_revenue`, `v_popular_routes`. No triggers or stored procedures. Done: `V4__report_views.sql`; the dashboard reads its revenue from `v_daily_revenue`, and the views give the same numbers as the matching API screens.

## Tests and security

**Q1. Application tests.** The Application Tests item: real scenarios are run end to end and screenshots are taken. Example flow: sign-up, search, booking, payment, email, cancellation. Error cases are shown too: 10 passengers, a taken seat, a failed payment.

**Q2. Security evaluation.** The Security Evaluation item. Full marks need four topics:
- **SQL injection:** inputs such as `' OR 1=1 --` are tried in the search and login fields.
- **Authentication:** requests without a token, with an expired token and with a tampered token must be rejected.
- **Authorization:** a customer must not reach admin paths, and a user must not reach someone else's reservation.
- **Encryption:** show that passwords are stored with BCrypt. The demo runs only on localhost, so there is no HTTPS; this limit is stated in R5.

## Report

**R1. Introduction.** The problem, why it matters, the goal of the solution and its impact.

**R2. User Requirements.** Requirements and use cases for every feature. Written once the feature list is final. A feature that will not be built is not written down.

**R3. ERD and design rationale.** The ERD and why it is designed this way: weak entities, ISA, M:N relationships. Full marks also need the reasoning. The ERD file should be added to the repository.

**R4. Relational Schemas.** Mapping from the ERD to tables and the special cases: composite keys, ISA tables, M:N tables, CHECK constraints, nullable columns, why the 9-passenger rule lives in the service.

**R5. Future Work and Conclusion.** Concrete improvements, a summary of what was done and what was learned.

**R6. Work Distribution.** Everyone's role and contribution. The Owner column in this document and the GitHub history are the sources.

## Decisions for the team

These were open questions. Kadir decided them so the work does not wait; if anyone disagrees, raise it with the team.

1. **`Issued for` arrow:** the ERD shows `Ticket - PassengerReservation` as 1:1, the schema as 1:N, because a round trip needs more than one ticket per passenger. **Decided:** only this arrow is changed to 1:N in the ERD; the composite keys stay as they are.
2. **Which cabin is a ticket for?** The `ticket` table has no cabin column. **Decided:** the seat is chosen during booking and the cabin comes from the seat, so the schema does not change.
3. **Status values:** **Decided:** the values in the schema stay. `MULTI_CITY` is not used (only one way and round trip), and payments are written directly as `SUCCEEDED` or `FAILED`, so `PENDING` is not used for payments.
   - `flight`: `SCHEDULED`, `BOARDING`, `DELAYED`, `DEPARTED`, `ARRIVED`, `CANCELLED`
   - `reservation`: `PENDING`, `CONFIRMED`, `CANCELLED`
   - `trip_type`: `ONE_WAY`, `ROUND_TRIP`, `MULTI_CITY`
   - `ticket`: `ISSUED`, `CHECKED_IN`, `BOARDED`, `CANCELLED`
   - `payment`: `PENDING`, `SUCCEEDED`, `FAILED`, `REFUNDED`
   - `role`: `CUSTOMER`, `ADMIN`
   - `tier`: `BASIC`, `SILVER`, `GOLD`, `PLATINUM`
4. **Payment:** Stripe is dropped; payment is simulated (see F4). It is not graded, and it needs no outside account.
5. **Airline name:** SHSU Airlines.
6. **Project description and deadline:** the rubric is the only project description; the deadline is about 2026-11-30.
7. **Report:** nothing has been written yet; it starts from scratch (R1-R6).
