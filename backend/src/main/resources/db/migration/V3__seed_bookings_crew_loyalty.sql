-- =====================================================================
-- Airline Reservation System - V3: seed data, part 2
-- Bookings, tickets, extras, bags, payments, emails, crew with their
-- assignments, and loyalty accounts. About 320 bookings and 650 tickets.
--
-- Everything is deterministic: the same numbers give the same data on
-- every machine. Dates are relative to the day this migration runs and
-- stay inside the flights that V2 created, so it also works on a
-- database that was created some days earlier.
--
-- Rules followed (see backend/CLAUDE.md):
--   * a cancelled ticket has no seat; an active ticket always has one
--   * a passenger is never twice on the same flight
--   * tickets of departed flights are BOARDED; inside the check-in
--     window (24 h to 1 h before departure) some are CHECKED_IN
--   * a booking on a cancelled flight is cancelled and refunded
--   * bags only on checked-in or boarded tickets, within the allowance
--   * miles = route distance of the member's own BOARDED tickets
--   * a crew member flies one aircraft per day, so never two
--     overlapping flights; pilots fly only their qualified type
--
-- Work tables (v3_*) are dropped at the end.
-- Everyone here is fictional; emails end in @example.com and phone
-- numbers are 555-01xx.
-- =====================================================================

-- "Now" in Texas time, the same rule as V2
SET @utc = UTC_TIMESTAMP();
SET @mar1 = MAKEDATE(YEAR(@utc), 1) + INTERVAL 2 MONTH;
SET @nov1 = MAKEDATE(YEAR(@utc), 1) + INTERVAL 10 MONTH;
SET @dst_start = TIMESTAMP(@mar1 + INTERVAL ((8 - DAYOFWEEK(@mar1)) % 7) + 7 DAY, '08:00:00');
SET @dst_end = TIMESTAMP(@nov1 + INTERVAL ((8 - DAYOFWEEK(@nov1)) % 7) DAY, '07:00:00');
SET @now_ct = @utc - INTERVAL IF(@utc >= @dst_start AND @utc < @dst_end, 5, 6) HOUR;
SET @today = DATE(@now_ct);

-- Letters of PNRs and bag tags: no 0, O, 1 or I
SET @chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';

-- ---------------------------------------------------------------------
-- Flight statuses: V2 set them for the moment the database was created.
-- Flights that have left or landed since then are brought up to date,
-- so they match the BOARDED tickets below. Nothing changes on a fresh
-- database.
-- ---------------------------------------------------------------------
UPDATE flight SET status = 'ARRIVED'
WHERE arrival_time <= @now_ct AND status IN ('SCHEDULED', 'DELAYED', 'BOARDING', 'DEPARTED');

UPDATE flight SET status = 'DEPARTED'
WHERE departure_time <= @now_ct AND arrival_time > @now_ct AND status IN ('SCHEDULED', 'DELAYED', 'BOARDING');

-- The days bookings are spread over: 30 days back to 55 ahead, cut to
-- the flights that exist (a return needs up to 5 more days)
SELECT GREATEST(MIN(dep_date), @today - INTERVAL 30 DAY),
       LEAST(MAX(dep_date) - INTERVAL 6 DAY, @today + INTERVAL 55 DAY)
INTO @span_start, @span_end
FROM flight;
SET @span_days = DATEDIFF(@span_end, @span_start) + 1;

-- =====================================================================
-- Crew: 10 captains, 10 first officers, 10 pursers, 20 flight attendants
-- =====================================================================
INSERT INTO crew_member (employee_id, first_name, last_name) VALUES
    (1, 'Daniel', 'Reyes'), (2, 'Patricia', 'Holt'), (3, 'Gregory', 'Shaw'), (4, 'Linda', 'Vaughn'),
    (5, 'Raymond', 'Ortiz'), (6, 'Sandra', 'Booker'), (7, 'Frank', 'Delgado'), (8, 'Teresa', 'Lyons'),
    (9, 'Howard', 'Pierce'), (10, 'Monica', 'Fuller'),
    (11, 'Tyler', 'Burke'), (12, 'Alicia', 'Ramos'), (13, 'Jordan', 'Fleming'), (14, 'Kendra', 'Moss'),
    (15, 'Austin', 'Wade'), (16, 'Brianna', 'Sutton'), (17, 'Cody', 'Mendez'), (18, 'Danielle', 'Frost'),
    (19, 'Evan', 'Harmon'), (20, 'Jasmine', 'Ochoa'),
    (21, 'Carmen', 'Vega'), (22, 'Derek', 'Lowe'), (23, 'Felicia', 'Grant'), (24, 'Gordon', 'Pratt'),
    (25, 'Irene', 'Castillo'), (26, 'Jerome', 'Bates'), (27, 'Kristen', 'Doyle'), (28, 'Leon', 'Fowler'),
    (29, 'Marsha', 'Cortez'), (30, 'Neil', 'Hensley'),
    (31, 'Ana', 'Salinas'), (32, 'Blake', 'Hogan'), (33, 'Cassie', 'Nolan'), (34, 'Devin', 'Pace'),
    (35, 'Elena', 'Ibarra'), (36, 'Felix', 'Conner'), (37, 'Gina', 'Rowe'), (38, 'Hector', 'Molina'),
    (39, 'Ivy', 'Blackwell'), (40, 'Jared', 'Keller'), (41, 'Kayla', 'Duran'), (42, 'Logan', 'Mercer'),
    (43, 'Maya', 'Serrano'), (44, 'Nathan', 'Briggs'), (45, 'Paige', 'Whitaker'), (46, 'Quinn', 'Avila'),
    (47, 'Rosa', 'Tanner'), (48, 'Sean', 'Gallagher'), (49, 'Tara', 'Espinoza'), (50, 'Victor', 'Lam');

-- Pilots 1-10 are captains, 11-20 first officers. License numbers are made up.
INSERT INTO pilot (employee_id, license_no, pilot_rank)
WITH RECURSIVE p AS (SELECT 1 AS id UNION ALL SELECT id + 1 FROM p WHERE id < 20)
SELECT id, CONCAT(IF(id <= 10, 'ATP-', 'CPL-'), 3100400 + id * 173), IF(id <= 10, 'CAPTAIN', 'FIRST_OFFICER')
FROM p;

-- Pilots 1-5 and 11-15 fly the A320, 6-10 and 16-20 the 737-800.
-- 5, 10, 15 and 20 are qualified for both types.
INSERT INTO pilot_qualification (employee_id, type_code)
WITH RECURSIVE p AS (SELECT 1 AS id UNION ALL SELECT id + 1 FROM p WHERE id < 20)
SELECT id, IF(MOD(id - 1, 10) < 5, 'A320', 'B738') FROM p
UNION ALL
SELECT id, IF(MOD(id - 1, 10) < 5, 'B738', 'A320') FROM p WHERE MOD(id, 5) = 0;

INSERT INTO cabin_crew (employee_id, position)
WITH RECURSIVE c AS (SELECT 21 AS id UNION ALL SELECT id + 1 FROM c WHERE id < 50)
SELECT id, IF(id <= 30, 'PURSER', 'FLIGHT_ATTENDANT') FROM c;

-- ---------------------------------------------------------------------
-- Assignments for today and the next 6 days. There are 5 crews per
-- aircraft type, each a captain, a first officer, a purser and a flight
-- attendant:
--   A320 crew c: pilots 1+c and 11+c, purser 21+c, attendant 31+c
--   B738 crew c: pilots 6+c and 16+c, purser 26+c, attendant 36+c
-- A crew flies every flight of one aircraft that day; an aircraft never
-- has overlapping flights, so neither does its crew. With 6 aircraft
-- per type and 5 crews, one aircraft of each type has no crew each day
-- (it rotates), which leaves flights for the admin to staff.
-- Attendants 41-50 are free every day.
-- Three flights miss their first officer on purpose, so the admin sees
-- the BOARDING crew check fail.
-- ---------------------------------------------------------------------
INSERT INTO flight_crew_assignment (flight_no, dep_date, employee_id, duty_role)
WITH RECURSIVE crew_day AS (
    SELECT 0 AS k UNION ALL SELECT k + 1 FROM crew_day WHERE k < 6
),
fleet AS (
    -- ROW_NUMBER() is unsigned; idx is made signed because idx - k below can be negative
    SELECT reg_no, type_code, CAST(ROW_NUMBER() OVER (PARTITION BY type_code ORDER BY reg_no) AS SIGNED) - 1 AS idx
    FROM aircraft
    WHERE reg_no BETWEEN 'N301SH' AND 'N312SH'
),
crewed AS (
    -- idx = k mod 6 is the aircraft without a crew; the others get crews 0-4
    SELECT f.flight_no, f.dep_date, fl.type_code, d.k, MOD(fl.idx - d.k - 1 + 12, 6) AS crew
    FROM crew_day d
    JOIN flight f ON f.dep_date = @today + INTERVAL d.k DAY
    JOIN fleet fl ON fl.reg_no = f.reg_no
    WHERE fl.idx <> MOD(d.k, 6) AND f.status <> 'CANCELLED'
),
duty AS (
    SELECT 'CAPTAIN' AS duty_role, 1 AS base
    UNION ALL SELECT 'FIRST_OFFICER', 11
    UNION ALL SELECT 'PURSER', 21
    UNION ALL SELECT 'FLIGHT_ATTENDANT', 31
)
SELECT c.flight_no, c.dep_date, d.base + c.crew + IF(c.type_code = 'B738', 5, 0), d.duty_role
FROM crewed c
CROSS JOIN duty d
WHERE NOT (d.duty_role = 'FIRST_OFFICER'
           AND ((c.flight_no = 'SH105' AND c.k = 1) OR (c.flight_no = 'SH209' AND c.k = 2)
                OR (c.flight_no = 'SH113' AND c.k = 4)));

-- =====================================================================
-- Customers: 40 accounts (users 1001-1040) with their passenger
-- records. They use the shared demo password (hash as in V2).
-- =====================================================================
INSERT INTO passenger (passenger_id, first_name, last_name, date_of_birth, email, phone) VALUES
    (1001, 'Maria', 'Garcia', '1987-04-12', 'maria.garcia@example.com', '555-0101'),
    (1002, 'James', 'Wilson', '1979-11-03', 'james.wilson@example.com', '555-0102'),
    (1003, 'Priya', 'Patel', '1991-07-22', 'priya.patel@example.com', '555-0103'),
    (1004, 'Michael', 'Brown', '1968-02-14', 'michael.brown@example.com', '555-0104'),
    (1005, 'Sofia', 'Hernandez', '1995-09-30', 'sofia.hernandez@example.com', '555-0105'),
    (1006, 'David', 'Kim', '1983-05-08', 'david.kim@example.com', '555-0106'),
    (1007, 'Emily', 'Johnson', '1990-12-19', 'emily.johnson@example.com', '555-0107'),
    (1008, 'Carlos', 'Martinez', '1975-03-27', 'carlos.martinez@example.com', '555-0108'),
    (1009, 'Hannah', 'Nguyen', '1999-08-05', 'hannah.nguyen@example.com', '555-0109'),
    (1010, 'Robert', 'Taylor', '1962-10-11', 'robert.taylor@example.com', '555-0110'),
    (1011, 'Aisha', 'Robinson', '1988-01-23', 'aisha.robinson@example.com', '555-0111'),
    (1012, 'Kevin', 'Anderson', '1981-06-16', 'kevin.anderson@example.com', '555-0112'),
    (1013, 'Laura', 'Thompson', '1973-04-02', 'laura.thompson@example.com', '555-0113'),
    (1014, 'Diego', 'Lopez', '1993-11-28', 'diego.lopez@example.com', '555-0114'),
    (1015, 'Rachel', 'Clark', '1985-07-09', 'rachel.clark@example.com', '555-0115'),
    (1016, 'Brian', 'Lewis', '1970-09-14', 'brian.lewis@example.com', '555-0116'),
    (1017, 'Mei', 'Chen', '1996-02-18', 'mei.chen@example.com', '555-0117'),
    (1018, 'Thomas', 'Walker', '1977-12-01', 'thomas.walker@example.com', '555-0118'),
    (1019, 'Olivia', 'Hall', '1992-05-25', 'olivia.hall@example.com', '555-0119'),
    (1020, 'Marcus', 'Allen', '1984-08-30', 'marcus.allen@example.com', '555-0120'),
    (1021, 'Grace', 'Young', '1998-03-12', 'grace.young@example.com', '555-0121'),
    (1022, 'Anthony', 'King', '1966-06-07', 'anthony.king@example.com', '555-0122'),
    (1023, 'Natalie', 'Wright', '1989-10-21', 'natalie.wright@example.com', '555-0123'),
    (1024, 'Jose', 'Rivera', '1980-01-15', 'jose.rivera@example.com', '555-0124'),
    (1025, 'Chloe', 'Scott', '1997-04-04', 'chloe.scott@example.com', '555-0125'),
    (1026, 'Andrew', 'Green', '1974-07-19', 'andrew.green@example.com', '555-0126'),
    (1027, 'Fatima', 'Adams', '1986-09-02', 'fatima.adams@example.com', '555-0127'),
    (1028, 'Ryan', 'Baker', '1994-12-24', 'ryan.baker@example.com', '555-0128'),
    (1029, 'Samantha', 'Nelson', '1982-02-09', 'samantha.nelson@example.com', '555-0129'),
    (1030, 'Eric', 'Carter', '1969-05-31', 'eric.carter@example.com', '555-0130'),
    (1031, 'Isabella', 'Mitchell', '1991-08-13', 'isabella.mitchell@example.com', '555-0131'),
    (1032, 'Jason', 'Perez', '1978-11-26', 'jason.perez@example.com', '555-0132'),
    (1033, 'Megan', 'Roberts', '1993-01-07', 'megan.roberts@example.com', '555-0133'),
    (1034, 'Luis', 'Turner', '1972-03-20', 'luis.turner@example.com', '555-0134'),
    (1035, 'Ashley', 'Phillips', '1987-06-28', 'ashley.phillips@example.com', '555-0135'),
    (1036, 'Daniel', 'Campbell', '1965-10-04', 'daniel.campbell@example.com', '555-0136'),
    (1037, 'Nicole', 'Parker', '1990-02-26', 'nicole.parker@example.com', '555-0137'),
    (1038, 'Steven', 'Evans', '1983-09-17', 'steven.evans@example.com', '555-0138'),
    (1039, 'Victoria', 'Edwards', '1995-05-03', 'victoria.edwards@example.com', '555-0139'),
    (1040, 'Benjamin', 'Collins', '1976-08-22', 'benjamin.collins@example.com', '555-0140');

INSERT INTO user_account (user_id, email, password_hash, role, passenger_id)
SELECT passenger_id, email, '$2a$10$Q3i5v/LDF0lQfJPPFbNjZ.rbvREG0nRpStkAt/EtbosmQbmJCMoxi', 'CUSTOMER', passenger_id
FROM passenger
WHERE passenger_id BETWEEN 1001 AND 1040;

-- =====================================================================
-- Booking plan: one row per booking. kind says what happened to it:
--   NORMAL            paid, CONFIRMED
--   CUSTOMER_CANCEL   paid, then cancelled by the customer, refunded
--   HOLD_EXPIRED      never paid, cancelled when the 15 minutes ran out
--   FLIGHT_CANCELLED  paid, then the airline cancelled a flight, refunded
-- =====================================================================
CREATE TABLE v3_plan (
    n           INT          NOT NULL,
    x           BIGINT,
    pnr         CHAR(6),
    user_id     BIGINT       NOT NULL,
    holder_pid  BIGINT       NOT NULL,
    trip_type   VARCHAR(20)  NOT NULL,
    out_no      VARCHAR(8)   NOT NULL,
    out_date    DATE         NOT NULL,
    ret_no      VARCHAR(8),
    ret_date    DATE,
    pax         INT          NOT NULL,
    cabin       VARCHAR(5)   NOT NULL,
    kind        VARCHAR(20)  NOT NULL,
    discount    INT          NOT NULL,
    created_at  DATETIME,
    status      VARCHAR(20),
    PRIMARY KEY (n)
);

-- 300 bookings of users 1001-1036 over all 44 flight numbers.
-- Every third one is a round trip (the return is the opposite flight
-- number 2 to 5 days later). 1 or 2 passengers, every 25th a family of
-- 3 or 4; every 7th flies Business.
-- The same user never gets the same flight twice: that would need the
-- same n mod 36 and n mod 44, so n values 396 apart (only 300 exist).
INSERT INTO v3_plan (n, user_id, holder_pid, trip_type, out_no, out_date, ret_no, ret_date, pax, cabin, kind, discount)
WITH RECURSIVE num AS (
    SELECT 1 AS n UNION ALL SELECT n + 1 FROM num WHERE n < 300
),
route_list AS (
    SELECT flight_no, ROW_NUMBER() OVER (ORDER BY flight_no) - 1 AS ri
    FROM route
    WHERE flight_no BETWEEN 'SH101' AND 'SH122' OR flight_no BETWEEN 'SH201' AND 'SH222'
)
SELECT num.n,
       1001 + MOD(num.n, 36),
       1001 + MOD(num.n, 36),
       IF(MOD(num.n, 3) = 0, 'ROUND_TRIP', 'ONE_WAY'),
       r.flight_no,
       @span_start + INTERVAL MOD(num.n * 13, @span_days) DAY,
       IF(MOD(num.n, 3) = 0, CONCAT(IF(SUBSTRING(r.flight_no, 3, 1) = '1', 'SH2', 'SH1'), SUBSTRING(r.flight_no, 4)), NULL),
       IF(MOD(num.n, 3) = 0, @span_start + INTERVAL (MOD(num.n * 13, @span_days) + 2 + MOD(num.n, 4)) DAY, NULL),
       1 + MOD(num.n, 2) + IF(MOD(num.n, 25) = 0, 2, 0),
       IF(MOD(num.n, 7) = 0, 'BUS', 'ECO'),
       CASE WHEN MOD(num.n, 17) = 0 THEN 'CUSTOMER_CANCEL'
            WHEN MOD(num.n, 23) = 0 THEN 'HOLD_EXPIRED'
            ELSE 'NORMAL' END,
       0
FROM num
JOIN route_list r ON r.ri = MOD(num.n * 7, 44);

-- Alex Morgan (user 1): the Gold member. Six past round trips on long
-- routes (16,014 miles), one of them with Jamie Lee; two upcoming trips
-- bought with the Gold extras discount (20%); one past cancellation.
-- Jamie Lee (user 2): one past and one upcoming flight, not a member.
INSERT INTO v3_plan (n, user_id, holder_pid, trip_type, out_no, out_date, ret_no, ret_date, pax, cabin, kind, discount)
SELECT 301, 1, 1, 'ROUND_TRIP', 'SH107', @span_start + INTERVAL 1 DAY, 'SH207', @span_start + INTERVAL 3 DAY, 1, 'ECO', 'NORMAL', 0
UNION ALL SELECT 302, 1, 1, 'ROUND_TRIP', 'SH105', @span_start + INTERVAL 5 DAY, 'SH205', @span_start + INTERVAL 7 DAY, 1, 'BUS', 'NORMAL', 0
UNION ALL SELECT 303, 1, 1, 'ROUND_TRIP', 'SH117', @span_start + INTERVAL 9 DAY, 'SH217', @span_start + INTERVAL 11 DAY, 2, 'ECO', 'NORMAL', 0
UNION ALL SELECT 304, 1, 1, 'ROUND_TRIP', 'SH121', @span_start + INTERVAL 13 DAY, 'SH221', @span_start + INTERVAL 15 DAY, 1, 'ECO', 'NORMAL', 0
UNION ALL SELECT 305, 1, 1, 'ROUND_TRIP', 'SH119', @span_start + INTERVAL 17 DAY, 'SH219', @span_start + INTERVAL 19 DAY, 1, 'ECO', 'NORMAL', 0
UNION ALL SELECT 306, 1, 1, 'ROUND_TRIP', 'SH109', @span_start + INTERVAL 21 DAY, 'SH209', @span_start + INTERVAL 23 DAY, 1, 'ECO', 'NORMAL', 0
UNION ALL SELECT 307, 1, 1, 'ROUND_TRIP', 'SH107', LEAST(@today + INTERVAL 8 DAY, @span_end), 'SH207', LEAST(@today + INTERVAL 8 DAY, @span_end) + INTERVAL 3 DAY, 1, 'ECO', 'NORMAL', 20
UNION ALL SELECT 308, 1, 1, 'ONE_WAY', 'SH101', LEAST(@today + INTERVAL 20 DAY, @span_end), NULL, NULL, 2, 'BUS', 'NORMAL', 20
UNION ALL SELECT 309, 1, 1, 'ONE_WAY', 'SH111', @span_start + INTERVAL 10 DAY, NULL, NULL, 1, 'ECO', 'CUSTOMER_CANCEL', 0
UNION ALL SELECT 310, 2, 2, 'ONE_WAY', 'SH113', LEAST(@today + INTERVAL 5 DAY, @span_end), NULL, NULL, 1, 'ECO', 'NORMAL', 0
UNION ALL SELECT 311, 2, 2, 'ONE_WAY', 'SH203', @span_start + INTERVAL 15 DAY, NULL, NULL, 1, 'ECO', 'NORMAL', 0;

-- Bookings for users 1037-1040 (they have no other bookings, so no
-- flight can repeat for them):
-- 312-315 on the flight V2 cancelled: cancelled and refunded below
INSERT INTO v3_plan (n, user_id, holder_pid, trip_type, out_no, out_date, ret_no, ret_date, pax, cabin, kind, discount)
SELECT 311 + k.k, 1036 + k.k, 1036 + k.k, 'ONE_WAY', c.flight_no, c.dep_date, NULL, NULL, 1 + MOD(k.k, 2), 'ECO', 'NORMAL', 0
FROM (SELECT flight_no, dep_date FROM flight WHERE status = 'CANCELLED' ORDER BY dep_date, flight_no LIMIT 1) c
CROSS JOIN (SELECT 1 AS k UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4) k;

-- 316-317 on a delayed flight: they get the delay email
INSERT INTO v3_plan (n, user_id, holder_pid, trip_type, out_no, out_date, ret_no, ret_date, pax, cabin, kind, discount)
SELECT 315 + k.k, 1036 + k.k, 1036 + k.k, 'ONE_WAY', d.flight_no, d.dep_date, NULL, NULL, k.k, 'ECO', 'NORMAL', 0
FROM (SELECT flight_no, dep_date FROM flight WHERE status = 'DELAYED' ORDER BY dep_date, flight_no LIMIT 1) d
CROSS JOIN (SELECT 1 AS k UNION ALL SELECT 2) k;

-- 318-321 on four flights whose check-in is open right now; the
-- even-numbered ones are already checked in
INSERT INTO v3_plan (n, user_id, holder_pid, trip_type, out_no, out_date, ret_no, ret_date, pax, cabin, kind, discount)
SELECT 317 + w.rn, 1036 + w.rn, 1036 + w.rn, 'ONE_WAY', w.flight_no, w.dep_date, NULL, NULL, 1 + MOD(w.rn, 2), 'ECO', 'NORMAL', 0
FROM (
    SELECT flight_no, dep_date, ROW_NUMBER() OVER (ORDER BY departure_time, flight_no) AS rn
    FROM flight
    WHERE status = 'SCHEDULED'
      AND departure_time BETWEEN @now_ct + INTERVAL 2 HOUR AND @now_ct + INTERVAL 22 HOUR
) w
WHERE w.rn <= 4;

-- A booking with a cancelled flight is cancelled and refunded
UPDATE v3_plan p
SET p.kind = 'FLIGHT_CANCELLED'
WHERE EXISTS (
    SELECT 1 FROM flight f
    WHERE f.status = 'CANCELLED'
      AND ((f.flight_no = p.out_no AND f.dep_date = p.out_date)
           OR (f.flight_no = p.ret_no AND f.dep_date = p.ret_date)));

-- Booked 3 to 42 days before the flight, during the day, and always in
-- the past
UPDATE v3_plan
SET created_at = LEAST(TIMESTAMP(out_date, '00:00:00') - INTERVAL (3 + MOD(n * 11, 40)) DAY
                       + INTERVAL (480 + MOD(n * 53, 720)) MINUTE,
                       @now_ct - INTERVAL (2 + MOD(n, 48)) HOUR),
    status = IF(kind = 'NORMAL', 'CONFIRMED', 'CANCELLED');

-- PNR: n turned into 6 characters of @chars. The multiplier (3^18) is
-- odd, so n * 387420489 mod 32^6 gives a different number for every n,
-- and it is large, so the codes do not all start with the same letters.
UPDATE v3_plan SET x = MOD(n * 387420489 + 777777, 1073741824);
UPDATE v3_plan
SET pnr = CONCAT(SUBSTRING(@chars, MOD(x DIV 33554432, 32) + 1, 1),
                 SUBSTRING(@chars, MOD(x DIV 1048576, 32) + 1, 1),
                 SUBSTRING(@chars, MOD(x DIV 32768, 32) + 1, 1),
                 SUBSTRING(@chars, MOD(x DIV 1024, 32) + 1, 1),
                 SUBSTRING(@chars, MOD(x DIV 32, 32) + 1, 1),
                 SUBSTRING(@chars, MOD(x, 32) + 1, 1));

-- ---------------------------------------------------------------------
-- Passengers of each booking: j = 0 is the account holder, the others
-- are new people (ids from 2000), except Jamie Lee on Alex's trip 303
-- ---------------------------------------------------------------------
CREATE TABLE v3_pax (
    n             INT     NOT NULL,
    j             INT     NOT NULL,
    passenger_id  BIGINT  NOT NULL,
    PRIMARY KEY (n, j)
);

INSERT INTO v3_pax (n, j, passenger_id)
WITH RECURSIVE seat_no AS (SELECT 0 AS j UNION ALL SELECT j + 1 FROM seat_no WHERE j < 3)
SELECT p.n, s.j,
       CASE WHEN s.j = 0 THEN p.holder_pid
            WHEN p.n = 303 THEN 2
            ELSE 2000 + p.n * 4 + s.j END
FROM v3_plan p
JOIN seat_no s ON s.j < p.pax;

-- Companions: often the holder's family name; children in the families
INSERT INTO passenger (passenger_id, first_name, last_name, date_of_birth, email, phone)
SELECT x.passenger_id,
       ELT(1 + MOD(x.n * 7 + x.j * 3, 30),
           'Olivia', 'Liam', 'Ava', 'Noah', 'Mia', 'Ethan', 'Zoe', 'Lucas', 'Lily', 'Mason',
           'Ella', 'Logan', 'Aria', 'Caleb', 'Nora', 'Owen', 'Ruby', 'Isaac', 'Leah', 'Gabriel',
           'Stella', 'Julian', 'Hazel', 'Adrian', 'Violet', 'Miles', 'Claire', 'Henry', 'Alice', 'Wyatt'),
       IF(MOD(x.n + x.j, 3) = 0,
          ELT(1 + MOD(x.n * 5 + x.j, 20),
              'Foster', 'Hayes', 'Bryant', 'Russell', 'Griffin', 'Diaz', 'Myers', 'Ford', 'Hamilton', 'Graham',
              'Sullivan', 'Wallace', 'Woods', 'Cole', 'West', 'Jordan', 'Owens', 'Reynolds', 'Fisher', 'Ellis'),
          h.last_name),
       IF(x.j >= 2 AND MOD(x.n, 25) = 0,
          DATE '2012-03-01' + INTERVAL MOD(x.n * 31 + x.j * 97, 2000) DAY,
          DATE '1958-01-01' + INTERVAL MOD(x.n * 397 + x.j * 1009, 16000) DAY),
       NULL,
       NULL
FROM v3_pax x
JOIN v3_plan p ON p.n = x.n
JOIN passenger h ON h.passenger_id = p.holder_pid
WHERE x.passenger_id >= 2000;

-- ---------------------------------------------------------------------
-- Tickets: one per passenger and flight, at the cabin fare
-- ---------------------------------------------------------------------
CREATE TABLE v3_ticket (
    ticket_no      VARCHAR(13)    NOT NULL,
    seq            INT            NOT NULL,
    n              INT            NOT NULL,
    pnr            CHAR(6)        NOT NULL,
    passenger_id   BIGINT         NOT NULL,
    flight_no      VARCHAR(8)     NOT NULL,
    dep_date       DATE           NOT NULL,
    cabin          VARCHAR(5)     NOT NULL,
    status         VARCHAR(20)    NOT NULL,
    check_in_time  DATETIME,
    price          DECIMAL(10,2)  NOT NULL,
    type_code      VARCHAR(10),
    row_no         INT,
    col_letter     CHAR(1),
    PRIMARY KEY (ticket_no)
);

INSERT INTO v3_ticket (ticket_no, seq, n, pnr, passenger_id, flight_no, dep_date, cabin, status, check_in_time, price)
WITH leg AS (
    SELECT n, out_no AS flight_no, out_date AS dep_date, 0 AS leg_no FROM v3_plan
    UNION ALL
    SELECT n, ret_no, ret_date, 1 FROM v3_plan WHERE ret_no IS NOT NULL
),
t AS (
    SELECT l.n, p.pnr, l.flight_no, l.dep_date, x.passenger_id, p.cabin, p.status AS res_status,
           f.departure_time, f.status AS flight_status, fare.fare,
           ROW_NUMBER() OVER (ORDER BY l.n, l.leg_no, x.j) AS seq
    FROM leg l
    JOIN v3_plan p ON p.n = l.n
    JOIN v3_pax x ON x.n = l.n
    JOIN flight f ON f.flight_no = l.flight_no AND f.dep_date = l.dep_date
    JOIN flight_cabin_fare fare ON fare.flight_no = l.flight_no AND fare.dep_date = l.dep_date
                               AND fare.cabin_code = p.cabin
)
SELECT CONCAT('204', LPAD(9000000000 + seq, 10, '0')), seq, n, pnr, passenger_id, flight_no, dep_date, cabin,
       CASE WHEN res_status = 'CANCELLED' THEN 'CANCELLED'
            WHEN departure_time <= @now_ct THEN 'BOARDED'
            WHEN MOD(n, 2) = 0
                 AND departure_time - INTERVAL 24 HOUR <= @now_ct
                 AND departure_time - INTERVAL 1 HOUR > @now_ct
                 AND flight_status IN ('SCHEDULED', 'DELAYED', 'BOARDING') THEN 'CHECKED_IN'
            ELSE 'ISSUED' END,
       CASE WHEN res_status = 'CANCELLED' THEN NULL
            WHEN departure_time <= @now_ct THEN departure_time - INTERVAL (2 + MOD(seq, 19)) HOUR
            WHEN MOD(n, 2) = 0
                 AND departure_time - INTERVAL 24 HOUR <= @now_ct
                 AND departure_time - INTERVAL 1 HOUR > @now_ct
                 AND flight_status IN ('SCHEDULED', 'DELAYED', 'BOARDING')
                 THEN GREATEST(departure_time - INTERVAL 24 HOUR, @now_ct - INTERVAL (10 + MOD(seq, 50)) MINUTE)
            ELSE NULL END,
       fare
FROM t;

-- ---------------------------------------------------------------------
-- Seats: the k-th active ticket of a flight and cabin gets the k-th
-- free seat of that cabin, in a scattered order. Seats already taken
-- (bookings made through the app before this ran) are skipped.
-- Cancelled tickets get no seat.
-- ---------------------------------------------------------------------
CREATE TABLE v3_rank (
    ticket_no  VARCHAR(13)  NOT NULL,
    rk         INT          NOT NULL,
    PRIMARY KEY (ticket_no)
);

INSERT INTO v3_rank (ticket_no, rk)
SELECT ticket_no, ROW_NUMBER() OVER (PARTITION BY flight_no, dep_date, cabin ORDER BY seq)
FROM v3_ticket
WHERE status <> 'CANCELLED';

CREATE TABLE v3_free (
    flight_no   VARCHAR(8)   NOT NULL,
    dep_date    DATE         NOT NULL,
    cabin_code  VARCHAR(5)   NOT NULL,
    rk          INT          NOT NULL,
    type_code   VARCHAR(10)  NOT NULL,
    row_no      INT          NOT NULL,
    col_letter  CHAR(1)      NOT NULL,
    PRIMARY KEY (flight_no, dep_date, cabin_code, rk)
);

INSERT INTO v3_free (flight_no, dep_date, cabin_code, rk, type_code, row_no, col_letter)
SELECT f.flight_no, f.dep_date, s.cabin_code,
       ROW_NUMBER() OVER (PARTITION BY f.flight_no, f.dep_date, s.cabin_code
                          ORDER BY MOD(s.row_no * 7 + ASCII(s.col_letter), 11), s.row_no, s.col_letter),
       s.type_code, s.row_no, s.col_letter
FROM (SELECT DISTINCT flight_no, dep_date FROM v3_ticket WHERE status <> 'CANCELLED') f
JOIN flight fl ON fl.flight_no = f.flight_no AND fl.dep_date = f.dep_date
JOIN aircraft a ON a.reg_no = fl.reg_no
JOIN seat s ON s.type_code = a.type_code
WHERE NOT EXISTS (
    SELECT 1 FROM ticket t
    WHERE t.flight_no = f.flight_no AND t.dep_date = f.dep_date
      AND t.seat_row_no = s.row_no AND t.seat_col_letter = s.col_letter);

UPDATE v3_ticket t
JOIN v3_rank r ON r.ticket_no = t.ticket_no
JOIN v3_free s ON s.flight_no = t.flight_no AND s.dep_date = t.dep_date
              AND s.cabin_code = t.cabin AND s.rk = r.rk
SET t.type_code = s.type_code,
    t.row_no = s.row_no,
    t.col_letter = s.col_letter;

-- ---------------------------------------------------------------------
-- Checks: each INSERT writes NULL into a NOT NULL column when its rule
-- is broken, so the migration stops with "Column 'ok' cannot be null"
-- instead of leaving wrong data. The rule_name of the failed row says
-- which rule.
-- ---------------------------------------------------------------------
CREATE TABLE v3_check (
    rule_name  VARCHAR(100)  NOT NULL,
    ok         TINYINT       NOT NULL
);

INSERT INTO v3_check (rule_name, ok)
SELECT 'every booking has all its tickets',
       IF(SUM(pax * IF(ret_no IS NULL, 1, 2)) = (SELECT COUNT(*) FROM v3_ticket), 1, NULL)
FROM v3_plan;

INSERT INTO v3_check (rule_name, ok)
SELECT 'every active ticket has a seat', IF(COUNT(*) = 0, 1, NULL)
FROM v3_ticket
WHERE status <> 'CANCELLED' AND row_no IS NULL;

INSERT INTO v3_check (rule_name, ok)
SELECT 'no passenger twice on one flight', IF(COUNT(*) = 0, 1, NULL)
FROM (
    SELECT passenger_id, flight_no, dep_date
    FROM v3_ticket
    WHERE status <> 'CANCELLED'
    GROUP BY passenger_id, flight_no, dep_date
    HAVING COUNT(*) > 1
) d;

-- =====================================================================
-- The real rows
-- =====================================================================
INSERT INTO reservation (pnr, created_at, status, trip_type, user_id)
SELECT pnr, created_at, status, trip_type, user_id FROM v3_plan;

INSERT INTO reservation_flight (pnr, flight_no, dep_date)
SELECT pnr, out_no, out_date FROM v3_plan
UNION ALL
SELECT pnr, ret_no, ret_date FROM v3_plan WHERE ret_no IS NOT NULL;

INSERT INTO passenger_reservation (pnr, passenger_id)
SELECT p.pnr, x.passenger_id
FROM v3_pax x
JOIN v3_plan p ON p.n = x.n;

INSERT INTO ticket (ticket_no, price_paid, check_in_time, status, pnr, passenger_id, flight_no, dep_date,
                    seat_type_code, seat_row_no, seat_col_letter)
SELECT ticket_no, price, check_in_time, status, pnr, passenger_id, flight_no, dep_date,
       type_code, row_no, col_letter
FROM v3_ticket;

-- Extras, bought at booking (they stay on cancelled tickets: they were
-- paid and refunded with the booking). Alex's upcoming trips have the
-- Gold discount; trip 307 has a meal and an extra bag.
INSERT INTO ticket_extra_service (ticket_no, service_code, quantity, price_paid)
SELECT e.ticket_no, e.service_code, e.qty, ROUND(s.unit_price * e.qty * (100 - e.discount) / 100, 2)
FROM (
    SELECT t.ticket_no, c.code AS service_code, p.discount,
           CASE c.code
               WHEN 'MEAL' THEN IF(MOD(t.seq, 4) = 0 OR t.n = 307, 1, 0)
               WHEN 'WIFI' THEN IF(MOD(t.seq, 5) = 0, 1, 0)
               WHEN 'PRIORITY' THEN IF(MOD(t.seq, 9) = 0, 1, 0)
               WHEN 'XBAG' THEN IF(t.n = 307, 1, IF(MOD(t.seq, 6) = 0, IF(MOD(t.seq, 12) = 0, 2, 1), 0))
           END AS qty
    FROM v3_ticket t
    JOIN v3_plan p ON p.n = t.n
    CROSS JOIN (SELECT 'MEAL' AS code UNION ALL SELECT 'WIFI' UNION ALL SELECT 'PRIORITY' UNION ALL SELECT 'XBAG') c
) e
JOIN extra_service s ON s.service_code = e.service_code
WHERE e.qty > 0;

-- Bags on checked-in and boarded tickets: every third ticket has none,
-- the others the free bag, plus one per extra bag bought. 7.0-22.9 kg.
-- Tag: "SH" + 8 characters of @chars from (seq * 4 + k), unique the
-- same way as the PNR (3^31 is odd, 32^8 = 2^40).
INSERT INTO baggage (tag_no, bag_type, weight_kg, ticket_no)
SELECT CONCAT('SH',
              SUBSTRING(@chars, MOD(b.y DIV 34359738368, 32) + 1, 1),
              SUBSTRING(@chars, MOD(b.y DIV 1073741824, 32) + 1, 1),
              SUBSTRING(@chars, MOD(b.y DIV 33554432, 32) + 1, 1),
              SUBSTRING(@chars, MOD(b.y DIV 1048576, 32) + 1, 1),
              SUBSTRING(@chars, MOD(b.y DIV 32768, 32) + 1, 1),
              SUBSTRING(@chars, MOD(b.y DIV 1024, 32) + 1, 1),
              SUBSTRING(@chars, MOD(b.y DIV 32, 32) + 1, 1),
              SUBSTRING(@chars, MOD(b.y, 32) + 1, 1)),
       ELT(1 + MOD(b.seq * 3 + b.k, 6), 'SUITCASE', 'SUITCASE', 'DUFFEL_BAG', 'SUITCASE', 'SPORTS_EQUIPMENT', 'OTHER'),
       ROUND(7 + MOD(b.seq * 37 + b.k * 11, 160) / 10, 2),
       b.ticket_no
FROM (
    SELECT t.ticket_no, t.seq, k.k, MOD((t.seq * 4 + k.k) * 617673396283947 + 4242, 1099511627776) AS y
    FROM v3_ticket t
    LEFT JOIN ticket_extra_service xb ON xb.ticket_no = t.ticket_no AND xb.service_code = 'XBAG'
    JOIN (SELECT 1 AS k UNION ALL SELECT 2 UNION ALL SELECT 3) k
      ON k.k <= IF(MOD(t.seq, 3) = 0, 0, 1) + COALESCE(xb.quantity, 0)
    WHERE t.status IN ('CHECKED_IN', 'BOARDED')
) b;

-- ---------------------------------------------------------------------
-- Payments: the server's amount, tickets + extras. Every 9th paid
-- booking failed once before it went through; half of the expired
-- holds had one failed attempt. Cancelled paid bookings are REFUNDED.
-- ---------------------------------------------------------------------
CREATE TABLE v3_amount (
    n       INT            NOT NULL,
    amount  DECIMAL(10,2)  NOT NULL,
    PRIMARY KEY (n)
);

INSERT INTO v3_amount (n, amount)
SELECT p.n,
       (SELECT SUM(t.price) FROM v3_ticket t WHERE t.n = p.n)
       + COALESCE((SELECT SUM(e.price_paid) FROM ticket_extra_service e
                   JOIN v3_ticket t ON t.ticket_no = e.ticket_no WHERE t.n = p.n), 0)
FROM v3_plan p;

-- Failed attempts first, so they come first in the payment list
INSERT INTO payment (amount, method, status, paid_at, pnr)
SELECT a.amount, 'CARD', 'FAILED', p.created_at + INTERVAL 2 MINUTE, p.pnr
FROM v3_plan p
JOIN v3_amount a ON a.n = p.n
WHERE (p.kind <> 'HOLD_EXPIRED' AND MOD(p.n, 9) = 0)
   OR (p.kind = 'HOLD_EXPIRED' AND MOD(p.n, 2) = 0)
ORDER BY p.n;

INSERT INTO payment (amount, method, status, paid_at, pnr)
SELECT a.amount, 'CARD', IF(p.kind = 'NORMAL', 'SUCCEEDED', 'REFUNDED'), p.created_at + INTERVAL 4 MINUTE, p.pnr
FROM v3_plan p
JOIN v3_amount a ON a.n = p.n
WHERE p.kind <> 'HOLD_EXPIRED'
ORDER BY p.n;

-- ---------------------------------------------------------------------
-- Emails, as the app would have sent them (all delivered)
-- ---------------------------------------------------------------------
INSERT INTO email_notification (email_type, delivery_status, sent_at, recipient_email, pnr)
SELECT e.email_type, 'SENT', e.sent_at, u.email, e.pnr
FROM (
    SELECT p.n, 1 AS ord, 'BOOKING_CONFIRMED' AS email_type, p.created_at + INTERVAL 5 MINUTE AS sent_at, p.pnr, p.user_id
    FROM v3_plan p WHERE p.kind <> 'HOLD_EXPIRED'
    UNION ALL
    SELECT p.n, 2, 'BOOKING_CANCELLED', LEAST(p.created_at + INTERVAL 1 DAY, @now_ct - INTERVAL 1 HOUR), p.pnr, p.user_id
    FROM v3_plan p WHERE p.kind = 'CUSTOMER_CANCEL'
    UNION ALL
    SELECT p.n, 2, 'FLIGHT_CANCELLED', @now_ct - INTERVAL 1 HOUR, p.pnr, p.user_id
    FROM v3_plan p WHERE p.kind = 'FLIGHT_CANCELLED'
    UNION ALL
    SELECT p.n, 2, 'FLIGHT_DELAYED', @now_ct - INTERVAL 30 MINUTE, p.pnr, p.user_id
    FROM v3_plan p
    WHERE p.status = 'CONFIRMED'
      AND EXISTS (SELECT 1 FROM flight f
                  WHERE f.status = 'DELAYED'
                    AND ((f.flight_no = p.out_no AND f.dep_date = p.out_date)
                         OR (f.flight_no = p.ret_no AND f.dep_date = p.ret_date)))
) e
JOIN user_account u ON u.user_id = e.user_id
ORDER BY e.sent_at, e.n, e.ord;

-- =====================================================================
-- Loyalty: Alex and every third customer (1002, 1005, ... 1038) are
-- members. Miles = distance of their own BOARDED tickets in their own
-- bookings; the tier follows from the miles (5,000 / 15,000 / 30,000).
-- =====================================================================
INSERT INTO loyalty_account (user_id, member_no, holder_name, tier, miles_balance)
SELECT m.user_id,
       CONCAT('FF', LPAD(10000000 + m.user_id * 7, 8, '0')),
       CONCAT(ps.first_name, ' ', ps.last_name),
       CASE WHEN m.miles >= 30000 THEN 'PLATINUM'
            WHEN m.miles >= 15000 THEN 'GOLD'
            WHEN m.miles >= 5000 THEN 'SILVER'
            ELSE 'BASIC' END,
       m.miles
FROM (
    SELECT u.user_id, u.passenger_id, COALESCE(SUM(r.distance_miles), 0) AS miles
    FROM user_account u
    LEFT JOIN reservation res ON res.user_id = u.user_id
    LEFT JOIN ticket t ON t.pnr = res.pnr AND t.passenger_id = u.passenger_id AND t.status = 'BOARDED'
    LEFT JOIN route r ON r.flight_no = t.flight_no
    WHERE u.user_id = 1 OR (u.user_id BETWEEN 1001 AND 1040 AND MOD(u.user_id, 3) = 0)
    GROUP BY u.user_id, u.passenger_id
) m
JOIN passenger ps ON ps.passenger_id = m.passenger_id;

-- ---------------------------------------------------------------------
-- Clean up the work tables
-- ---------------------------------------------------------------------
DROP TABLE v3_check;
DROP TABLE v3_amount;
DROP TABLE v3_free;
DROP TABLE v3_rank;
DROP TABLE v3_ticket;
DROP TABLE v3_pax;
DROP TABLE v3_plan;
