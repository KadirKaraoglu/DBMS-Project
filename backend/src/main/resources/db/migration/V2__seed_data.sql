-- =====================================================================
-- Airline Reservation System - V2: seed data, part 1
-- Everything the flight search and booking need: airports, routes,
-- aircraft and seat maps, about 4,000 flights with fares, extra services
-- and the demo customer accounts. Bookings, crew and loyalty come later
-- in their own migration.
-- Flight dates are relative to the day the database is created
-- (30 days back to 60 days ahead). To get fresh dates:
--   docker compose --profile api down -v
-- Everyone and everything here is fictional; emails end in @example.com.
-- =====================================================================

-- ---------------------------------------------------------------------
-- "Now" in Texas time (America/Chicago). The Docker MySQL has no time
-- zone tables, so the daylight saving rule is written out: CDT (UTC-5)
-- from the 2nd Sunday of March to the 1st Sunday of November, else
-- CST (UTC-6). DAYOFWEEK: Sunday = 1.
-- ---------------------------------------------------------------------
SET @utc = UTC_TIMESTAMP();
SET @mar1 = MAKEDATE(YEAR(@utc), 1) + INTERVAL 2 MONTH;
SET @nov1 = MAKEDATE(YEAR(@utc), 1) + INTERVAL 10 MONTH;
SET @dst_start = TIMESTAMP(@mar1 + INTERVAL ((8 - DAYOFWEEK(@mar1)) % 7) + 7 DAY, '08:00:00');
SET @dst_end = TIMESTAMP(@nov1 + INTERVAL ((8 - DAYOFWEEK(@nov1)) % 7) DAY, '07:00:00');
SET @now_ct = @utc - INTERVAL IF(@utc >= @dst_start AND @utc < @dst_end, 5, 6) HOUR;
SET @today = DATE(@now_ct);

-- ---------------------------------------------------------------------
-- Airports: IAH and DFW are the hubs
-- ---------------------------------------------------------------------
INSERT INTO airport (airport_code, name, city, country) VALUES
    ('IAH', 'George Bush Intercontinental Airport', 'Houston', 'United States'),
    ('DFW', 'Dallas Fort Worth International Airport', 'Dallas', 'United States'),
    ('AUS', 'Austin-Bergstrom International Airport', 'Austin', 'United States'),
    ('SAT', 'San Antonio International Airport', 'San Antonio', 'United States'),
    ('LAX', 'Los Angeles International Airport', 'Los Angeles', 'United States'),
    ('JFK', 'John F. Kennedy International Airport', 'New York', 'United States'),
    ('ORD', 'O''Hare International Airport', 'Chicago', 'United States'),
    ('DEN', 'Denver International Airport', 'Denver', 'United States'),
    ('ATL', 'Hartsfield-Jackson Atlanta International Airport', 'Atlanta', 'United States'),
    ('SEA', 'Seattle-Tacoma International Airport', 'Seattle', 'United States');

-- ---------------------------------------------------------------------
-- Routes: 11 airport pairs, both directions, a morning and an evening
-- flight number each (44 flight numbers). SH1xx leave the first airport
-- of the pair, SH2xx fly back; odd numbers are morning, even evening.
-- ---------------------------------------------------------------------
INSERT INTO route (flight_no, distance_miles, departure_airport, arrival_airport) VALUES
    ('SH101', 224, 'IAH', 'DFW'),
    ('SH102', 224, 'IAH', 'DFW'),
    ('SH103', 140, 'IAH', 'AUS'),
    ('SH104', 140, 'IAH', 'AUS'),
    ('SH105', 1379, 'IAH', 'LAX'),
    ('SH106', 1379, 'IAH', 'LAX'),
    ('SH107', 1417, 'IAH', 'JFK'),
    ('SH108', 1417, 'IAH', 'JFK'),
    ('SH109', 925, 'IAH', 'ORD'),
    ('SH110', 925, 'IAH', 'ORD'),
    ('SH111', 689, 'IAH', 'ATL'),
    ('SH112', 689, 'IAH', 'ATL'),
    ('SH113', 247, 'DFW', 'SAT'),
    ('SH114', 247, 'DFW', 'SAT'),
    ('SH115', 641, 'DFW', 'DEN'),
    ('SH116', 641, 'DFW', 'DEN'),
    ('SH117', 1660, 'DFW', 'SEA'),
    ('SH118', 1660, 'DFW', 'SEA'),
    ('SH119', 1235, 'DFW', 'LAX'),
    ('SH120', 1235, 'DFW', 'LAX'),
    ('SH121', 1391, 'DFW', 'JFK'),
    ('SH122', 1391, 'DFW', 'JFK'),
    ('SH201', 224, 'DFW', 'IAH'),
    ('SH202', 224, 'DFW', 'IAH'),
    ('SH203', 140, 'AUS', 'IAH'),
    ('SH204', 140, 'AUS', 'IAH'),
    ('SH205', 1379, 'LAX', 'IAH'),
    ('SH206', 1379, 'LAX', 'IAH'),
    ('SH207', 1417, 'JFK', 'IAH'),
    ('SH208', 1417, 'JFK', 'IAH'),
    ('SH209', 925, 'ORD', 'IAH'),
    ('SH210', 925, 'ORD', 'IAH'),
    ('SH211', 689, 'ATL', 'IAH'),
    ('SH212', 689, 'ATL', 'IAH'),
    ('SH213', 247, 'SAT', 'DFW'),
    ('SH214', 247, 'SAT', 'DFW'),
    ('SH215', 641, 'DEN', 'DFW'),
    ('SH216', 641, 'DEN', 'DFW'),
    ('SH217', 1660, 'SEA', 'DFW'),
    ('SH218', 1660, 'SEA', 'DFW'),
    ('SH219', 1235, 'LAX', 'DFW'),
    ('SH220', 1235, 'LAX', 'DFW'),
    ('SH221', 1391, 'JFK', 'DFW'),
    ('SH222', 1391, 'JFK', 'DFW');

-- ---------------------------------------------------------------------
-- Cabins, aircraft types and seat maps
-- A320:    Business rows 1-3 (A C D F, 12 seats), Economy rows 4-28 (A-F, 150 seats)
-- 737-800: Business rows 1-4 (A C D F, 16 seats), Economy rows 5-28 (A-F, 144 seats)
-- ---------------------------------------------------------------------
INSERT INTO cabin_class (cabin_code, name) VALUES
    ('BUS', 'Business'),
    ('ECO', 'Economy');

INSERT INTO aircraft_type (type_code, model, manufacturer) VALUES
    ('A320', 'A320', 'Airbus'),
    ('B738', '737-800', 'Boeing');

INSERT INTO seat (type_code, row_no, col_letter, cabin_code)
WITH RECURSIVE seat_row AS (
    SELECT 1 AS row_no
    UNION ALL
    SELECT row_no + 1 FROM seat_row WHERE row_no < 28
),
seat_letter AS (
    SELECT 'A' AS col_letter UNION ALL SELECT 'B' UNION ALL SELECT 'C'
    UNION ALL SELECT 'D' UNION ALL SELECT 'E' UNION ALL SELECT 'F'
),
layout AS (
    SELECT 'A320' AS type_code, 3 AS business_rows
    UNION ALL SELECT 'B738', 4
)
SELECT l.type_code, r.row_no, s.col_letter, IF(r.row_no <= l.business_rows, 'BUS', 'ECO')
FROM layout l
CROSS JOIN seat_row r
CROSS JOIN seat_letter s
-- Business is 2-2, so it has no B and E seats
WHERE r.row_no > l.business_rows OR s.col_letter IN ('A', 'C', 'D', 'F');

-- 12 aircraft with fictional tail numbers
INSERT INTO aircraft (reg_no, in_service_since, type_code) VALUES
    ('N301SH', '2015-03-12', 'A320'),
    ('N302SH', '2015-08-27', 'A320'),
    ('N303SH', '2016-05-04', 'A320'),
    ('N304SH', '2017-01-19', 'A320'),
    ('N305SH', '2018-06-08', 'A320'),
    ('N306SH', '2019-10-15', 'A320'),
    ('N307SH', '2016-02-22', 'B738'),
    ('N308SH', '2017-09-30', 'B738'),
    ('N309SH', '2018-12-03', 'B738'),
    ('N310SH', '2020-04-17', 'B738'),
    ('N311SH', '2021-07-26', 'B738'),
    ('N312SH', '2022-11-09', 'B738');

-- ---------------------------------------------------------------------
-- Flights: every flight number once a day, from 30 days ago to 60 days
-- ahead. The daily schedule gives each flight its departure time, block
-- time in minutes and aircraft. An aircraft never has two overlapping
-- flights and always has at least 45 minutes between them.
-- Past flights are ARRIVED; today's flights depend on the current time.
-- ---------------------------------------------------------------------
INSERT INTO flight (flight_no, dep_date, departure_time, arrival_time, status, reg_no)
WITH RECURSIVE flight_day AS (
    SELECT CAST(@today - INTERVAL 30 DAY AS DATE) AS dep_date
    UNION ALL
    SELECT dep_date + INTERVAL 1 DAY FROM flight_day WHERE dep_date < @today + INTERVAL 60 DAY
),
daily_schedule AS (
        SELECT 'SH101' AS flight_no, TIME '08:20:00' AS dep_time, 65 AS block_min, 'N308SH' AS reg_no
        UNION ALL SELECT 'SH102', '16:40:00', 65, 'N312SH'
        UNION ALL SELECT 'SH103', '07:00:00', 55, 'N304SH'
        UNION ALL SELECT 'SH104', '15:20:00', 55, 'N308SH'
        UNION ALL SELECT 'SH105', '08:40:00', 205, 'N309SH'
        UNION ALL SELECT 'SH106', '17:00:00', 205, 'N310SH'
        UNION ALL SELECT 'SH107', '10:00:00', 205, 'N302SH'
        UNION ALL SELECT 'SH108', '18:20:00', 205, 'N307SH'
        UNION ALL SELECT 'SH109', '12:40:00', 155, 'N303SH'
        UNION ALL SELECT 'SH110', '21:00:00', 155, 'N311SH'
        UNION ALL SELECT 'SH111', '12:20:00', 125, 'N312SH'
        UNION ALL SELECT 'SH112', '20:40:00', 125, 'N304SH'
        UNION ALL SELECT 'SH113', '09:40:00', 70, 'N312SH'
        UNION ALL SELECT 'SH114', '18:00:00', 70, 'N304SH'
        UNION ALL SELECT 'SH115', '11:00:00', 125, 'N308SH'
        UNION ALL SELECT 'SH116', '19:20:00', 125, 'N312SH'
        UNION ALL SELECT 'SH117', '06:00:00', 255, 'N301SH'
        UNION ALL SELECT 'SH118', '14:20:00', 255, 'N309SH'
        UNION ALL SELECT 'SH119', '11:20:00', 195, 'N310SH'
        UNION ALL SELECT 'SH120', '19:40:00', 195, 'N303SH'
        UNION ALL SELECT 'SH121', '07:20:00', 210, 'N305SH'
        UNION ALL SELECT 'SH122', '15:40:00', 210, 'N302SH'
        UNION ALL SELECT 'SH201', '07:40:00', 65, 'N306SH'
        UNION ALL SELECT 'SH202', '16:00:00', 65, 'N301SH'
        UNION ALL SELECT 'SH203', '06:20:00', 55, 'N302SH'
        UNION ALL SELECT 'SH204', '14:40:00', 55, 'N304SH'
        UNION ALL SELECT 'SH205', '09:20:00', 205, 'N311SH'
        UNION ALL SELECT 'SH206', '17:40:00', 205, 'N305SH'
        UNION ALL SELECT 'SH207', '10:40:00', 205, 'N306SH'
        UNION ALL SELECT 'SH208', '19:00:00', 205, 'N301SH'
        UNION ALL SELECT 'SH209', '13:00:00', 155, 'N307SH'
        UNION ALL SELECT 'SH210', '21:20:00', 155, 'N306SH'
        UNION ALL SELECT 'SH211', '11:40:00', 125, 'N301SH'
        UNION ALL SELECT 'SH212', '20:00:00', 125, 'N309SH'
        UNION ALL SELECT 'SH213', '09:00:00', 70, 'N310SH'
        UNION ALL SELECT 'SH214', '17:20:00', 70, 'N303SH'
        UNION ALL SELECT 'SH215', '10:20:00', 125, 'N304SH'
        UNION ALL SELECT 'SH216', '18:40:00', 125, 'N308SH'
        UNION ALL SELECT 'SH217', '06:40:00', 255, 'N303SH'
        UNION ALL SELECT 'SH218', '15:00:00', 255, 'N311SH'
        UNION ALL SELECT 'SH219', '12:00:00', 195, 'N305SH'
        UNION ALL SELECT 'SH220', '20:20:00', 195, 'N302SH'
        UNION ALL SELECT 'SH221', '08:00:00', 210, 'N307SH'
        UNION ALL SELECT 'SH222', '16:20:00', 210, 'N306SH'
)
SELECT s.flight_no,
       d.dep_date,
       TIMESTAMP(d.dep_date, s.dep_time),
       TIMESTAMP(d.dep_date, s.dep_time) + INTERVAL s.block_min MINUTE,
       CASE
           WHEN TIMESTAMP(d.dep_date, s.dep_time) + INTERVAL s.block_min MINUTE <= @now_ct THEN 'ARRIVED'
           WHEN TIMESTAMP(d.dep_date, s.dep_time) <= @now_ct THEN 'DEPARTED'
           ELSE 'SCHEDULED'
       END,
       s.reg_no
FROM flight_day d
CROSS JOIN daily_schedule s;

-- ---------------------------------------------------------------------
-- Fares, fixed per flight and cabin:
--   Economy  = $49 + $0.11 per mile, 10% cheaper for evening flights
--   Business = Economy x 2.6
-- Rounded to whole dollars.
-- ---------------------------------------------------------------------
INSERT INTO flight_cabin_fare (flight_no, dep_date, cabin_code, fare)
SELECT f.flight_no,
       f.dep_date,
       c.cabin_code,
       ROUND(ROUND((49 + 0.11 * r.distance_miles) * IF(HOUR(f.departure_time) >= 14, 0.9, 1))
             * IF(c.cabin_code = 'BUS', 2.6, 1))
FROM flight f
JOIN route r ON r.flight_no = f.flight_no
CROSS JOIN cabin_class c;

-- A few future flights are delayed or cancelled, so the search and the
-- admin screens have something to show. A delay moves both times; the
-- aircraft still has enough time before its next flight.
UPDATE flight
SET status = 'DELAYED',
    departure_time = departure_time + INTERVAL 30 MINUTE,
    arrival_time = arrival_time + INTERVAL 30 MINUTE
WHERE (flight_no = 'SH105' AND dep_date = @today + INTERVAL 1 DAY)
   OR (flight_no = 'SH218' AND dep_date = @today + INTERVAL 2 DAY);

UPDATE flight
SET status = 'CANCELLED'
WHERE flight_no = 'SH116' AND dep_date = @today + INTERVAL 3 DAY;

-- ---------------------------------------------------------------------
-- Extra services
-- ---------------------------------------------------------------------
INSERT INTO extra_service (service_code, name, unit_price) VALUES
    ('MEAL', 'Meal', 15.00),
    ('PRIORITY', 'Priority boarding', 12.00),
    ('WIFI', 'Wi-Fi', 10.00),
    ('XBAG', 'Extra checked bag', 35.00);

-- ---------------------------------------------------------------------
-- Demo customer accounts. The shared demo password is in the README;
-- this is its BCrypt hash. The admin account is not here: it is created
-- at startup from the local settings.
--   alex.morgan  will be the Gold member with past flights (bookings come later)
--   jamie.lee    has passenger details, not a loyalty member
--   new.user     a fresh account without passenger details
-- ---------------------------------------------------------------------
INSERT INTO passenger (passenger_id, first_name, last_name, date_of_birth, email, phone) VALUES
    (1, 'Alex', 'Morgan', '1994-03-18', 'alex.morgan@example.com', '555-0142'),
    (2, 'Jamie', 'Lee', '1998-06-25', 'jamie.lee@example.com', '555-0177');

INSERT INTO user_account (user_id, email, password_hash, role, passenger_id) VALUES
    (1, 'alex.morgan@example.com', '$2a$10$Q3i5v/LDF0lQfJPPFbNjZ.rbvREG0nRpStkAt/EtbosmQbmJCMoxi', 'CUSTOMER', 1),
    (2, 'jamie.lee@example.com', '$2a$10$Q3i5v/LDF0lQfJPPFbNjZ.rbvREG0nRpStkAt/EtbosmQbmJCMoxi', 'CUSTOMER', 2),
    (3, 'new.user@example.com', '$2a$10$Q3i5v/LDF0lQfJPPFbNjZ.rbvREG0nRpStkAt/EtbosmQbmJCMoxi', 'CUSTOMER', NULL);
