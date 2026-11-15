-- =====================================================================
-- Airline Reservation System - V4: report views
-- Three read-only views for the admin dashboard, the SQL scenarios and
-- the report. They count the same way the API does, so a view and the
-- matching screen always show the same numbers:
--   * a sold seat is a ticket that is not CANCELLED (a cancelled
--     ticket has given its seat back)
--   * revenue is payments that are still SUCCEEDED: a refund turns the
--     payment into REFUNDED, so refunded money is not revenue
-- Views hold no data of their own; every query reads the tables as
-- they are at that moment. No triggers or stored procedures.
-- =====================================================================

-- ---------------------------------------------------------------------
-- v_flight_load: one row per flight, how full it is.
-- seats_total is every seat of the aircraft's type, in all cabins.
-- Used by: GET /admin/flights and the dashboard's todayFlights (same
-- numbers), and the "load factor" SQL scenario.
-- ---------------------------------------------------------------------
CREATE VIEW v_flight_load AS
SELECT f.flight_no,
       f.dep_date,
       r.departure_airport,
       r.arrival_airport,
       f.departure_time,
       f.status,
       f.reg_no,
       a.type_code,
       st.seats_total,
       COALESCE(sold.seats_sold, 0) AS seats_sold,
       ROUND(COALESCE(sold.seats_sold, 0) * 100 / st.seats_total) AS load_percent
FROM flight f
JOIN route r ON r.flight_no = f.flight_no
JOIN aircraft a ON a.reg_no = f.reg_no
JOIN (
    SELECT type_code, COUNT(*) AS seats_total
    FROM seat
    GROUP BY type_code
) st ON st.type_code = a.type_code
LEFT JOIN (
    SELECT flight_no, dep_date, COUNT(*) AS seats_sold
    FROM ticket
    WHERE status <> 'CANCELLED'
    GROUP BY flight_no, dep_date
) sold ON sold.flight_no = f.flight_no AND sold.dep_date = f.dep_date;

-- ---------------------------------------------------------------------
-- v_daily_revenue: one row per day with at least one payment attempt,
-- by the day of the attempt (paid_at, Texas time).
--   revenue         payments still SUCCEEDED (what the airline keeps)
--   refunded        payments of that day that were refunded later
--   failed_attempts payment attempts that failed
-- Used by: the dashboard's revenueByDay and revenueLast7Days, and the
-- "daily revenue" SQL scenario.
-- ---------------------------------------------------------------------
CREATE VIEW v_daily_revenue AS
SELECT DATE(p.paid_at) AS revenue_date,
       SUM(p.status = 'SUCCEEDED') AS successful_payments,
       COALESCE(SUM(CASE WHEN p.status = 'SUCCEEDED' THEN p.amount END), 0) AS revenue,
       COALESCE(SUM(CASE WHEN p.status = 'REFUNDED' THEN p.amount END), 0) AS refunded,
       SUM(p.status = 'FAILED') AS failed_attempts
FROM payment p
WHERE p.paid_at IS NOT NULL
GROUP BY DATE(p.paid_at);

-- ---------------------------------------------------------------------
-- v_popular_routes: one row per airport pair in one direction. A pair
-- has two flight numbers (morning and evening), so it is grouped by
-- airports, not by flight number. Pairs without sales have 0.
--   tickets_sold    tickets that are not cancelled, over all dates
--   ticket_revenue  what those tickets were sold for (price_paid)
-- Used by: GET /routes/popular (the top 4 by tickets_sold) and the
-- "popular routes" SQL scenario.
-- ---------------------------------------------------------------------
CREATE VIEW v_popular_routes AS
SELECT r.departure_airport,
       d.city AS departure_city,
       r.arrival_airport,
       a.city AS arrival_city,
       MAX(r.distance_miles) AS distance_miles,
       COUNT(t.ticket_no) AS tickets_sold,
       COALESCE(SUM(t.price_paid), 0) AS ticket_revenue
FROM route r
JOIN airport d ON d.airport_code = r.departure_airport
JOIN airport a ON a.airport_code = r.arrival_airport
LEFT JOIN ticket t ON t.flight_no = r.flight_no AND t.status <> 'CANCELLED'
GROUP BY r.departure_airport, d.city, r.arrival_airport, a.city;
