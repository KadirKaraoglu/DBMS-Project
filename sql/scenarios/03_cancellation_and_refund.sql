-- =====================================================================
-- Scenario 3: the customer cancels a paid booking and is refunded
--
-- Business case: a confirmed, paid booking is cancelled more than 24
-- hours before its first flight. The whole booking is cancelled, every
-- ticket too, the payment is refunded in full and the seat can be sold
-- again.
-- Shows: the 24-hour rule as a query, the refund as a status change
-- (SUCCEEDED -> REFUNDED), and a trap in the schema: uk_ticket_seat
-- also counts CANCELLED tickets, so cancelling must clear the seat
-- columns or the seat can never be sold again.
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
-- Step 1: a paid booking IAH -> ORD in 5 days, one passenger, with Wi-Fi
-- ---------------------------------------------------------------------
SELECT f.flight_no, f.dep_date INTO @fno, @fdate
FROM flight f JOIN route r ON r.flight_no = f.flight_no
WHERE r.departure_airport = 'IAH' AND r.arrival_airport = 'ORD'
  AND f.dep_date = @today + INTERVAL 5 DAY AND f.status IN ('SCHEDULED', 'DELAYED')
ORDER BY f.departure_time LIMIT 1;

INSERT INTO passenger (first_name, last_name, date_of_birth, email, phone)
VALUES ('Casey', 'Nolan', '1985-11-03', 'sql03.casey.nolan@example.com', '555-0103');
SET @holder = LAST_INSERT_ID();
INSERT INTO user_account (email, password_hash, role, passenger_id)
VALUES ('sql03.casey.nolan@example.com', NULL, 'CUSTOMER', @holder);
SET @user = LAST_INSERT_ID();

INSERT INTO reservation (pnr, created_at, status, trip_type, user_id)
VALUES ('SQLCNX', @now_ct - INTERVAL 2 DAY, 'CONFIRMED', 'ONE_WAY', @user);
INSERT INTO reservation_flight (pnr, flight_no, dep_date) VALUES ('SQLCNX', @fno, @fdate);
INSERT INTO passenger_reservation (pnr, passenger_id) VALUES ('SQLCNX', @holder);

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
VALUES ('9990000000301', @fare, NULL, 'ISSUED', 'SQLCNX', @holder, @fno, @fdate, @stype, @srow, @scol);
INSERT INTO ticket_extra_service (ticket_no, service_code, quantity, price_paid)
SELECT '9990000000301', service_code, 1, unit_price FROM extra_service WHERE service_code = 'WIFI';
INSERT INTO payment (amount, method, status, paid_at, pnr)
VALUES (@fare + 10.00, 'CARD', 'SUCCEEDED', @now_ct - INTERVAL 2 DAY, 'SQLCNX');

-- ---------------------------------------------------------------------
-- Step 2: may the customer cancel? Only until 24 hours before the first
-- flight of the booking.
-- Expected: 1 row, hours_left > 24, can_cancel = YES
-- ---------------------------------------------------------------------
SELECT res.pnr, MIN(f.departure_time) AS first_departure,
       TIMESTAMPDIFF(HOUR, @now_ct, MIN(f.departure_time)) AS hours_left,
       IF(MIN(f.departure_time) >= @now_ct + INTERVAL 24 HOUR AND res.status <> 'CANCELLED', 'YES', 'NO') AS can_cancel
FROM reservation res
JOIN reservation_flight rf ON rf.pnr = res.pnr
JOIN flight f ON f.flight_no = rf.flight_no AND f.dep_date = rf.dep_date
WHERE res.pnr = 'SQLCNX'
GROUP BY res.pnr, res.status;

-- ---------------------------------------------------------------------
-- Step 3: the trap. Cancel the ticket but forget to clear its seat:
-- another customer then cannot get the seat, because uk_ticket_seat
-- (flight_no, dep_date, seat_row_no, seat_col_letter) still sees it.
-- INSERT IGNORE turns the duplicate key error into a warning, so the
-- script goes on; ROW_COUNT() shows that nothing was inserted.
-- ---------------------------------------------------------------------
UPDATE ticket SET status = 'CANCELLED' WHERE pnr = 'SQLCNX';

INSERT INTO passenger (first_name, last_name, date_of_birth, email, phone)
VALUES ('Morgan', 'Reyes', '1993-07-21', 'sql03.morgan.reyes@example.com', NULL);
SET @other = LAST_INSERT_ID();
INSERT INTO user_account (email, password_hash, role, passenger_id)
VALUES ('sql03.morgan.reyes@example.com', NULL, 'CUSTOMER', @other);
SET @other_user = LAST_INSERT_ID();
INSERT INTO reservation (pnr, created_at, status, trip_type, user_id)
VALUES ('SQLCNY', @now_ct, 'PENDING', 'ONE_WAY', @other_user);
INSERT INTO reservation_flight (pnr, flight_no, dep_date) VALUES ('SQLCNY', @fno, @fdate);
INSERT INTO passenger_reservation (pnr, passenger_id) VALUES ('SQLCNY', @other);

INSERT IGNORE INTO ticket (ticket_no, price_paid, check_in_time, status, pnr, passenger_id, flight_no, dep_date,
                           seat_type_code, seat_row_no, seat_col_letter)
VALUES ('9990000000302', @fare, NULL, 'ISSUED', 'SQLCNY', @other, @fno, @fdate, @stype, @srow, @scol);
SET @inserted_while_seat_kept = ROW_COUNT();

-- Expected: inserted_while_seat_kept = 0 (the seat is blocked by a cancelled ticket)
SELECT @inserted_while_seat_kept AS inserted_while_seat_kept;

-- ---------------------------------------------------------------------
-- Step 4: the real cancellation, as the application does it:
-- booking CANCELLED, tickets CANCELLED with the seat columns cleared,
-- every successful payment REFUNDED, the cancellation email queued.
-- ---------------------------------------------------------------------
UPDATE reservation SET status = 'CANCELLED' WHERE pnr = 'SQLCNX';
UPDATE ticket
SET status = 'CANCELLED', seat_type_code = NULL, seat_row_no = NULL, seat_col_letter = NULL
WHERE pnr = 'SQLCNX';
UPDATE payment SET status = 'REFUNDED' WHERE pnr = 'SQLCNX' AND status = 'SUCCEEDED';
INSERT INTO email_notification (email_type, delivery_status, sent_at, recipient_email, pnr)
VALUES ('BOOKING_CANCELLED', 'QUEUED', NULL, 'sql03.casey.nolan@example.com', 'SQLCNX');

-- Now the other customer gets the same seat
INSERT IGNORE INTO ticket (ticket_no, price_paid, check_in_time, status, pnr, passenger_id, flight_no, dep_date,
                           seat_type_code, seat_row_no, seat_col_letter)
VALUES ('9990000000302', @fare, NULL, 'ISSUED', 'SQLCNY', @other, @fno, @fdate, @stype, @srow, @scol);
SET @inserted_after_cancel = ROW_COUNT();

-- Expected: inserted_after_cancel = 1
SELECT @inserted_after_cancel AS inserted_after_cancel;

-- The cancelled booking after the refund
-- Expected: booking CANCELLED, ticket CANCELLED without a seat,
-- payment REFUNDED for the full amount (fare + 10.00 Wi-Fi)
SELECT res.pnr, res.status AS booking_status, t.ticket_no, t.status AS ticket_status,
       CONCAT_WS('', t.seat_row_no, t.seat_col_letter) AS seat,
       p.amount AS payment_amount, p.status AS payment_status
FROM reservation res
JOIN ticket t ON t.pnr = res.pnr
JOIN payment p ON p.pnr = res.pnr
WHERE res.pnr = 'SQLCNX';

-- Who sits in that seat now
-- Expected: 1 row, the other customer's ticket in the same seat
SELECT t.ticket_no, t.pnr, CONCAT(p.first_name, ' ', p.last_name) AS passenger,
       CONCAT(t.seat_row_no, t.seat_col_letter) AS seat, t.status
FROM ticket t JOIN passenger p ON p.passenger_id = t.passenger_id
WHERE t.flight_no = @fno AND t.dep_date = @fdate AND t.seat_row_no = @srow AND t.seat_col_letter = @scol;

-- ---------------------------------------------------------------------
-- Checks. Expected: every row says PASS.
-- ---------------------------------------------------------------------
SELECT 'A cancelled ticket that keeps its seat blocks the seat' AS check_name,
       IF(@inserted_while_seat_kept = 0, 'PASS', 'FAIL') AS result
UNION ALL
SELECT 'Booking and every ticket are CANCELLED',
       IF((SELECT status FROM reservation WHERE pnr = 'SQLCNX') = 'CANCELLED'
          AND (SELECT COUNT(*) FROM ticket WHERE pnr = 'SQLCNX' AND status <> 'CANCELLED') = 0, 'PASS', 'FAIL')
UNION ALL
SELECT 'Cancelled tickets have no seat',
       IF((SELECT COUNT(*) FROM ticket WHERE pnr = 'SQLCNX' AND seat_row_no IS NOT NULL) = 0, 'PASS', 'FAIL')
UNION ALL
SELECT 'Full refund: nothing SUCCEEDED is left, REFUNDED = fare + extras',
       IF((SELECT COUNT(*) FROM payment WHERE pnr = 'SQLCNX' AND status = 'SUCCEEDED') = 0
          AND (SELECT SUM(amount) FROM payment WHERE pnr = 'SQLCNX' AND status = 'REFUNDED') = @fare + 10.00,
          'PASS', 'FAIL')
UNION ALL
SELECT 'The freed seat was sold again',
       IF(@inserted_after_cancel = 1, 'PASS', 'FAIL');

ROLLBACK;
