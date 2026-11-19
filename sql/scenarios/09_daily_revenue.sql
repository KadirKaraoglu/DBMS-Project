-- =====================================================================
-- Scenario 9: daily revenue
--
-- Business case: finance looks at the revenue of the last 7 days, then
-- follows one booking through a failed attempt, a payment and a refund
-- to see how each one moves the numbers of today.
-- Shows: the report view v_daily_revenue (V4) and its rule: revenue is
-- payments still SUCCEEDED, a refund turns the payment into REFUNDED
-- (so it leaves revenue), failed attempts are only counted. Also
-- aggregation by day with conditional SUM.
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
-- All payments of this scenario are made at the start of today, so they stay on today
SET @pay_time = TIMESTAMP(@today, '00:05:00');

START TRANSACTION;

-- ---------------------------------------------------------------------
-- Query 1: revenue of the last 7 days (the dashboard chart)
-- Expected: one row per day with payments, newest first
-- ---------------------------------------------------------------------
SELECT revenue_date, successful_payments, revenue, refunded, failed_attempts
FROM v_daily_revenue
WHERE revenue_date BETWEEN @today - INTERVAL 6 DAY AND @today
ORDER BY revenue_date DESC;

-- Query 2: the 7-day total and the average per day
-- Expected: 1 row; total = sum of the revenue column above
SELECT SUM(revenue) AS revenue_7_days, ROUND(AVG(revenue), 2) AS avg_per_day,
       SUM(refunded) AS refunded_7_days, SUM(failed_attempts) AS failed_7_days
FROM v_daily_revenue
WHERE revenue_date BETWEEN @today - INTERVAL 6 DAY AND @today;

-- Query 3: ticket revenue by route, for bookings with a successful
-- payment in the last 30 days (tables only, no view)
-- Expected: one row per airport pair with ticket revenue, highest first
SELECT r.departure_airport, r.arrival_airport, COUNT(*) AS tickets, SUM(t.price_paid) AS ticket_revenue
FROM ticket t
JOIN route r ON r.flight_no = t.flight_no
WHERE t.status <> 'CANCELLED'
  AND EXISTS (SELECT 1 FROM payment p WHERE p.pnr = t.pnr AND p.status = 'SUCCEEDED'
                AND DATE(p.paid_at) BETWEEN @today - INTERVAL 29 DAY AND @today)
GROUP BY r.departure_airport, r.arrival_airport
ORDER BY ticket_revenue DESC;

-- ---------------------------------------------------------------------
-- Step: one booking, three events on today
-- ---------------------------------------------------------------------
SELECT COALESCE(MAX(revenue), 0), COALESCE(MAX(refunded), 0), COALESCE(MAX(failed_attempts), 0)
INTO @rev0, @ref0, @fail0
FROM v_daily_revenue WHERE revenue_date = @today;

SELECT f.flight_no, f.dep_date INTO @fno, @fdate
FROM flight f JOIN route r ON r.flight_no = f.flight_no
WHERE r.departure_airport = 'IAH' AND r.arrival_airport = 'ATL'
  AND f.dep_date = @today + INTERVAL 6 DAY AND f.status IN ('SCHEDULED', 'DELAYED')
ORDER BY f.departure_time LIMIT 1;

INSERT INTO passenger (first_name, last_name, date_of_birth, email, phone)
VALUES ('Harper', 'Lane', '1984-04-04', 'sql09.harper.lane@example.com', '555-0109');
SET @holder = LAST_INSERT_ID();
INSERT INTO user_account (email, password_hash, role, passenger_id)
VALUES ('sql09.harper.lane@example.com', NULL, 'CUSTOMER', @holder);
SET @user = LAST_INSERT_ID();
INSERT INTO reservation (pnr, created_at, status, trip_type, user_id)
VALUES ('SQLREV', @pay_time, 'PENDING', 'ONE_WAY', @user);
INSERT INTO reservation_flight (pnr, flight_no, dep_date) VALUES ('SQLREV', @fno, @fdate);
INSERT INTO passenger_reservation (pnr, passenger_id) VALUES ('SQLREV', @holder);
SELECT a.type_code, s.row_no, s.col_letter INTO @stype, @srow, @scol
FROM flight f JOIN aircraft a ON a.reg_no = f.reg_no
JOIN seat s ON s.type_code = a.type_code AND s.cabin_code = 'ECO'
WHERE f.flight_no = @fno AND f.dep_date = @fdate
  AND NOT EXISTS (SELECT 1 FROM ticket t WHERE t.flight_no = f.flight_no AND t.dep_date = f.dep_date
                  AND t.seat_row_no = s.row_no AND t.seat_col_letter = s.col_letter)
ORDER BY s.row_no DESC, s.col_letter LIMIT 1;
SELECT fare INTO @fare FROM flight_cabin_fare WHERE flight_no = @fno AND dep_date = @fdate AND cabin_code = 'ECO';
INSERT INTO ticket (ticket_no, price_paid, check_in_time, status, pnr, passenger_id, flight_no, dep_date,
                    seat_type_code, seat_row_no, seat_col_letter)
VALUES ('9990000000901', @fare, NULL, 'ISSUED', 'SQLREV', @holder, @fno, @fdate, @stype, @srow, @scol);

-- Event 1: a failed attempt
INSERT INTO payment (amount, method, status, paid_at, pnr) VALUES (@fare, 'CARD', 'FAILED', @pay_time, 'SQLREV');
SELECT revenue, refunded, failed_attempts INTO @rev1, @ref1, @fail1 FROM v_daily_revenue WHERE revenue_date = @today;

-- Event 2: a successful payment
INSERT INTO payment (amount, method, status, paid_at, pnr)
VALUES (@fare, 'CARD', 'SUCCEEDED', @pay_time + INTERVAL 1 MINUTE, 'SQLREV');
UPDATE reservation SET status = 'CONFIRMED' WHERE pnr = 'SQLREV';
SELECT revenue, refunded, failed_attempts INTO @rev2, @ref2, @fail2 FROM v_daily_revenue WHERE revenue_date = @today;

-- Event 3: the customer cancels and is refunded
UPDATE reservation SET status = 'CANCELLED' WHERE pnr = 'SQLREV';
UPDATE ticket SET status = 'CANCELLED', seat_type_code = NULL, seat_row_no = NULL, seat_col_letter = NULL
WHERE pnr = 'SQLREV';
UPDATE payment SET status = 'REFUNDED' WHERE pnr = 'SQLREV' AND status = 'SUCCEEDED';
SELECT revenue, refunded, failed_attempts INTO @rev3, @ref3, @fail3 FROM v_daily_revenue WHERE revenue_date = @today;

-- Today's numbers after each event
-- Expected: failed +1 after event 1; revenue +fare after event 2;
-- after event 3 revenue is back where it started and refunded is +fare
SELECT 'start' AS moment, CAST(@rev0 AS DECIMAL(10,2)) AS revenue, CAST(@ref0 AS DECIMAL(10,2)) AS refunded,
       CAST(@fail0 AS UNSIGNED) AS failed_attempts
UNION ALL SELECT '1 failed attempt', CAST(@rev1 AS DECIMAL(10,2)), CAST(@ref1 AS DECIMAL(10,2)), CAST(@fail1 AS UNSIGNED)
UNION ALL SELECT '2 payment succeeded', CAST(@rev2 AS DECIMAL(10,2)), CAST(@ref2 AS DECIMAL(10,2)), CAST(@fail2 AS UNSIGNED)
UNION ALL SELECT '3 refunded', CAST(@rev3 AS DECIMAL(10,2)), CAST(@ref3 AS DECIMAL(10,2)), CAST(@fail3 AS UNSIGNED);

-- ---------------------------------------------------------------------
-- Checks. Expected: every row says PASS.
-- ---------------------------------------------------------------------
SELECT 'The view equals the payment table, for every day' AS check_name,
       IF((SELECT COUNT(*) FROM v_daily_revenue v
            WHERE v.revenue <> (SELECT COALESCE(SUM(p.amount), 0) FROM payment p
                                 WHERE DATE(p.paid_at) = v.revenue_date AND p.status = 'SUCCEEDED')
               OR v.failed_attempts <> (SELECT COUNT(*) FROM payment p
                                         WHERE DATE(p.paid_at) = v.revenue_date AND p.status = 'FAILED')) = 0,
          'PASS', 'FAIL') AS result
UNION ALL
SELECT 'A failed attempt adds no revenue, only a failed count',
       IF(@rev1 = @rev0 AND @fail1 = @fail0 + 1, 'PASS', 'FAIL')
UNION ALL
SELECT 'A successful payment adds its amount to revenue',
       IF(@rev2 = @rev1 + @fare, 'PASS', 'FAIL')
UNION ALL
SELECT 'A refund takes the amount out of revenue into refunded',
       IF(@rev3 = @rev0 AND @ref3 = @ref0 + @fare, 'PASS', 'FAIL');

ROLLBACK;
