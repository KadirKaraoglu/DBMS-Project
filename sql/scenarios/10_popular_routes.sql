-- =====================================================================
-- Scenario 10: popular routes
--
-- Business case: the home page shows the 4 most popular routes. A route
-- is an airport pair in one direction; it has two flight numbers (a
-- morning and an evening flight), so sales are added up per pair.
-- Shows: the report view v_popular_routes (V4) that GET /routes/popular
-- reads, grouping over two flight numbers, LEFT JOIN so routes without
-- sales still appear with 0, and that cancelled tickets do not count.
--
-- Run the whole file in MySQL Workbench. It runs in one transaction and
-- is rolled back at the end. The checks at the end must all be PASS.
-- =====================================================================

USE airline_db;

SET @utc = UTC_TIMESTAMP();
SET @mar1 = MAKEDATE(YEAR(@utc), 1) + INTERVAL 2 MONTH;
SET @nov1 = MAKEDATE(YEAR(@utc), 1) + INTERVAL 10 MONTH;
SET @dst_start = TIMESTAMP(@mar1 + INTERVAL ((8 - DAYOFWEEK(@mar1)) % 7) + 7 DAY, '08:00:00');
SET @dst_end = TIMESTAMP(@nov1 + INTERVAL ((8 - DAYOFWEEK(@nov1)) % 7) DAY, '07:00:00');
SET @now_ct = @utc - INTERVAL IF(@utc >= @dst_start AND @utc < @dst_end, 5, 6) HOUR;
SET @today = DATE(@now_ct);

START TRANSACTION;

-- ---------------------------------------------------------------------
-- Query 1: the home page list ("Popular routes", top 4)
-- Expected: 4 rows, most tickets first, with both city names
-- ---------------------------------------------------------------------
SELECT departure_airport, departure_city, arrival_airport, arrival_city, distance_miles,
       tickets_sold, ticket_revenue
FROM v_popular_routes
ORDER BY tickets_sold DESC, departure_airport, arrival_airport
LIMIT 4;

-- ---------------------------------------------------------------------
-- Query 2: every route with its two flight numbers and their share
-- Expected: 22 rows (11 airport pairs, both directions); each has two
-- flight numbers; routes without sales show 0
-- ---------------------------------------------------------------------
SELECT r.departure_airport, r.arrival_airport,
       GROUP_CONCAT(DISTINCT CONCAT('SH ', SUBSTRING(r.flight_no, 3)) ORDER BY r.flight_no SEPARATOR ' / ') AS flights,
       COUNT(t.ticket_no) AS tickets_sold,
       SUM(t.ticket_no IS NOT NULL AND MOD(CAST(SUBSTRING(r.flight_no, 3) AS UNSIGNED), 2) = 1) AS morning_tickets,
       SUM(t.ticket_no IS NOT NULL AND MOD(CAST(SUBSTRING(r.flight_no, 3) AS UNSIGNED), 2) = 0) AS evening_tickets
FROM route r
LEFT JOIN ticket t ON t.flight_no = r.flight_no AND t.status <> 'CANCELLED'
GROUP BY r.departure_airport, r.arrival_airport
ORDER BY tickets_sold DESC, r.departure_airport, r.arrival_airport;

-- ---------------------------------------------------------------------
-- Query 3: hubs. Tickets per departure airport, only airports with at
-- least 20 tickets (HAVING)
-- Expected: IAH and DFW, the two hubs, are at the top
-- ---------------------------------------------------------------------
SELECT departure_airport, departure_city, SUM(tickets_sold) AS tickets_sold, SUM(ticket_revenue) AS ticket_revenue
FROM v_popular_routes
GROUP BY departure_airport, departure_city
HAVING SUM(tickets_sold) >= 20
ORDER BY tickets_sold DESC;

-- ---------------------------------------------------------------------
-- Step: a group books the least popular route; then the booking is
-- cancelled. Only active tickets count.
-- ---------------------------------------------------------------------
SELECT departure_airport, arrival_airport, tickets_sold INTO @from, @to, @sold_before
FROM v_popular_routes ORDER BY tickets_sold, departure_airport, arrival_airport LIMIT 1;

SELECT f.flight_no, f.dep_date INTO @fno, @fdate
FROM flight f JOIN route r ON r.flight_no = f.flight_no
WHERE r.departure_airport = @from AND r.arrival_airport = @to
  AND f.dep_date = @today + INTERVAL 9 DAY AND f.status IN ('SCHEDULED', 'DELAYED')
ORDER BY f.departure_time LIMIT 1;

INSERT INTO passenger (first_name, last_name, date_of_birth, email, phone)
VALUES ('Rowan', 'Ellis', '1980-12-12', 'sql10.rowan.ellis@example.com', '555-0110');
SET @p1 = LAST_INSERT_ID();
INSERT INTO passenger (first_name, last_name, date_of_birth) VALUES ('Kai', 'Ellis', '1982-05-05');
SET @p2 = LAST_INSERT_ID();
INSERT INTO user_account (email, password_hash, role, passenger_id)
VALUES ('sql10.rowan.ellis@example.com', NULL, 'CUSTOMER', @p1);
SET @user = LAST_INSERT_ID();
INSERT INTO reservation (pnr, created_at, status, trip_type, user_id)
VALUES ('SQLPPR', @now_ct, 'CONFIRMED', 'ONE_WAY', @user);
INSERT INTO reservation_flight (pnr, flight_no, dep_date) VALUES ('SQLPPR', @fno, @fdate);
INSERT INTO passenger_reservation (pnr, passenger_id) VALUES ('SQLPPR', @p1), ('SQLPPR', @p2);

CREATE TEMPORARY TABLE sql10_seat AS
SELECT ROW_NUMBER() OVER (ORDER BY s.row_no DESC, s.col_letter) AS n, s.type_code, s.row_no, s.col_letter
FROM flight f JOIN aircraft a ON a.reg_no = f.reg_no
JOIN seat s ON s.type_code = a.type_code AND s.cabin_code = 'ECO'
WHERE f.flight_no = @fno AND f.dep_date = @fdate
  AND NOT EXISTS (SELECT 1 FROM ticket t WHERE t.flight_no = f.flight_no AND t.dep_date = f.dep_date
                  AND t.seat_row_no = s.row_no AND t.seat_col_letter = s.col_letter);
SELECT fare INTO @fare FROM flight_cabin_fare WHERE flight_no = @fno AND dep_date = @fdate AND cabin_code = 'ECO';
INSERT INTO ticket (ticket_no, price_paid, check_in_time, status, pnr, passenger_id, flight_no, dep_date,
                    seat_type_code, seat_row_no, seat_col_letter)
SELECT CONCAT('999000000100', s.n), @fare, NULL, 'ISSUED', 'SQLPPR', ELT(s.n, @p1, @p2),
       @fno, @fdate, s.type_code, s.row_no, s.col_letter
FROM sql10_seat s WHERE s.n <= 2;

SELECT tickets_sold INTO @sold_booked FROM v_popular_routes WHERE departure_airport = @from AND arrival_airport = @to;

UPDATE reservation SET status = 'CANCELLED' WHERE pnr = 'SQLPPR';
UPDATE ticket SET status = 'CANCELLED', seat_type_code = NULL, seat_row_no = NULL, seat_col_letter = NULL
WHERE pnr = 'SQLPPR';

SELECT tickets_sold INTO @sold_cancelled FROM v_popular_routes WHERE departure_airport = @from AND arrival_airport = @to;

-- Expected: +2 after the booking, back to the start after the cancellation
SELECT CONCAT(@from, ' -> ', @to) AS route, @sold_before AS before_booking, @sold_booked AS after_booking,
       @sold_cancelled AS after_cancellation;

-- ---------------------------------------------------------------------
-- Checks. Expected: every row says PASS.
-- ---------------------------------------------------------------------
SELECT 'Every airport pair is in the view, also without sales' AS check_name,
       IF((SELECT COUNT(*) FROM v_popular_routes)
          = (SELECT COUNT(*) FROM (SELECT DISTINCT departure_airport, arrival_airport FROM route) p), 'PASS', 'FAIL') AS result
UNION ALL
SELECT 'The view total equals all active tickets',
       IF((SELECT SUM(tickets_sold) FROM v_popular_routes)
          = (SELECT COUNT(*) FROM ticket WHERE status <> 'CANCELLED'), 'PASS', 'FAIL')
UNION ALL
SELECT 'A new booking adds its tickets to the route',
       IF(@sold_booked = @sold_before + 2, 'PASS', 'FAIL')
UNION ALL
SELECT 'Cancelled tickets do not count',
       IF(@sold_cancelled = @sold_before, 'PASS', 'FAIL');

DROP TEMPORARY TABLE sql10_seat;
ROLLBACK;
