-- =====================================================================
-- Scenario 5: a cabin sells out
--
-- Business case: on an Airbus A320 flight the last free Business seats
-- are sold to two groups. The search then shows Business as "Sold out"
-- while Economy is still for sale, and nobody can be given a seat that
-- is already taken.
-- Shows: free seats per cabin computed from seat (the aircraft type's
-- seat map) minus active tickets, INSERT ... SELECT with ROW_NUMBER()
-- to hand out seats, and the unique key uk_ticket_seat stopping a
-- double sale.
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
-- Step 1: an A320 flight in 20 days (12 Business seats: rows 1-3, A C D F)
-- ---------------------------------------------------------------------
SELECT f.flight_no, f.dep_date INTO @fno, @fdate
FROM flight f JOIN aircraft a ON a.reg_no = f.reg_no
WHERE a.type_code = 'A320' AND f.dep_date = @today + INTERVAL 20 DAY AND f.status IN ('SCHEDULED', 'DELAYED')
ORDER BY f.departure_time LIMIT 1;

-- Free seats per cabin before (a seat is taken by any ticket that is not CANCELLED)
-- Expected: 2 rows (Business, Economy); Business has at most 12 seats
SELECT s.cabin_code, COUNT(*) AS seats_total, SUM(t.ticket_no IS NOT NULL) AS seats_sold,
       COUNT(*) - SUM(t.ticket_no IS NOT NULL) AS seats_free
FROM flight f
JOIN aircraft a ON a.reg_no = f.reg_no
JOIN seat s ON s.type_code = a.type_code
LEFT JOIN ticket t ON t.flight_no = f.flight_no AND t.dep_date = f.dep_date
                  AND t.seat_row_no = s.row_no AND t.seat_col_letter = s.col_letter AND t.status <> 'CANCELLED'
WHERE f.flight_no = @fno AND f.dep_date = @fdate
GROUP BY s.cabin_code ORDER BY s.cabin_code;

-- The free Business seats, numbered
CREATE TEMPORARY TABLE sql05_free_seat AS
SELECT ROW_NUMBER() OVER (ORDER BY s.row_no, s.col_letter) AS n, s.type_code, s.row_no, s.col_letter
FROM flight f
JOIN aircraft a ON a.reg_no = f.reg_no
JOIN seat s ON s.type_code = a.type_code AND s.cabin_code = 'BUS'
WHERE f.flight_no = @fno AND f.dep_date = @fdate
  AND NOT EXISTS (SELECT 1 FROM ticket t WHERE t.flight_no = f.flight_no AND t.dep_date = f.dep_date
                  AND t.seat_row_no = s.row_no AND t.seat_col_letter = s.col_letter);
SELECT COUNT(*) INTO @free FROM sql05_free_seat;
SELECT fare INTO @bus_fare FROM flight_cabin_fare WHERE flight_no = @fno AND dep_date = @fdate AND cabin_code = 'BUS';

-- ---------------------------------------------------------------------
-- Step 2: two group bookings (at most 9 passengers each) take every free
-- Business seat. Passengers 1-6 book SQLFUL, the rest book SQLFUM.
-- ---------------------------------------------------------------------
INSERT INTO passenger (first_name, last_name, date_of_birth, email, phone)
VALUES ('Quinn', 'Parker', '1982-01-09', 'sql05.quinn.parker@example.com', '555-0105');
SET @holder_a = LAST_INSERT_ID();
INSERT INTO user_account (email, password_hash, role, passenger_id)
VALUES ('sql05.quinn.parker@example.com', NULL, 'CUSTOMER', @holder_a);
SET @user_a = LAST_INSERT_ID();
INSERT INTO passenger (first_name, last_name, date_of_birth, email, phone)
VALUES ('Skyler', 'Grant', '1975-12-19', 'sql05.skyler.grant@example.com', '555-0106');
SET @holder_b = LAST_INSERT_ID();
INSERT INTO user_account (email, password_hash, role, passenger_id)
VALUES ('sql05.skyler.grant@example.com', NULL, 'CUSTOMER', @holder_b);
SET @user_b = LAST_INSERT_ID();

-- Travel companions: one fictional person per remaining seat (seat 1 is holder A, seat 7 is holder B)
INSERT INTO passenger (first_name, last_name, date_of_birth, email, phone)
SELECT CONCAT('Guest', LPAD(fs.n, 2, '0')), 'Soldout', '1990-01-01' + INTERVAL fs.n DAY, NULL, NULL
FROM sql05_free_seat fs
WHERE fs.n NOT IN (1, 7);

CREATE TEMPORARY TABLE sql05_pax AS
SELECT fs.n,
       CASE fs.n WHEN 1 THEN @holder_a WHEN 7 THEN @holder_b
            ELSE (SELECT p.passenger_id FROM passenger p
                   WHERE p.last_name = 'Soldout' AND p.first_name = CONCAT('Guest', LPAD(fs.n, 2, '0'))
                   ORDER BY p.passenger_id DESC LIMIT 1) END AS passenger_id,
       IF(fs.n <= 6, 'SQLFUL', 'SQLFUM') AS pnr,
       fs.type_code, fs.row_no, fs.col_letter
FROM sql05_free_seat fs;

INSERT INTO reservation (pnr, created_at, status, trip_type, user_id) VALUES
    ('SQLFUL', @now_ct, 'CONFIRMED', 'ONE_WAY', @user_a),
    ('SQLFUM', @now_ct, 'CONFIRMED', 'ONE_WAY', @user_b);
INSERT INTO reservation_flight (pnr, flight_no, dep_date) VALUES
    ('SQLFUL', @fno, @fdate),
    ('SQLFUM', @fno, @fdate);
INSERT INTO passenger_reservation (pnr, passenger_id)
SELECT pnr, passenger_id FROM sql05_pax;

INSERT INTO ticket (ticket_no, price_paid, check_in_time, status, pnr, passenger_id, flight_no, dep_date,
                    seat_type_code, seat_row_no, seat_col_letter)
SELECT CONCAT('99900000005', LPAD(px.n, 2, '0')), @bus_fare, NULL, 'ISSUED', px.pnr, px.passenger_id,
       @fno, @fdate, px.type_code, px.row_no, px.col_letter
FROM sql05_pax px;

INSERT INTO payment (amount, method, status, paid_at, pnr)
SELECT SUM(price_paid), 'CARD', 'SUCCEEDED', @now_ct, pnr FROM ticket WHERE pnr IN ('SQLFUL', 'SQLFUM') GROUP BY pnr;

-- Expected: two bookings; together they hold every free Business seat, neither has more than 9 passengers
SELECT t.pnr, COUNT(*) AS passengers, GROUP_CONCAT(CONCAT(t.seat_row_no, t.seat_col_letter) ORDER BY t.seat_row_no, t.seat_col_letter) AS seats,
       SUM(t.price_paid) AS total
FROM ticket t WHERE t.pnr IN ('SQLFUL', 'SQLFUM') GROUP BY t.pnr ORDER BY t.pnr;

-- ---------------------------------------------------------------------
-- Step 3: the search result for 1 passenger, per cabin, as the
-- application shows it
-- Expected: Business seats_free = 0 and "Sold out"; Economy "Available"
-- ---------------------------------------------------------------------
SET @passengers = 1;
SELECT CONCAT('SH ', SUBSTRING(f.flight_no, 3)) AS flight, f.departure_time, c.name AS cabin, fare.fare,
       COUNT(*) - SUM(t.ticket_no IS NOT NULL) AS seats_free,
       IF(COUNT(*) - SUM(t.ticket_no IS NOT NULL) < @passengers, 'Sold out', 'Available') AS availability
FROM flight f
JOIN aircraft a ON a.reg_no = f.reg_no
JOIN seat s ON s.type_code = a.type_code
JOIN cabin_class c ON c.cabin_code = s.cabin_code
JOIN flight_cabin_fare fare ON fare.flight_no = f.flight_no AND fare.dep_date = f.dep_date AND fare.cabin_code = s.cabin_code
LEFT JOIN ticket t ON t.flight_no = f.flight_no AND t.dep_date = f.dep_date
                  AND t.seat_row_no = s.row_no AND t.seat_col_letter = s.col_letter AND t.status <> 'CANCELLED'
WHERE f.flight_no = @fno AND f.dep_date = @fdate
GROUP BY f.flight_no, f.departure_time, c.cabin_code, c.name, fare.fare
ORDER BY c.cabin_code;

-- ---------------------------------------------------------------------
-- Step 4: someone tries to sell seat 1A again. uk_ticket_seat refuses;
-- INSERT IGNORE turns the error into a warning so the script goes on.
-- ---------------------------------------------------------------------
INSERT INTO reservation (pnr, created_at, status, trip_type, user_id)
VALUES ('SQLFUN', @now_ct, 'PENDING', 'ONE_WAY', @user_a);
INSERT INTO reservation_flight (pnr, flight_no, dep_date) VALUES ('SQLFUN', @fno, @fdate);
INSERT INTO passenger_reservation (pnr, passenger_id) VALUES ('SQLFUN', @holder_b);
INSERT IGNORE INTO ticket (ticket_no, price_paid, check_in_time, status, pnr, passenger_id, flight_no, dep_date,
                           seat_type_code, seat_row_no, seat_col_letter)
VALUES ('9990000000599', @bus_fare, NULL, 'ISSUED', 'SQLFUN', @holder_b, @fno, @fdate, 'A320', 1, 'A');
SET @double_sale = ROW_COUNT();
-- Expected: double_sale_rows = 0
SELECT @double_sale AS double_sale_rows;

-- ---------------------------------------------------------------------
-- Checks. Expected: every row says PASS.
-- ---------------------------------------------------------------------
SELECT 'Business has no free seat left' AS check_name,
       IF((SELECT COUNT(*) FROM flight f JOIN aircraft a ON a.reg_no = f.reg_no
             JOIN seat s ON s.type_code = a.type_code AND s.cabin_code = 'BUS'
            WHERE f.flight_no = @fno AND f.dep_date = @fdate
              AND NOT EXISTS (SELECT 1 FROM ticket t WHERE t.flight_no = f.flight_no AND t.dep_date = f.dep_date
                              AND t.seat_row_no = s.row_no AND t.seat_col_letter = s.col_letter
                              AND t.status <> 'CANCELLED')) = 0, 'PASS', 'FAIL') AS result
UNION ALL
SELECT 'Economy is still for sale',
       IF((SELECT COUNT(*) FROM flight f JOIN aircraft a ON a.reg_no = f.reg_no
             JOIN seat s ON s.type_code = a.type_code AND s.cabin_code = 'ECO'
            WHERE f.flight_no = @fno AND f.dep_date = @fdate
              AND NOT EXISTS (SELECT 1 FROM ticket t WHERE t.flight_no = f.flight_no AND t.dep_date = f.dep_date
                              AND t.seat_row_no = s.row_no AND t.seat_col_letter = s.col_letter
                              AND t.status <> 'CANCELLED')) > 0, 'PASS', 'FAIL')
UNION ALL
SELECT 'No booking has more than 9 passengers',
       IF((SELECT MAX(c) FROM (SELECT COUNT(*) AS c FROM passenger_reservation
                                WHERE pnr IN ('SQLFUL', 'SQLFUM') GROUP BY pnr) x) <= 9, 'PASS', 'FAIL')
UNION ALL
SELECT 'A taken seat cannot be sold twice (uk_ticket_seat)',
       IF(@double_sale = 0, 'PASS', 'FAIL')
UNION ALL
SELECT 'No seat on the flight has two active tickets',
       IF((SELECT COUNT(*) FROM (SELECT seat_row_no, seat_col_letter FROM ticket
                                  WHERE flight_no = @fno AND dep_date = @fdate AND status <> 'CANCELLED'
                                  GROUP BY seat_row_no, seat_col_letter HAVING COUNT(*) > 1) d) = 0, 'PASS', 'FAIL');

DROP TEMPORARY TABLE sql05_pax;
DROP TEMPORARY TABLE sql05_free_seat;
ROLLBACK;
