-- =====================================================================
-- Scenario 4: online check-in and checked bags
--
-- Business case: a passenger with one "Extra checked bag" checks in
-- online the day before the flight and adds two bags.
-- Shows: the check-in window (opens 24 hours, closes 1 hour before
-- departure) as a query, the ticket status ISSUED -> CHECKED_IN, the
-- bag allowance (1 free bag + 1 per Extra checked bag bought) computed
-- from ticket_extra_service, and the 23 kg limit.
--
-- Run the whole file in MySQL Workbench. It runs in one transaction and
-- is rolled back at the end. The flight is one that leaves between 2
-- and 22 hours from now, so its check-in is open; the checks at the end
-- must all be PASS.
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
-- Step 1: a flight leaving soon, and a booking on it made last week
-- ---------------------------------------------------------------------
SELECT f.flight_no, f.dep_date INTO @fno, @fdate
FROM flight f
WHERE f.departure_time BETWEEN @now_ct + INTERVAL 2 HOUR AND @now_ct + INTERVAL 22 HOUR
  AND f.status IN ('SCHEDULED', 'DELAYED')
ORDER BY f.departure_time LIMIT 1;

INSERT INTO passenger (first_name, last_name, date_of_birth, email, phone)
VALUES ('Avery', 'Brooks', '1979-05-27', 'sql04.avery.brooks@example.com', '555-0104');
SET @holder = LAST_INSERT_ID();
INSERT INTO user_account (email, password_hash, role, passenger_id)
VALUES ('sql04.avery.brooks@example.com', NULL, 'CUSTOMER', @holder);
SET @user = LAST_INSERT_ID();

INSERT INTO reservation (pnr, created_at, status, trip_type, user_id)
VALUES ('SQLCHK', @now_ct - INTERVAL 7 DAY, 'CONFIRMED', 'ONE_WAY', @user);
INSERT INTO reservation_flight (pnr, flight_no, dep_date) VALUES ('SQLCHK', @fno, @fdate);
INSERT INTO passenger_reservation (pnr, passenger_id) VALUES ('SQLCHK', @holder);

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
VALUES ('9990000000401', @fare, NULL, 'ISSUED', 'SQLCHK', @holder, @fno, @fdate, @stype, @srow, @scol);
-- One Extra checked bag bought with the booking
INSERT INTO ticket_extra_service (ticket_no, service_code, quantity, price_paid)
SELECT '9990000000401', service_code, 1, unit_price FROM extra_service WHERE service_code = 'XBAG';
INSERT INTO payment (amount, method, status, paid_at, pnr)
VALUES (@fare + 35.00, 'CARD', 'SUCCEEDED', @now_ct - INTERVAL 7 DAY, 'SQLCHK');

-- ---------------------------------------------------------------------
-- Step 2: is check-in open for this ticket?
-- Expected: 1 row, opens_at <= now < closes_at, check_in_open = YES
-- ---------------------------------------------------------------------
SELECT t.ticket_no, CONCAT('SH ', SUBSTRING(f.flight_no, 3)) AS flight, f.departure_time,
       f.departure_time - INTERVAL 24 HOUR AS opens_at,
       f.departure_time - INTERVAL 1 HOUR AS closes_at,
       @now_ct AS now_ct,
       IF(t.status = 'ISSUED'
          AND @now_ct >= f.departure_time - INTERVAL 24 HOUR
          AND @now_ct < f.departure_time - INTERVAL 1 HOUR, 'YES', 'NO') AS check_in_open
FROM ticket t
JOIN flight f ON f.flight_no = t.flight_no AND f.dep_date = t.dep_date
WHERE t.ticket_no = '9990000000401';

-- ---------------------------------------------------------------------
-- Step 3: check in
-- ---------------------------------------------------------------------
UPDATE ticket SET status = 'CHECKED_IN', check_in_time = @now_ct WHERE ticket_no = '9990000000401';

-- ---------------------------------------------------------------------
-- Step 4: bags. Allowance = 1 free + quantity of XBAG on the ticket.
-- The tag is "SH" + 8 characters, made by the system.
-- ---------------------------------------------------------------------
INSERT INTO baggage (tag_no, bag_type, weight_kg, ticket_no) VALUES
    ('SHSQ4BAGA2', 'SUITCASE', 21.50, '9990000000401'),
    ('SHSQ4BAGB3', 'DUFFEL_BAG', 12.00, '9990000000401');

-- Bag allowance and use per ticket
-- Expected: 1 row, allowed_bags = 2, checked_bags = 2, can_add_another = NO
SELECT t.ticket_no, t.status,
       1 + COALESCE(x.quantity, 0) AS allowed_bags,
       COUNT(b.tag_no) AS checked_bags,
       COALESCE(SUM(b.weight_kg), 0) AS total_kg,
       IF(COUNT(b.tag_no) < 1 + COALESCE(x.quantity, 0), 'YES', 'NO') AS can_add_another
FROM ticket t
LEFT JOIN ticket_extra_service x ON x.ticket_no = t.ticket_no AND x.service_code = 'XBAG'
LEFT JOIN baggage b ON b.ticket_no = t.ticket_no
WHERE t.ticket_no = '9990000000401'
GROUP BY t.ticket_no, t.status, x.quantity;

-- The boarding pass data
-- Expected: 1 row with the passenger, flight, seat, cabin and both tags
SELECT CONCAT(p.first_name, ' ', p.last_name) AS passenger,
       CONCAT('SH ', SUBSTRING(f.flight_no, 3)) AS flight,
       r.departure_airport AS from_airport, r.arrival_airport AS to_airport,
       f.departure_time, CONCAT(t.seat_row_no, t.seat_col_letter) AS seat, c.name AS cabin,
       t.pnr, t.ticket_no, t.check_in_time,
       GROUP_CONCAT(b.tag_no ORDER BY b.tag_no SEPARATOR ', ') AS bag_tags
FROM ticket t
JOIN passenger p ON p.passenger_id = t.passenger_id
JOIN flight f ON f.flight_no = t.flight_no AND f.dep_date = t.dep_date
JOIN route r ON r.flight_no = f.flight_no
JOIN seat s ON s.type_code = t.seat_type_code AND s.row_no = t.seat_row_no AND s.col_letter = t.seat_col_letter
JOIN cabin_class c ON c.cabin_code = s.cabin_code
LEFT JOIN baggage b ON b.ticket_no = t.ticket_no
WHERE t.ticket_no = '9990000000401'
GROUP BY p.first_name, p.last_name, f.flight_no, r.departure_airport, r.arrival_airport, f.departure_time,
         t.seat_row_no, t.seat_col_letter, c.name, t.pnr, t.ticket_no, t.check_in_time;

-- ---------------------------------------------------------------------
-- Checks. Expected: every row says PASS.
-- ---------------------------------------------------------------------
SELECT 'Ticket is CHECKED_IN with a check-in time' AS check_name,
       IF((SELECT status FROM ticket WHERE ticket_no = '9990000000401') = 'CHECKED_IN'
          AND (SELECT check_in_time FROM ticket WHERE ticket_no = '9990000000401') IS NOT NULL, 'PASS', 'FAIL') AS result
UNION ALL
SELECT 'Check-in happened inside the 24 h to 1 h window',
       IF((SELECT COUNT(*) FROM ticket t JOIN flight f ON f.flight_no = t.flight_no AND f.dep_date = t.dep_date
            WHERE t.ticket_no = '9990000000401'
              AND t.check_in_time >= f.departure_time - INTERVAL 24 HOUR
              AND t.check_in_time < f.departure_time - INTERVAL 1 HOUR) = 1, 'PASS', 'FAIL')
UNION ALL
SELECT 'Bags do not exceed the allowance (1 free + 1 extra)',
       IF((SELECT COUNT(*) FROM baggage WHERE ticket_no = '9990000000401')
          <= 1 + (SELECT COALESCE(SUM(quantity), 0) FROM ticket_extra_service
                   WHERE ticket_no = '9990000000401' AND service_code = 'XBAG'), 'PASS', 'FAIL')
UNION ALL
SELECT 'No bag is heavier than 23 kg',
       IF((SELECT MAX(weight_kg) FROM baggage WHERE ticket_no = '9990000000401') <= 23, 'PASS', 'FAIL')
UNION ALL
SELECT 'Bag tags are 10 characters starting with SH',
       IF((SELECT COUNT(*) FROM baggage WHERE ticket_no = '9990000000401'
            AND CHAR_LENGTH(tag_no) = 10 AND tag_no LIKE 'SH%') = 2, 'PASS', 'FAIL');

ROLLBACK;
