-- =====================================================================
-- Scenario 8: load factor (how full the flights are)
--
-- Business case: the operations team looks at how full the coming
-- flights are, per flight, per cabin and per route, and sees the
-- numbers change when a booking comes in.
-- Shows: the report view v_flight_load (V4), the same numbers computed
-- straight from the tables, GROUP BY with HAVING, and a view that
-- always reflects the current data (a view stores no rows).
--
-- Run the whole file in MySQL Workbench. It runs in one transaction and
-- is rolled back at the end. Dates are relative to today; the checks at
-- the end must all be PASS.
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
-- Query 1: the 10 fullest flights of the next 7 days
-- Expected: up to 10 rows, ordered by load_percent; seats_total is 162
-- for an A320 and 160 for a 737-800
-- ---------------------------------------------------------------------
SELECT CONCAT('SH ', SUBSTRING(flight_no, 3)) AS flight, dep_date, departure_airport, arrival_airport,
       departure_time, status, reg_no, type_code, seats_sold, seats_total, load_percent
FROM v_flight_load
WHERE dep_date BETWEEN @today AND @today + INTERVAL 7 DAY AND status <> 'CANCELLED'
ORDER BY load_percent DESC, seats_sold DESC, departure_time
LIMIT 10;

-- ---------------------------------------------------------------------
-- Query 2: load per cabin over the last 30 days (flown flights).
-- The cabin comes from the seat, because ticket has no cabin column.
-- Expected: 2 rows, Business and Economy, with seats offered, sold and %
-- ---------------------------------------------------------------------
SELECT c.name AS cabin,
       SUM(cap.seats) AS seats_offered,
       SUM(COALESCE(sold.seats_sold, 0)) AS seats_sold,
       ROUND(SUM(COALESCE(sold.seats_sold, 0)) * 100 / SUM(cap.seats), 1) AS load_percent
FROM flight f
JOIN aircraft a ON a.reg_no = f.reg_no
JOIN (SELECT type_code, cabin_code, COUNT(*) AS seats FROM seat GROUP BY type_code, cabin_code) cap
  ON cap.type_code = a.type_code
JOIN cabin_class c ON c.cabin_code = cap.cabin_code
LEFT JOIN (SELECT t.flight_no, t.dep_date, s.cabin_code, COUNT(*) AS seats_sold
           FROM ticket t
           JOIN seat s ON s.type_code = t.seat_type_code AND s.row_no = t.seat_row_no AND s.col_letter = t.seat_col_letter
           WHERE t.status <> 'CANCELLED'
           GROUP BY t.flight_no, t.dep_date, s.cabin_code) sold
  ON sold.flight_no = f.flight_no AND sold.dep_date = f.dep_date AND sold.cabin_code = cap.cabin_code
WHERE f.dep_date BETWEEN @today - INTERVAL 30 DAY AND @today - INTERVAL 1 DAY
  AND f.status <> 'CANCELLED'
GROUP BY c.cabin_code, c.name
ORDER BY c.cabin_code;

-- ---------------------------------------------------------------------
-- Query 3: average load per route over the last 30 days, only routes
-- with at least 10 sold seats in that time (HAVING)
-- Expected: one row per airport pair that has sales, fullest first
-- ---------------------------------------------------------------------
SELECT departure_airport, arrival_airport, COUNT(*) AS flights,
       SUM(seats_sold) AS seats_sold, ROUND(AVG(load_percent), 1) AS avg_load_percent
FROM v_flight_load
WHERE dep_date BETWEEN @today - INTERVAL 30 DAY AND @today - INTERVAL 1 DAY AND status <> 'CANCELLED'
GROUP BY departure_airport, arrival_airport
HAVING SUM(seats_sold) >= 10
ORDER BY avg_load_percent DESC, seats_sold DESC;

-- ---------------------------------------------------------------------
-- Step: a booking of 3 tickets comes in for a flight in 4 days, and the
-- view shows it at once.
-- ---------------------------------------------------------------------
SELECT f.flight_no, f.dep_date INTO @fno, @fdate
FROM flight f JOIN route r ON r.flight_no = f.flight_no
WHERE r.departure_airport = 'IAH' AND r.arrival_airport = 'LAX'
  AND f.dep_date = @today + INTERVAL 4 DAY AND f.status IN ('SCHEDULED', 'DELAYED')
ORDER BY f.departure_time LIMIT 1;

SELECT seats_sold, load_percent INTO @sold_before, @load_before
FROM v_flight_load WHERE flight_no = @fno AND dep_date = @fdate;

INSERT INTO passenger (first_name, last_name, date_of_birth, email, phone)
VALUES ('Reese', 'Walker', '1991-10-10', 'sql08.reese.walker@example.com', '555-0108');
SET @p1 = LAST_INSERT_ID();
INSERT INTO passenger (first_name, last_name, date_of_birth) VALUES ('Blake', 'Walker', '1993-02-02');
SET @p2 = LAST_INSERT_ID();
INSERT INTO passenger (first_name, last_name, date_of_birth) VALUES ('Emery', 'Walker', '2015-06-06');
SET @p3 = LAST_INSERT_ID();
INSERT INTO user_account (email, password_hash, role, passenger_id)
VALUES ('sql08.reese.walker@example.com', NULL, 'CUSTOMER', @p1);
SET @user = LAST_INSERT_ID();

INSERT INTO reservation (pnr, created_at, status, trip_type, user_id)
VALUES ('SQLLDF', @now_ct, 'CONFIRMED', 'ONE_WAY', @user);
INSERT INTO reservation_flight (pnr, flight_no, dep_date) VALUES ('SQLLDF', @fno, @fdate);
INSERT INTO passenger_reservation (pnr, passenger_id) VALUES ('SQLLDF', @p1), ('SQLLDF', @p2), ('SQLLDF', @p3);

CREATE TEMPORARY TABLE sql08_seat AS
SELECT ROW_NUMBER() OVER (ORDER BY s.row_no DESC, s.col_letter) AS n, s.type_code, s.row_no, s.col_letter
FROM flight f JOIN aircraft a ON a.reg_no = f.reg_no
JOIN seat s ON s.type_code = a.type_code AND s.cabin_code = 'ECO'
WHERE f.flight_no = @fno AND f.dep_date = @fdate
  AND NOT EXISTS (SELECT 1 FROM ticket t WHERE t.flight_no = f.flight_no AND t.dep_date = f.dep_date
                  AND t.seat_row_no = s.row_no AND t.seat_col_letter = s.col_letter);
SELECT fare INTO @fare FROM flight_cabin_fare WHERE flight_no = @fno AND dep_date = @fdate AND cabin_code = 'ECO';

INSERT INTO ticket (ticket_no, price_paid, check_in_time, status, pnr, passenger_id, flight_no, dep_date,
                    seat_type_code, seat_row_no, seat_col_letter)
SELECT CONCAT('999000000080', s.n), @fare, NULL, 'ISSUED', 'SQLLDF', ELT(s.n, @p1, @p2, @p3),
       @fno, @fdate, s.type_code, s.row_no, s.col_letter
FROM sql08_seat s WHERE s.n <= 3;

-- Expected: seats_sold is 3 more than before
SELECT CONCAT('SH ', SUBSTRING(flight_no, 3)) AS flight, dep_date, @sold_before AS sold_before, seats_sold AS sold_after,
       @load_before AS load_before, load_percent AS load_after, seats_total
FROM v_flight_load WHERE flight_no = @fno AND dep_date = @fdate;

-- ---------------------------------------------------------------------
-- Checks. Expected: every row says PASS.
-- ---------------------------------------------------------------------
SELECT 'The view counts the same as the tables, for every flight' AS check_name,
       IF((SELECT COUNT(*) FROM v_flight_load v
            WHERE v.seats_sold <> (SELECT COUNT(*) FROM ticket t
                                    WHERE t.flight_no = v.flight_no AND t.dep_date = v.dep_date
                                      AND t.status <> 'CANCELLED')
               OR v.seats_total <> (SELECT COUNT(*) FROM aircraft a JOIN seat s ON s.type_code = a.type_code
                                     WHERE a.reg_no = v.reg_no)) = 0, 'PASS', 'FAIL') AS result
UNION ALL
SELECT 'No flight is sold above its capacity',
       IF((SELECT COUNT(*) FROM v_flight_load WHERE seats_sold > seats_total) = 0, 'PASS', 'FAIL')
UNION ALL
SELECT 'The new booking shows in the view at once (+3 seats)',
       IF((SELECT seats_sold FROM v_flight_load WHERE flight_no = @fno AND dep_date = @fdate) = @sold_before + 3,
          'PASS', 'FAIL')
UNION ALL
SELECT 'Cancelled flights have no sold seats',
       IF((SELECT COUNT(*) FROM v_flight_load WHERE status = 'CANCELLED' AND seats_sold > 0) = 0, 'PASS', 'FAIL');

DROP TEMPORARY TABLE sql08_seat;
ROLLBACK;
