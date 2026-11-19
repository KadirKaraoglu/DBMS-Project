-- =====================================================================
-- Scenario 2: the first payment fails, the second succeeds
--
-- Business case: a customer books a one-way flight with a meal. The
-- first card payment fails ("Simulate failure"), the booking stays
-- PENDING and keeps its seat during the 15-minute hold; the second
-- attempt succeeds and the booking becomes CONFIRMED.
-- Shows: every attempt is its own payment row (1:N reservation ->
-- payment), the amount is computed from ticket and extra service
-- price_paid, and only SUCCEEDED payments count as revenue.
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
-- Step 1: a one-way booking DFW -> SAT in 7 days, Economy, with a meal
-- ---------------------------------------------------------------------
SELECT f.flight_no, f.dep_date INTO @fno, @fdate
FROM flight f JOIN route r ON r.flight_no = f.flight_no
WHERE r.departure_airport = 'DFW' AND r.arrival_airport = 'SAT'
  AND f.dep_date = @today + INTERVAL 7 DAY AND f.status IN ('SCHEDULED', 'DELAYED')
ORDER BY f.departure_time LIMIT 1;

INSERT INTO passenger (first_name, last_name, date_of_birth, email, phone)
VALUES ('Jordan', 'Hayes', '1987-02-14', 'sql02.jordan.hayes@example.com', '555-0102');
SET @holder = LAST_INSERT_ID();
INSERT INTO user_account (email, password_hash, role, passenger_id)
VALUES ('sql02.jordan.hayes@example.com', NULL, 'CUSTOMER', @holder);
SET @user = LAST_INSERT_ID();

INSERT INTO reservation (pnr, created_at, status, trip_type, user_id)
VALUES ('SQLPAY', @now_ct, 'PENDING', 'ONE_WAY', @user);
INSERT INTO reservation_flight (pnr, flight_no, dep_date) VALUES ('SQLPAY', @fno, @fdate);
INSERT INTO passenger_reservation (pnr, passenger_id) VALUES ('SQLPAY', @holder);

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
VALUES ('9990000000201', @fare, NULL, 'ISSUED', 'SQLPAY', @holder, @fno, @fdate, @stype, @srow, @scol);

-- Extra service: unit price x quantity; the customer is not a loyalty member, so no discount
INSERT INTO ticket_extra_service (ticket_no, service_code, quantity, price_paid)
SELECT '9990000000201', service_code, 1, unit_price * 1 FROM extra_service WHERE service_code = 'MEAL';

-- The amount the server charges: tickets + extras of the booking
SELECT (SELECT SUM(price_paid) FROM ticket WHERE pnr = 'SQLPAY')
     + (SELECT COALESCE(SUM(tes.price_paid), 0) FROM ticket_extra_service tes
         JOIN ticket t ON t.ticket_no = tes.ticket_no WHERE t.pnr = 'SQLPAY')
INTO @amount;

-- Revenue of today before the payments (from the report view)
SELECT COALESCE(MAX(revenue), 0) INTO @revenue_before FROM v_daily_revenue WHERE revenue_date = @today;

-- ---------------------------------------------------------------------
-- Step 2: first attempt fails (2 minutes after the booking)
-- ---------------------------------------------------------------------
INSERT INTO payment (amount, method, status, paid_at, pnr)
VALUES (@amount, 'CARD', 'FAILED', @now_ct + INTERVAL 2 MINUTE, 'SQLPAY');

-- After the failure: still PENDING, the seat is still held until the hold ends
-- Expected: PENDING, hold_ends_at = created_at + 15 minutes, seat_held = 1
SELECT res.pnr, res.status, res.created_at,
       res.created_at + INTERVAL 15 MINUTE AS hold_ends_at,
       (SELECT COUNT(*) FROM ticket t WHERE t.pnr = res.pnr AND t.status <> 'CANCELLED'
          AND t.seat_row_no IS NOT NULL) AS seat_held
FROM reservation res WHERE res.pnr = 'SQLPAY';

-- ---------------------------------------------------------------------
-- Step 3: second attempt succeeds (5 minutes after the booking, within
-- the hold), the booking is confirmed and the email is queued
-- ---------------------------------------------------------------------
INSERT INTO payment (amount, method, status, paid_at, pnr)
VALUES (@amount, 'CARD', 'SUCCEEDED', @now_ct + INTERVAL 5 MINUTE, 'SQLPAY');
UPDATE reservation SET status = 'CONFIRMED' WHERE pnr = 'SQLPAY';
INSERT INTO email_notification (email_type, delivery_status, sent_at, recipient_email, pnr)
VALUES ('BOOKING_CONFIRMED', 'QUEUED', NULL, 'sql02.jordan.hayes@example.com', 'SQLPAY');

-- All payment attempts of the booking, as the booking detail page lists them
-- Expected: 2 rows, FAILED then SUCCEEDED, the same amount (fare + 15.00 meal)
SELECT p.payment_id, p.paid_at, p.amount, p.method, p.status
FROM payment p WHERE p.pnr = 'SQLPAY' ORDER BY p.paid_at, p.payment_id;

-- What the amount is made of
-- Expected: 2 rows, the ticket (fare) and the meal (15.00); their sum is the amount
SELECT 'Ticket' AS item, t.ticket_no, NULL AS service, 1 AS quantity, t.price_paid
FROM ticket t WHERE t.pnr = 'SQLPAY'
UNION ALL
SELECT 'Extra service', tes.ticket_no, es.name, tes.quantity, tes.price_paid
FROM ticket_extra_service tes
JOIN extra_service es ON es.service_code = tes.service_code
JOIN ticket t ON t.ticket_no = tes.ticket_no
WHERE t.pnr = 'SQLPAY';

-- ---------------------------------------------------------------------
-- Checks. Expected: every row says PASS.
-- ---------------------------------------------------------------------
SELECT 'Two attempts are stored as two payment rows' AS check_name,
       IF((SELECT COUNT(*) FROM payment WHERE pnr = 'SQLPAY') = 2, 'PASS', 'FAIL') AS result
UNION ALL
SELECT 'Exactly one attempt failed and one succeeded',
       IF((SELECT SUM(status = 'FAILED') FROM payment WHERE pnr = 'SQLPAY') = 1
          AND (SELECT SUM(status = 'SUCCEEDED') FROM payment WHERE pnr = 'SQLPAY') = 1, 'PASS', 'FAIL')
UNION ALL
SELECT 'The successful amount is tickets + extras (fare + 15.00)',
       IF((SELECT amount FROM payment WHERE pnr = 'SQLPAY' AND status = 'SUCCEEDED') = @fare + 15.00, 'PASS', 'FAIL')
UNION ALL
SELECT 'The successful payment came within the 15-minute hold',
       IF((SELECT p.paid_at FROM payment p WHERE p.pnr = 'SQLPAY' AND p.status = 'SUCCEEDED')
          <= (SELECT created_at + INTERVAL 15 MINUTE FROM reservation WHERE pnr = 'SQLPAY'), 'PASS', 'FAIL')
UNION ALL
SELECT 'The booking is CONFIRMED',
       IF((SELECT status FROM reservation WHERE pnr = 'SQLPAY') = 'CONFIRMED', 'PASS', 'FAIL')
UNION ALL
SELECT 'Revenue of today grew by the successful payment only',
       IF((SELECT revenue FROM v_daily_revenue WHERE revenue_date = DATE(@now_ct + INTERVAL 5 MINUTE))
          - IF(DATE(@now_ct + INTERVAL 5 MINUTE) = @today, @revenue_before, 0) = @amount, 'PASS', 'FAIL');

ROLLBACK;
