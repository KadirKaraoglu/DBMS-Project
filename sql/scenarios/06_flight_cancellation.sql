-- =====================================================================
-- Scenario 6: the airline cancels a flight
--
-- Business case: an admin cancels a future flight that already has
-- bookings. Every booking with this flight is cancelled as a whole (a
-- round trip loses its other flight too), every ticket gives its seat
-- back, every successful payment is refunded, and each account holder
-- gets a FLIGHT_CANCELLED email.
-- Shows: finding the affected bookings through reservation_flight,
-- multi-table UPDATE with JOIN, and the before/after totals matching.
--
-- Run the whole file in MySQL Workbench. It runs in one transaction and
-- is rolled back at the end. The flight is the one with the most active
-- bookings in the next 2 to 14 days; the checks at the end must all be
-- PASS.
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
-- Step 1: the flight to cancel
-- ---------------------------------------------------------------------
SELECT f.flight_no, f.dep_date INTO @fno, @fdate
FROM flight f
JOIN reservation_flight rf ON rf.flight_no = f.flight_no AND rf.dep_date = f.dep_date
JOIN reservation res ON res.pnr = rf.pnr AND res.status <> 'CANCELLED'
WHERE f.dep_date BETWEEN @today + INTERVAL 2 DAY AND @today + INTERVAL 14 DAY
  AND f.status IN ('SCHEDULED', 'DELAYED')
GROUP BY f.flight_no, f.dep_date
ORDER BY COUNT(*) DESC, f.dep_date, f.flight_no
LIMIT 1;

-- The affected bookings, kept for the before/after comparison
CREATE TEMPORARY TABLE sql06_affected AS
SELECT res.pnr, res.status AS status_before, u.email,
       (SELECT COUNT(*) FROM ticket t WHERE t.pnr = res.pnr AND t.status <> 'CANCELLED') AS active_tickets,
       (SELECT COALESCE(SUM(p.amount), 0) FROM payment p WHERE p.pnr = res.pnr AND p.status = 'SUCCEEDED') AS paid
FROM reservation res
JOIN reservation_flight rf ON rf.pnr = res.pnr
JOIN user_account u ON u.user_id = res.user_id
WHERE rf.flight_no = @fno AND rf.dep_date = @fdate AND res.status <> 'CANCELLED';

SELECT COUNT(*), SUM(paid), SUM(active_tickets) INTO @bookings, @paid_before, @tickets_before FROM sql06_affected;

-- Expected: one row per affected booking (PENDING or CONFIRMED), with its
-- active tickets (all flights of the booking) and the amount paid
SELECT CONCAT('SH ', SUBSTRING(@fno, 3)) AS flight, @fdate AS dep_date, a.*
FROM sql06_affected a ORDER BY a.pnr;

-- Load of the flight before
SELECT flight_no, dep_date, status, seats_sold, seats_total, load_percent
FROM v_flight_load WHERE flight_no = @fno AND dep_date = @fdate;

-- ---------------------------------------------------------------------
-- Step 2: cancel, as the application does it
-- ---------------------------------------------------------------------
UPDATE flight SET status = 'CANCELLED' WHERE flight_no = @fno AND dep_date = @fdate;

UPDATE reservation res
JOIN sql06_affected a ON a.pnr = res.pnr
SET res.status = 'CANCELLED';

UPDATE ticket t
JOIN sql06_affected a ON a.pnr = t.pnr
SET t.status = 'CANCELLED', t.seat_type_code = NULL, t.seat_row_no = NULL, t.seat_col_letter = NULL;

UPDATE payment p
JOIN sql06_affected a ON a.pnr = p.pnr
SET p.status = 'REFUNDED'
WHERE p.status = 'SUCCEEDED';

INSERT INTO email_notification (email_type, delivery_status, sent_at, recipient_email, pnr)
SELECT 'FLIGHT_CANCELLED', 'QUEUED', NULL, a.email, a.pnr FROM sql06_affected a;

-- ---------------------------------------------------------------------
-- Step 3: after
-- Expected: every affected booking CANCELLED, 0 active tickets,
-- refunded = what was paid before, one FLIGHT_CANCELLED email each
-- ---------------------------------------------------------------------
SELECT res.pnr, a.status_before, res.status AS status_after,
       (SELECT COUNT(*) FROM ticket t WHERE t.pnr = res.pnr AND t.status <> 'CANCELLED') AS active_tickets,
       a.paid AS paid_before,
       (SELECT COALESCE(SUM(p.amount), 0) FROM payment p WHERE p.pnr = res.pnr AND p.status = 'REFUNDED') AS refunded_total,
       (SELECT COUNT(*) FROM email_notification e WHERE e.pnr = res.pnr AND e.email_type = 'FLIGHT_CANCELLED'
          AND e.delivery_status = 'QUEUED') AS cancel_emails
FROM reservation res JOIN sql06_affected a ON a.pnr = res.pnr
ORDER BY res.pnr;

-- Expected: status CANCELLED, seats_sold = 0
SELECT flight_no, dep_date, status, seats_sold, seats_total, load_percent
FROM v_flight_load WHERE flight_no = @fno AND dep_date = @fdate;

-- ---------------------------------------------------------------------
-- Checks. Expected: every row says PASS.
-- (MySQL cannot open a temporary table twice in one query, so the
-- numbers are collected first.)
-- ---------------------------------------------------------------------
SELECT COUNT(*) INTO @left_tickets FROM ticket t JOIN sql06_affected a ON a.pnr = t.pnr WHERE t.status <> 'CANCELLED';
SELECT COUNT(*) INTO @left_bookings FROM reservation res JOIN sql06_affected a ON a.pnr = res.pnr WHERE res.status <> 'CANCELLED';
SELECT COUNT(*) INTO @left_payments FROM payment p JOIN sql06_affected a ON a.pnr = p.pnr WHERE p.status = 'SUCCEEDED';
SELECT COALESCE(SUM(p.amount), 0) INTO @refunded FROM payment p JOIN sql06_affected a ON a.pnr = p.pnr WHERE p.status = 'REFUNDED';
SELECT COUNT(*) INTO @left_seats FROM ticket t JOIN sql06_affected a ON a.pnr = t.pnr WHERE t.seat_row_no IS NOT NULL;
SELECT COUNT(*) INTO @emails FROM email_notification e JOIN sql06_affected a ON a.pnr = e.pnr
WHERE e.email_type = 'FLIGHT_CANCELLED' AND e.delivery_status = 'QUEUED';

SELECT 'The flight had bookings to cancel' AS check_name,
       IF(@bookings > 0, 'PASS', 'FAIL') AS result
UNION ALL
SELECT 'The flight is CANCELLED',
       IF((SELECT status FROM flight WHERE flight_no = @fno AND dep_date = @fdate) = 'CANCELLED', 'PASS', 'FAIL')
UNION ALL
SELECT 'No active ticket is left on the flight',
       IF((SELECT COUNT(*) FROM ticket WHERE flight_no = @fno AND dep_date = @fdate AND status <> 'CANCELLED') = 0,
          'PASS', 'FAIL')
UNION ALL
SELECT 'Every affected booking is CANCELLED as a whole (all its flights)',
       IF(@left_tickets = 0 AND @left_bookings = 0, 'PASS', 'FAIL')
UNION ALL
SELECT 'Full refund: no successful payment left, refunded = paid before',
       IF(@left_payments = 0 AND @refunded = @paid_before, 'PASS', 'FAIL')
UNION ALL
SELECT 'Cancelled tickets gave their seats back',
       IF(@left_seats = 0, 'PASS', 'FAIL')
UNION ALL
SELECT 'One FLIGHT_CANCELLED email per affected booking',
       IF(@emails = @bookings, 'PASS', 'FAIL');

DROP TEMPORARY TABLE sql06_affected;
ROLLBACK;
