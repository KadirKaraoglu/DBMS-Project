# SQL test scenarios

Ten business scenarios for the "SQL Test" part of the report. Each file adds the data it needs (inserts), runs the queries a real screen or report would run, and ends with a table of checks that must all say **PASS**. The expected result is written as a comment above every query.

Every file runs inside one transaction and ends with `ROLLBACK`, so it never changes the application data and can be run again and again. Flight dates in the test data are relative to the day the database was created, so flight numbers, seats and amounts change from day to day; the checks do not.

| File | Scenario | What it shows |
|---|---|---|
| `01_round_trip_booking.sql` | Round trip for two passengers | `reservation_flight` and `passenger_reservation` (M:N), composite foreign keys of `ticket`, fare copied into `price_paid`, cabin read from the seat |
| `02_failed_then_successful_payment.sql` | First payment fails, second succeeds | One `payment` row per attempt, amount = tickets + extras, the 15-minute hold, revenue counts only `SUCCEEDED` |
| `03_cancellation_and_refund.sql` | Customer cancels and is refunded | The 24-hour rule, `SUCCEEDED` → `REFUNDED`, and the `uk_ticket_seat` trap (a cancelled ticket must give its seat back) |
| `04_check_in_and_baggage.sql` | Online check-in with two bags | Check-in window (24 h to 1 h), `ISSUED` → `CHECKED_IN`, bag allowance from `ticket_extra_service`, 23 kg limit |
| `05_sold_out_cabin.sql` | Business sells out | Free seats per cabin, `INSERT ... SELECT` with `ROW_NUMBER()`, "Sold out", `uk_ticket_seat` stops a double sale |
| `06_flight_cancellation.sql` | The airline cancels a flight | Affected bookings through `reservation_flight`, multi-table `UPDATE ... JOIN`, full refunds, one email per booking |
| `07_miles_and_tier_upgrade.sql` | Miles after a flight, BASIC → SILVER | ISA `loyalty_account`, only the holder's own ticket earns miles, tier from thresholds that never drops, seed balances verified |
| `08_flight_load_factor.sql` | How full the flights are | View `v_flight_load`, load per cabin and per route, `HAVING`, the view changing with a new booking |
| `09_daily_revenue.sql` | Revenue of the last 7 days | View `v_daily_revenue`, conditional `SUM`, how a failed attempt, a payment and a refund move the numbers |
| `10_popular_routes.sql` | The 4 most popular routes | View `v_popular_routes` (used by `GET /routes/popular`), grouping two flight numbers per route, cancelled tickets not counted |

## How to run

1. Start MySQL (`docker compose up -d`) and run the API once, so Flyway has created the tables, the test data and the views.
2. In MySQL Workbench connect to `localhost:3307`, user `root`, password `root`.
3. Open a file (File → Open SQL Script) and run all of it with the lightning icon (not the one with the cursor). Each `SELECT` opens its own result tab; the last tab is the checks.
4. For the report, take a screenshot of the main result tabs and the checks tab of each scenario.

From a terminal instead of Workbench: `docker exec -i airline-mysql mysql -uroot -proot -t < sql/scenarios/01_round_trip_booking.sql`

Test people are fictional and use `@example.com` addresses; test PNRs start with `SQL` and test ticket numbers with `999`.
