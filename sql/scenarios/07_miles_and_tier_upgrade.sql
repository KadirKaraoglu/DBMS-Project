-- =====================================================================
-- Scenario 7: loyalty miles and the tier upgrade
--
-- Business case: a member with 4,900 miles (BASIC) flies with a
-- companion. When the flight departs, the checked-in tickets become
-- BOARDED; only the member's own ticket earns the route distance, and
-- the balance passes 5,000, so the tier rises to SILVER.
-- Shows: the ISA subtype loyalty_account (shares its key with
-- user_account), matching "own ticket" through user_account.passenger_id,
-- a tier computed from thresholds that never drops, and a check that
-- every seed member's balance equals the miles of their flown tickets.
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

-- Tier thresholds (app.loyalty.* in application.properties)
SET @silver = 5000, @gold = 15000, @platinum = 30000;

START TRANSACTION;

-- ---------------------------------------------------------------------
-- Part A: the seed members. Their balance must equal the distance of
-- their own BOARDED tickets in their own bookings.
-- Expected: every member's difference = 0; Alex Morgan is GOLD
-- ---------------------------------------------------------------------
SELECT la.member_no, la.holder_name, la.tier, la.miles_balance,
       COALESCE(SUM(r.distance_miles), 0) AS miles_from_tickets,
       la.miles_balance - COALESCE(SUM(r.distance_miles), 0) AS difference
FROM loyalty_account la
JOIN user_account u ON u.user_id = la.user_id
LEFT JOIN reservation res ON res.user_id = u.user_id
LEFT JOIN ticket t ON t.pnr = res.pnr AND t.passenger_id = u.passenger_id AND t.status = 'BOARDED'
LEFT JOIN route r ON r.flight_no = t.flight_no
GROUP BY la.user_id, la.member_no, la.holder_name, la.tier, la.miles_balance
ORDER BY la.miles_balance DESC;

-- The flights that earned miles for Alex Morgan (GET /me/loyalty/flights)
-- Expected: newest first; the miles add up to Alex's balance
SELECT CONCAT('SH ', SUBSTRING(f.flight_no, 3)) AS flight, f.dep_date,
       r.departure_airport AS from_airport, r.arrival_airport AS to_airport, r.distance_miles AS miles
FROM user_account u
JOIN reservation res ON res.user_id = u.user_id
JOIN ticket t ON t.pnr = res.pnr AND t.passenger_id = u.passenger_id AND t.status = 'BOARDED'
JOIN flight f ON f.flight_no = t.flight_no AND f.dep_date = t.dep_date
JOIN route r ON r.flight_no = f.flight_no
WHERE u.email = 'alex.morgan@example.com'
ORDER BY f.departure_time DESC;

-- ---------------------------------------------------------------------
-- Part B: a new member flies. Flight IAH -> DFW in 3 days.
-- ---------------------------------------------------------------------
SELECT f.flight_no, f.dep_date, r.distance_miles INTO @fno, @fdate, @distance
FROM flight f JOIN route r ON r.flight_no = f.flight_no
WHERE r.departure_airport = 'IAH' AND r.arrival_airport = 'DFW'
  AND f.dep_date = @today + INTERVAL 3 DAY AND f.status IN ('SCHEDULED', 'DELAYED')
ORDER BY f.departure_time LIMIT 1;

INSERT INTO passenger (first_name, last_name, date_of_birth, email, phone)
VALUES ('Taylor', 'Quinn', '1988-08-08', 'sql07.taylor.quinn@example.com', '555-0107');
SET @holder = LAST_INSERT_ID();
INSERT INTO passenger (first_name, last_name, date_of_birth, email, phone)
VALUES ('Sam', 'Quinn', '1989-03-15', NULL, NULL);
SET @companion = LAST_INSERT_ID();
INSERT INTO user_account (email, password_hash, role, passenger_id)
VALUES ('sql07.taylor.quinn@example.com', NULL, 'CUSTOMER', @holder);
SET @user = LAST_INSERT_ID();

-- ISA: the member row uses the user's id as its own primary key
INSERT INTO loyalty_account (user_id, member_no, holder_name, tier, miles_balance)
VALUES (@user, 'FF99990007', 'Taylor Quinn', 'BASIC', 4900);

INSERT INTO reservation (pnr, created_at, status, trip_type, user_id)
VALUES ('SQLMLS', @now_ct - INTERVAL 10 DAY, 'CONFIRMED', 'ONE_WAY', @user);
INSERT INTO reservation_flight (pnr, flight_no, dep_date) VALUES ('SQLMLS', @fno, @fdate);
INSERT INTO passenger_reservation (pnr, passenger_id) VALUES ('SQLMLS', @holder), ('SQLMLS', @companion);

SELECT a.type_code, s.row_no, s.col_letter INTO @stype, @row1, @col1
FROM flight f JOIN aircraft a ON a.reg_no = f.reg_no
JOIN seat s ON s.type_code = a.type_code AND s.cabin_code = 'ECO'
WHERE f.flight_no = @fno AND f.dep_date = @fdate
  AND NOT EXISTS (SELECT 1 FROM ticket t WHERE t.flight_no = f.flight_no AND t.dep_date = f.dep_date
                  AND t.seat_row_no = s.row_no AND t.seat_col_letter = s.col_letter)
ORDER BY s.row_no DESC, s.col_letter LIMIT 1;
SELECT s.row_no, s.col_letter INTO @row2, @col2
FROM flight f JOIN aircraft a ON a.reg_no = f.reg_no
JOIN seat s ON s.type_code = a.type_code AND s.cabin_code = 'ECO'
WHERE f.flight_no = @fno AND f.dep_date = @fdate
  AND NOT EXISTS (SELECT 1 FROM ticket t WHERE t.flight_no = f.flight_no AND t.dep_date = f.dep_date
                  AND t.seat_row_no = s.row_no AND t.seat_col_letter = s.col_letter)
ORDER BY s.row_no DESC, s.col_letter LIMIT 1 OFFSET 1;
SELECT fare INTO @fare FROM flight_cabin_fare WHERE flight_no = @fno AND dep_date = @fdate AND cabin_code = 'ECO';

-- Both passengers have checked in
INSERT INTO ticket (ticket_no, price_paid, check_in_time, status, pnr, passenger_id, flight_no, dep_date,
                    seat_type_code, seat_row_no, seat_col_letter) VALUES
    ('9990000000701', @fare, @now_ct, 'CHECKED_IN', 'SQLMLS', @holder,    @fno, @fdate, @stype, @row1, @col1),
    ('9990000000702', @fare, @now_ct, 'CHECKED_IN', 'SQLMLS', @companion, @fno, @fdate, @stype, @row2, @col2);
INSERT INTO payment (amount, method, status, paid_at, pnr)
VALUES (@fare * 2, 'CARD', 'SUCCEEDED', @now_ct - INTERVAL 10 DAY, 'SQLMLS');

-- Before. Expected: BASIC, 4900 miles
SELECT member_no, holder_name, tier, miles_balance FROM loyalty_account WHERE user_id = @user;

-- ---------------------------------------------------------------------
-- Step: the flight departs. Checked-in tickets become BOARDED (only the
-- tickets that became BOARDED in this step earn miles, so they are kept).
-- ---------------------------------------------------------------------
CREATE TEMPORARY TABLE sql07_boarded AS
SELECT ticket_no FROM ticket WHERE flight_no = @fno AND dep_date = @fdate AND status = 'CHECKED_IN';

UPDATE flight SET status = 'DEPARTED' WHERE flight_no = @fno AND dep_date = @fdate;
UPDATE ticket t JOIN sql07_boarded b ON b.ticket_no = t.ticket_no SET t.status = 'BOARDED';

-- Miles: the account holder's own ticket in their own booking, for members only
UPDATE loyalty_account la
JOIN (
    SELECT res.user_id, SUM(r.distance_miles) AS miles
    FROM sql07_boarded b
    JOIN ticket t ON t.ticket_no = b.ticket_no
    JOIN reservation res ON res.pnr = t.pnr
    JOIN user_account u ON u.user_id = res.user_id AND u.passenger_id = t.passenger_id
    JOIN route r ON r.flight_no = t.flight_no
    GROUP BY res.user_id
) earned ON earned.user_id = la.user_id
SET la.miles_balance = la.miles_balance + earned.miles;

-- The tier follows the balance and never drops: the higher of the old
-- tier and the tier the balance reaches
UPDATE loyalty_account
SET tier = ELT(GREATEST(FIELD(tier, 'BASIC', 'SILVER', 'GOLD', 'PLATINUM'),
                        1 + (miles_balance >= @silver) + (miles_balance >= @gold) + (miles_balance >= @platinum)),
               'BASIC', 'SILVER', 'GOLD', 'PLATINUM')
WHERE user_id = @user;

-- After. Expected: SILVER, 4900 + route distance (only one ticket counted)
SELECT member_no, holder_name, tier, miles_balance, @distance AS route_miles FROM loyalty_account WHERE user_id = @user;

-- Who earned what on this booking
-- Expected: the member's ticket earns the distance, the companion's earns 0
SELECT t.ticket_no, CONCAT(p.first_name, ' ', p.last_name) AS passenger, t.status,
       IF(u.passenger_id = t.passenger_id AND la.user_id IS NOT NULL, r.distance_miles, 0) AS miles_earned
FROM ticket t
JOIN passenger p ON p.passenger_id = t.passenger_id
JOIN reservation res ON res.pnr = t.pnr
JOIN user_account u ON u.user_id = res.user_id
LEFT JOIN loyalty_account la ON la.user_id = u.user_id
JOIN route r ON r.flight_no = t.flight_no
WHERE t.pnr = 'SQLMLS'
ORDER BY t.ticket_no;

-- ---------------------------------------------------------------------
-- Checks. Expected: every row says PASS.
-- ---------------------------------------------------------------------
SELECT 'Every seed member balance equals the miles of their flown tickets' AS check_name,
       IF((SELECT COUNT(*) FROM (
             SELECT la.user_id, la.miles_balance, COALESCE(SUM(r.distance_miles), 0) AS m
             FROM loyalty_account la
             JOIN user_account u ON u.user_id = la.user_id
             LEFT JOIN reservation res ON res.user_id = u.user_id
             LEFT JOIN ticket t ON t.pnr = res.pnr AND t.passenger_id = u.passenger_id AND t.status = 'BOARDED'
             LEFT JOIN route r ON r.flight_no = t.flight_no
             WHERE la.user_id <> @user
             GROUP BY la.user_id, la.miles_balance
             HAVING la.miles_balance <> m) x) = 0, 'PASS', 'FAIL') AS result
UNION ALL
SELECT 'Every seed member tier matches the thresholds',
       IF((SELECT COUNT(*) FROM loyalty_account
            WHERE user_id <> @user
              AND tier <> ELT(1 + (miles_balance >= @silver) + (miles_balance >= @gold) + (miles_balance >= @platinum),
                              'BASIC', 'SILVER', 'GOLD', 'PLATINUM')) = 0, 'PASS', 'FAIL')
UNION ALL
SELECT 'Both tickets are BOARDED after the departure',
       IF((SELECT COUNT(*) FROM ticket WHERE pnr = 'SQLMLS' AND status = 'BOARDED') = 2, 'PASS', 'FAIL')
UNION ALL
SELECT 'Only the member''s own ticket earned miles',
       IF((SELECT miles_balance FROM loyalty_account WHERE user_id = @user) = 4900 + @distance, 'PASS', 'FAIL')
UNION ALL
SELECT 'The tier rose from BASIC to SILVER',
       IF((SELECT tier FROM loyalty_account WHERE user_id = @user) = 'SILVER', 'PASS', 'FAIL');

DROP TEMPORARY TABLE sql07_boarded;
ROLLBACK;
