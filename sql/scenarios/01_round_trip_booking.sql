-- =====================================================================
-- Scenario 1: round-trip booking for two passengers
--
-- Business case: a customer books Houston (IAH) -> Dallas (DFW) and
-- back for themselves and a companion, in Economy, and pays.
-- Shows: the M:N tables reservation_flight and passenger_reservation,
-- the ticket that points to both (composite foreign keys), fares taken
-- from flight_cabin_fare into price_paid, and the cabin read from the
-- seat (ticket has no cabin column).
--
-- Run the whole file in MySQL Workbench (lightning icon). Everything
-- runs in one transaction and is rolled back at the end, so the file
-- can be run again and the application data stays as it was.
-- Flight dates are relative to today, so flight numbers, seats and
-- fares differ from day to day; the checks at the end must all be PASS.
-- =====================================================================

USE airline_db;

-- "Now" in Texas time (America/Chicago), the same rule the seed data uses
SET @utc = UTC_TIMESTAMP();
SET @mar1 = MAKEDATE(YEAR(@utc), 1) + INTERVAL 2 MONTH;
SET @nov1 = MAKEDATE(YEAR(@utc), 1) + INTERVAL 10 MONTH;
SET @dst_start = TIMESTAMP(@mar1 + INTERVAL ((8 - DAYOFWEEK(@mar1)) % 7) + 7 DAY, '08:00:00');
SET @dst_end = TIMESTAMP(@nov1 + INTERVAL ((8 - DAYOFWEEK(@nov1)) % 7) DAY, '07:00:00');
SET @now_ct = @utc - INTERVAL IF(@utc >= @dst_start AND @utc < @dst_end, 5, 6) HOUR;
SET @today = DATE(@now_ct);

START TRANSACTION;

-- ---------------------------------------------------------------------
-- Step 1: the search. Outbound IAH -> DFW in 10 days, return DFW -> IAH
-- in 13 days; both on sale (SCHEDULED or DELAYED). The return must
-- leave at least 1 hour after the outbound lands.
-- ---------------------------------------------------------------------
SELECT f.flight_no, f.dep_date, f.arrival_time
INTO @out_no, @out_date, @out_arrival
FROM flight f
JOIN route r ON r.flight_no = f.flight_no
WHERE r.departure_airport = 'IAH' AND r.arrival_airport = 'DFW'
  AND f.dep_date = @today + INTERVAL 10 DAY
  AND f.status IN ('SCHEDULED', 'DELAYED')
ORDER BY f.departure_time
LIMIT 1;

SELECT f.flight_no, f.dep_date
INTO @ret_no, @ret_date
FROM flight f
JOIN route r ON r.flight_no = f.flight_no
WHERE r.departure_airport = 'DFW' AND r.arrival_airport = 'IAH'
  AND f.dep_date = @today + INTERVAL 13 DAY
  AND f.status IN ('SCHEDULED', 'DELAYED')
  AND f.departure_time >= @out_arrival + INTERVAL 1 HOUR
ORDER BY f.departure_time
LIMIT 1;

-- Search result: both flights with their Economy fare and free seats
-- Expected: 2 rows (outbound and return), each with a fare and free seats > 2
SELECT f.flight_no, r.departure_airport AS from_airport, r.arrival_airport AS to_airport,
       f.departure_time, f.arrival_time, f.status, fare.fare AS economy_fare,
       (SELECT COUNT(*) FROM seat s
         WHERE s.type_code = a.type_code AND s.cabin_code = 'ECO')
     - (SELECT COUNT(*) FROM ticket t JOIN seat s
            ON s.type_code = t.seat_type_code AND s.row_no = t.seat_row_no AND s.col_letter = t.seat_col_letter
         WHERE t.flight_no = f.flight_no AND t.dep_date = f.dep_date
           AND t.status <> 'CANCELLED' AND s.cabin_code = 'ECO') AS economy_seats_free
FROM flight f
JOIN route r ON r.flight_no = f.flight_no
JOIN aircraft a ON a.reg_no = f.reg_no
JOIN flight_cabin_fare fare ON fare.flight_no = f.flight_no AND fare.dep_date = f.dep_date AND fare.cabin_code = 'ECO'
WHERE (f.flight_no, f.dep_date) IN ((@out_no, @out_date), (@ret_no, @ret_date))
ORDER BY f.departure_time;

-- ---------------------------------------------------------------------
-- Step 2: the customer and the companion (fictional people)
-- ---------------------------------------------------------------------
INSERT INTO passenger (first_name, last_name, date_of_birth, email, phone)
VALUES ('Riley', 'Carter', '1990-04-12', 'sql01.riley.carter@example.com', '555-0101');
SET @holder = LAST_INSERT_ID();

INSERT INTO passenger (first_name, last_name, date_of_birth, email, phone)
VALUES ('Dana', 'Carter', '1992-09-30', NULL, NULL);
SET @companion = LAST_INSERT_ID();

INSERT INTO user_account (email, password_hash, role, passenger_id)
VALUES ('sql01.riley.carter@example.com', NULL, 'CUSTOMER', @holder);
SET @user = LAST_INSERT_ID();

-- ---------------------------------------------------------------------
-- Step 3: the booking (PENDING until it is paid)
-- ---------------------------------------------------------------------
INSERT INTO reservation (pnr, created_at, status, trip_type, user_id)
VALUES ('SQLRTP', @now_ct, 'PENDING', 'ROUND_TRIP', @user);

INSERT INTO reservation_flight (pnr, flight_no, dep_date) VALUES
    ('SQLRTP', @out_no, @out_date),
    ('SQLRTP', @ret_no, @ret_date);

INSERT INTO passenger_reservation (pnr, passenger_id) VALUES
    ('SQLRTP', @holder),
    ('SQLRTP', @companion);

-- Two free Economy seats next to each other on each flight (from the back)
SELECT a.type_code, s.row_no, s.col_letter INTO @out_type, @out_row1, @out_col1
FROM flight f JOIN aircraft a ON a.reg_no = f.reg_no
JOIN seat s ON s.type_code = a.type_code AND s.cabin_code = 'ECO'
WHERE f.flight_no = @out_no AND f.dep_date = @out_date
  AND NOT EXISTS (SELECT 1 FROM ticket t WHERE t.flight_no = f.flight_no AND t.dep_date = f.dep_date
                  AND t.seat_row_no = s.row_no AND t.seat_col_letter = s.col_letter)
ORDER BY s.row_no DESC, s.col_letter LIMIT 1;
SELECT s.row_no, s.col_letter INTO @out_row2, @out_col2
FROM flight f JOIN aircraft a ON a.reg_no = f.reg_no
JOIN seat s ON s.type_code = a.type_code AND s.cabin_code = 'ECO'
WHERE f.flight_no = @out_no AND f.dep_date = @out_date
  AND NOT EXISTS (SELECT 1 FROM ticket t WHERE t.flight_no = f.flight_no AND t.dep_date = f.dep_date
                  AND t.seat_row_no = s.row_no AND t.seat_col_letter = s.col_letter)
ORDER BY s.row_no DESC, s.col_letter LIMIT 1 OFFSET 1;

SELECT a.type_code, s.row_no, s.col_letter INTO @ret_type, @ret_row1, @ret_col1
FROM flight f JOIN aircraft a ON a.reg_no = f.reg_no
JOIN seat s ON s.type_code = a.type_code AND s.cabin_code = 'ECO'
WHERE f.flight_no = @ret_no AND f.dep_date = @ret_date
  AND NOT EXISTS (SELECT 1 FROM ticket t WHERE t.flight_no = f.flight_no AND t.dep_date = f.dep_date
                  AND t.seat_row_no = s.row_no AND t.seat_col_letter = s.col_letter)
ORDER BY s.row_no DESC, s.col_letter LIMIT 1;
SELECT s.row_no, s.col_letter INTO @ret_row2, @ret_col2
FROM flight f JOIN aircraft a ON a.reg_no = f.reg_no
JOIN seat s ON s.type_code = a.type_code AND s.cabin_code = 'ECO'
WHERE f.flight_no = @ret_no AND f.dep_date = @ret_date
  AND NOT EXISTS (SELECT 1 FROM ticket t WHERE t.flight_no = f.flight_no AND t.dep_date = f.dep_date
                  AND t.seat_row_no = s.row_no AND t.seat_col_letter = s.col_letter)
ORDER BY s.row_no DESC, s.col_letter LIMIT 1 OFFSET 1;

-- The fare at the moment of sale is copied into price_paid
SELECT fare INTO @out_fare FROM flight_cabin_fare
WHERE flight_no = @out_no AND dep_date = @out_date AND cabin_code = 'ECO';
SELECT fare INTO @ret_fare FROM flight_cabin_fare
WHERE flight_no = @ret_no AND dep_date = @ret_date AND cabin_code = 'ECO';

-- One ticket per passenger and flight: 2 passengers x 2 flights = 4 tickets
INSERT INTO ticket (ticket_no, price_paid, check_in_time, status, pnr, passenger_id, flight_no, dep_date,
                    seat_type_code, seat_row_no, seat_col_letter) VALUES
    ('9990000000101', @out_fare, NULL, 'ISSUED', 'SQLRTP', @holder,    @out_no, @out_date, @out_type, @out_row1, @out_col1),
    ('9990000000102', @out_fare, NULL, 'ISSUED', 'SQLRTP', @companion, @out_no, @out_date, @out_type, @out_row2, @out_col2),
    ('9990000000103', @ret_fare, NULL, 'ISSUED', 'SQLRTP', @holder,    @ret_no, @ret_date, @ret_type, @ret_row1, @ret_col1),
    ('9990000000104', @ret_fare, NULL, 'ISSUED', 'SQLRTP', @companion, @ret_no, @ret_date, @ret_type, @ret_row2, @ret_col2);

-- ---------------------------------------------------------------------
-- Step 4: payment. The server computes the amount: the sum of the
-- tickets' price_paid (no extras in this booking, no tax line).
-- ---------------------------------------------------------------------
SELECT SUM(price_paid) INTO @total FROM ticket WHERE pnr = 'SQLRTP';

INSERT INTO payment (amount, method, status, paid_at, pnr)
VALUES (@total, 'CARD', 'SUCCEEDED', @now_ct, 'SQLRTP');

UPDATE reservation SET status = 'CONFIRMED' WHERE pnr = 'SQLRTP';

INSERT INTO email_notification (email_type, delivery_status, sent_at, recipient_email, pnr)
VALUES ('BOOKING_CONFIRMED', 'QUEUED', NULL, 'sql01.riley.carter@example.com', 'SQLRTP');

-- ---------------------------------------------------------------------
-- Step 5: the itinerary, as the booking detail page shows it
-- Expected: 4 rows ordered by departure; the cabin is Economy for all,
-- read through ticket -> seat -> cabin_class
-- ---------------------------------------------------------------------
SELECT t.ticket_no,
       CONCAT(p.first_name, ' ', p.last_name) AS passenger,
       CONCAT('SH ', SUBSTRING(t.flight_no, 3)) AS flight,
       r.departure_airport AS from_airport,
       r.arrival_airport AS to_airport,
       f.departure_time,
       CONCAT(t.seat_row_no, t.seat_col_letter) AS seat,
       c.name AS cabin,
       t.price_paid,
       t.status
FROM ticket t
JOIN passenger p ON p.passenger_id = t.passenger_id
JOIN flight f ON f.flight_no = t.flight_no AND f.dep_date = t.dep_date
JOIN route r ON r.flight_no = f.flight_no
JOIN seat s ON s.type_code = t.seat_type_code AND s.row_no = t.seat_row_no AND s.col_letter = t.seat_col_letter
JOIN cabin_class c ON c.cabin_code = s.cabin_code
WHERE t.pnr = 'SQLRTP'
ORDER BY f.departure_time, p.last_name, p.first_name;

-- Booking summary
-- Expected: 1 row, CONFIRMED, ROUND_TRIP, 2 flights, 2 passengers,
-- 4 tickets, total = 2 x outbound fare + 2 x return fare = paid
SELECT res.pnr, res.status, res.trip_type, u.email AS account,
       (SELECT COUNT(*) FROM reservation_flight rf WHERE rf.pnr = res.pnr) AS flights,
       (SELECT COUNT(*) FROM passenger_reservation pr WHERE pr.pnr = res.pnr) AS passengers,
       (SELECT COUNT(*) FROM ticket t WHERE t.pnr = res.pnr) AS tickets,
       (SELECT SUM(t.price_paid) FROM ticket t WHERE t.pnr = res.pnr) AS ticket_total,
       (SELECT SUM(p.amount) FROM payment p WHERE p.pnr = res.pnr AND p.status = 'SUCCEEDED') AS paid
FROM reservation res
JOIN user_account u ON u.user_id = res.user_id
WHERE res.pnr = 'SQLRTP';

-- ---------------------------------------------------------------------
-- Checks. Expected: every row says PASS.
-- ---------------------------------------------------------------------
SELECT 'Two flights on the booking' AS check_name,
       IF((SELECT COUNT(*) FROM reservation_flight WHERE pnr = 'SQLRTP') = 2, 'PASS', 'FAIL') AS result
UNION ALL
SELECT 'Four tickets, one per passenger and flight',
       IF((SELECT COUNT(DISTINCT passenger_id, flight_no, dep_date) FROM ticket WHERE pnr = 'SQLRTP') = 4, 'PASS', 'FAIL')
UNION ALL
SELECT 'Return leaves at least 1 hour after the outbound lands',
       IF((SELECT f.departure_time FROM flight f WHERE f.flight_no = @ret_no AND f.dep_date = @ret_date)
          >= @out_arrival + INTERVAL 1 HOUR, 'PASS', 'FAIL')
UNION ALL
SELECT 'price_paid equals the Economy fare of each flight',
       IF((SELECT COUNT(*) FROM ticket t
             JOIN flight_cabin_fare fare ON fare.flight_no = t.flight_no AND fare.dep_date = t.dep_date
             JOIN seat s ON s.type_code = t.seat_type_code AND s.row_no = t.seat_row_no AND s.col_letter = t.seat_col_letter
            WHERE t.pnr = 'SQLRTP' AND fare.cabin_code = s.cabin_code AND fare.fare = t.price_paid) = 4, 'PASS', 'FAIL')
UNION ALL
SELECT 'Every seat belongs to the aircraft type of its flight',
       IF((SELECT COUNT(*) FROM ticket t
             JOIN flight f ON f.flight_no = t.flight_no AND f.dep_date = t.dep_date
             JOIN aircraft a ON a.reg_no = f.reg_no
            WHERE t.pnr = 'SQLRTP' AND a.type_code = t.seat_type_code) = 4, 'PASS', 'FAIL')
UNION ALL
SELECT 'Payment equals the ticket total and the booking is CONFIRMED',
       IF(@total = (SELECT amount FROM payment WHERE pnr = 'SQLRTP' AND status = 'SUCCEEDED')
          AND (SELECT status FROM reservation WHERE pnr = 'SQLRTP') = 'CONFIRMED', 'PASS', 'FAIL');

-- Nothing is kept: the application data stays as it was
ROLLBACK;
