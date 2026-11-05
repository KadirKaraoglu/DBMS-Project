-- =====================================================================
-- Airline Reservation System - V1: tablo şeması (ERD'den birebir)
-- Konum: src/main/resources/db/migration/V1__create_tables.sql
-- NOT: Bu dosya bir kez çalıştıktan sonra DEĞİŞTİRİLMEZ.
--      Değişiklik gerekirse yeni dosya açılır: V2__..., V3__...
-- =====================================================================

-- ---------------------------------------------------------------------
-- Havaalanı ve rotalar
-- ---------------------------------------------------------------------
CREATE TABLE airport (
    airport_code  CHAR(3)       NOT NULL,
    name          VARCHAR(100)  NOT NULL,
    city          VARCHAR(100)  NOT NULL,
    country       VARCHAR(100)  NOT NULL,
    PRIMARY KEY (airport_code)
);

-- Departs from / Arrives at: her rota bir kalkış ve bir varış havaalanına bağlı
CREATE TABLE route (
    flight_no          VARCHAR(8)  NOT NULL,
    distance_miles     INT         NOT NULL,
    departure_airport  CHAR(3)     NOT NULL,
    arrival_airport    CHAR(3)     NOT NULL,
    PRIMARY KEY (flight_no),
    CONSTRAINT fk_route_departure FOREIGN KEY (departure_airport) REFERENCES airport (airport_code),
    CONSTRAINT fk_route_arrival   FOREIGN KEY (arrival_airport)   REFERENCES airport (airport_code),
    CONSTRAINT chk_route_distance CHECK (distance_miles > 0),
    CONSTRAINT chk_route_airports CHECK (departure_airport <> arrival_airport)
);

-- ---------------------------------------------------------------------
-- Uçak tipleri, uçaklar, kabin sınıfları, koltuklar
-- ---------------------------------------------------------------------
CREATE TABLE aircraft_type (
    type_code     VARCHAR(10)  NOT NULL,
    model         VARCHAR(50)  NOT NULL,
    manufacturer  VARCHAR(50)  NOT NULL,
    PRIMARY KEY (type_code)
);

-- Of type: her uçak bir tipe ait
CREATE TABLE aircraft (
    reg_no             VARCHAR(10)  NOT NULL,
    in_service_since   DATE         NOT NULL,
    type_code          VARCHAR(10)  NOT NULL,
    PRIMARY KEY (reg_no),
    CONSTRAINT fk_aircraft_type FOREIGN KEY (type_code) REFERENCES aircraft_type (type_code)
);

CREATE TABLE cabin_class (
    cabin_code  VARCHAR(5)   NOT NULL,
    name        VARCHAR(30)  NOT NULL,
    PRIMARY KEY (cabin_code)
);

-- Seat: AircraftType'ın weak entity'si (Seat of) -> PK (type_code, row_no, col_letter)
-- In cabin: her koltuk bir kabin sınıfında
CREATE TABLE seat (
    type_code   VARCHAR(10)  NOT NULL,
    row_no      INT          NOT NULL,
    col_letter  CHAR(1)      NOT NULL,
    cabin_code  VARCHAR(5)   NOT NULL,
    PRIMARY KEY (type_code, row_no, col_letter),
    CONSTRAINT fk_seat_type  FOREIGN KEY (type_code)  REFERENCES aircraft_type (type_code) ON DELETE CASCADE,
    CONSTRAINT fk_seat_cabin FOREIGN KEY (cabin_code) REFERENCES cabin_class (cabin_code),
    CONSTRAINT chk_seat_row  CHECK (row_no > 0)
);

-- ---------------------------------------------------------------------
-- Uçuşlar
-- ---------------------------------------------------------------------
-- Flight: Route'un weak entity'si (Instance of) -> PK (flight_no, dep_date)
-- Operated by: her uçuşu bir uçak yapar
CREATE TABLE flight (
    flight_no       VARCHAR(8)   NOT NULL,
    dep_date        DATE         NOT NULL,
    departure_time  DATETIME     NOT NULL,
    arrival_time    DATETIME     NOT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'SCHEDULED',
    reg_no          VARCHAR(10)  NOT NULL,
    PRIMARY KEY (flight_no, dep_date),
    CONSTRAINT fk_flight_route    FOREIGN KEY (flight_no) REFERENCES route (flight_no) ON DELETE CASCADE,
    CONSTRAINT fk_flight_aircraft FOREIGN KEY (reg_no)    REFERENCES aircraft (reg_no),
    CONSTRAINT chk_flight_times   CHECK (arrival_time > departure_time),
    CONSTRAINT chk_flight_status  CHECK (status IN ('SCHEDULED', 'BOARDING', 'DELAYED', 'DEPARTED', 'ARRIVED', 'CANCELLED'))
);

-- Offers (M:N, attribute: fare): bir uçuş hangi kabin sınıfını hangi fiyata satıyor
CREATE TABLE flight_cabin_fare (
    flight_no   VARCHAR(8)     NOT NULL,
    dep_date    DATE           NOT NULL,
    cabin_code  VARCHAR(5)     NOT NULL,
    fare        DECIMAL(10,2)  NOT NULL,
    PRIMARY KEY (flight_no, dep_date, cabin_code),
    CONSTRAINT fk_fare_flight FOREIGN KEY (flight_no, dep_date) REFERENCES flight (flight_no, dep_date) ON DELETE CASCADE,
    CONSTRAINT fk_fare_cabin  FOREIGN KEY (cabin_code)          REFERENCES cabin_class (cabin_code),
    CONSTRAINT chk_fare       CHECK (fare >= 0)
);

-- ---------------------------------------------------------------------
-- Personel (ISA: CrewMember -> Pilot / CabinCrew)
-- ---------------------------------------------------------------------
CREATE TABLE crew_member (
    employee_id  BIGINT       NOT NULL AUTO_INCREMENT,
    first_name   VARCHAR(50)  NOT NULL,
    last_name    VARCHAR(50)  NOT NULL,
    PRIMARY KEY (employee_id)
);

-- ERD'deki "rank" attribute'u: rank MySQL 8'de ayrılmış kelime olduğu için kolon adı pilot_rank
CREATE TABLE pilot (
    employee_id  BIGINT       NOT NULL,
    license_no   VARCHAR(30)  NOT NULL,
    pilot_rank   VARCHAR(30)  NOT NULL,
    PRIMARY KEY (employee_id),
    UNIQUE KEY uk_pilot_license (license_no),
    CONSTRAINT fk_pilot_crew FOREIGN KEY (employee_id) REFERENCES crew_member (employee_id) ON DELETE CASCADE
);

CREATE TABLE cabin_crew (
    employee_id  BIGINT       NOT NULL,
    position     VARCHAR(30)  NOT NULL,
    PRIMARY KEY (employee_id),
    CONSTRAINT fk_cabincrew_crew FOREIGN KEY (employee_id) REFERENCES crew_member (employee_id) ON DELETE CASCADE
);

-- Qualified for (M:N): pilot hangi uçak tiplerini uçurabilir
CREATE TABLE pilot_qualification (
    employee_id  BIGINT       NOT NULL,
    type_code    VARCHAR(10)  NOT NULL,
    PRIMARY KEY (employee_id, type_code),
    CONSTRAINT fk_qual_pilot FOREIGN KEY (employee_id) REFERENCES pilot (employee_id) ON DELETE CASCADE,
    CONSTRAINT fk_qual_type  FOREIGN KEY (type_code)   REFERENCES aircraft_type (type_code) ON DELETE CASCADE
);

-- Assigned to (M:N, attribute: dutyRole)
CREATE TABLE flight_crew_assignment (
    flight_no    VARCHAR(8)   NOT NULL,
    dep_date     DATE         NOT NULL,
    employee_id  BIGINT       NOT NULL,
    duty_role    VARCHAR(30)  NOT NULL,
    PRIMARY KEY (flight_no, dep_date, employee_id),
    CONSTRAINT fk_assign_flight FOREIGN KEY (flight_no, dep_date) REFERENCES flight (flight_no, dep_date) ON DELETE CASCADE,
    CONSTRAINT fk_assign_crew   FOREIGN KEY (employee_id)         REFERENCES crew_member (employee_id) ON DELETE CASCADE
);

-- ---------------------------------------------------------------------
-- Yolcular ve kullanıcı hesapları (ISA: UserAccount -> LoyaltyAccount)
-- ---------------------------------------------------------------------
CREATE TABLE passenger (
    passenger_id   BIGINT        NOT NULL AUTO_INCREMENT,
    first_name     VARCHAR(50)   NOT NULL,
    last_name      VARCHAR(50)   NOT NULL,
    date_of_birth  DATE          NOT NULL,
    email          VARCHAR(255),
    phone          VARCHAR(20),
    PRIMARY KEY (passenger_id)
);

-- Has account (1:1): bir hesap en fazla bir yolcu kaydına bağlı
-- password_hash NULL olabilir: Google ile kayıt olan kullanıcıların şifresi yok
CREATE TABLE user_account (
    user_id        BIGINT        NOT NULL AUTO_INCREMENT,
    email          VARCHAR(255)  NOT NULL,
    password_hash  VARCHAR(255),
    role           VARCHAR(20)   NOT NULL DEFAULT 'CUSTOMER',
    passenger_id   BIGINT,
    PRIMARY KEY (user_id),
    UNIQUE KEY uk_user_email (email),
    UNIQUE KEY uk_user_passenger (passenger_id),
    CONSTRAINT fk_user_passenger FOREIGN KEY (passenger_id) REFERENCES passenger (passenger_id) ON DELETE SET NULL,
    CONSTRAINT chk_user_role     CHECK (role IN ('CUSTOMER', 'ADMIN'))
);

CREATE TABLE loyalty_account (
    user_id        BIGINT        NOT NULL,
    member_no      VARCHAR(20)   NOT NULL,
    holder_name    VARCHAR(100)  NOT NULL,
    tier           VARCHAR(20)   NOT NULL DEFAULT 'BASIC',
    miles_balance  INT           NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id),
    UNIQUE KEY uk_loyalty_member (member_no),
    CONSTRAINT fk_loyalty_user FOREIGN KEY (user_id) REFERENCES user_account (user_id) ON DELETE CASCADE,
    CONSTRAINT chk_loyalty_miles CHECK (miles_balance >= 0),
    CONSTRAINT chk_loyalty_tier  CHECK (tier IN ('BASIC', 'SILVER', 'GOLD', 'PLATINUM'))
);

-- ---------------------------------------------------------------------
-- Rezervasyonlar
-- ---------------------------------------------------------------------
-- Made by: her rezervasyonu bir kullanıcı hesabı yapar
CREATE TABLE reservation (
    pnr         CHAR(6)      NOT NULL,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status      VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    trip_type   VARCHAR(20)  NOT NULL,
    user_id     BIGINT       NOT NULL,
    PRIMARY KEY (pnr),
    CONSTRAINT fk_reservation_user FOREIGN KEY (user_id) REFERENCES user_account (user_id),
    CONSTRAINT chk_reservation_status CHECK (status IN ('PENDING', 'CONFIRMED', 'CANCELLED')),
    CONSTRAINT chk_reservation_trip   CHECK (trip_type IN ('ONE_WAY', 'ROUND_TRIP', 'MULTI_CITY'))
);

-- Includes (M:N): bir rezervasyon birden fazla uçuş içerebilir (gidiş-dönüş vb.)
CREATE TABLE reservation_flight (
    pnr        CHAR(6)     NOT NULL,
    flight_no  VARCHAR(8)  NOT NULL,
    dep_date   DATE        NOT NULL,
    PRIMARY KEY (pnr, flight_no, dep_date),
    CONSTRAINT fk_resflight_reservation FOREIGN KEY (pnr)                 REFERENCES reservation (pnr) ON DELETE CASCADE,
    CONSTRAINT fk_resflight_flight      FOREIGN KEY (flight_no, dep_date) REFERENCES flight (flight_no, dep_date)
);

-- PassengerReservation: weak entity (Part of -> Reservation, Refers to -> Passenger)
-- PK (pnr, passenger_id). "≤ 9 yolcu" kuralı servis katmanında kontrol edilir.
CREATE TABLE passenger_reservation (
    pnr           CHAR(6)  NOT NULL,
    passenger_id  BIGINT   NOT NULL,
    PRIMARY KEY (pnr, passenger_id),
    CONSTRAINT fk_paxres_reservation FOREIGN KEY (pnr)          REFERENCES reservation (pnr) ON DELETE CASCADE,
    CONSTRAINT fk_paxres_passenger   FOREIGN KEY (passenger_id) REFERENCES passenger (passenger_id)
);

-- ---------------------------------------------------------------------
-- Biletler
-- ---------------------------------------------------------------------
-- Issued for: bilet bir PassengerReservation için kesilir
-- Sits in (Ticket - Flight - Seat): bilet bir uçuşta bir koltuğa ait
--   * Uçuş, rezervasyonun içerdiği uçuşlardan biri olmak zorunda (fk_ticket_resflight)
--   * Koltuk check-in'de seçilebileceği için NULL olabilir
--   * Aynı uçuşta aynı koltuğa iki bilet olamaz (uk_ticket_seat)
CREATE TABLE ticket (
    ticket_no       VARCHAR(13)    NOT NULL,
    price_paid      DECIMAL(10,2)  NOT NULL,
    check_in_time   DATETIME,
    status          VARCHAR(20)    NOT NULL DEFAULT 'ISSUED',
    pnr             CHAR(6)        NOT NULL,
    passenger_id    BIGINT         NOT NULL,
    flight_no       VARCHAR(8)     NOT NULL,
    dep_date        DATE           NOT NULL,
    seat_type_code  VARCHAR(10),
    seat_row_no     INT,
    seat_col_letter CHAR(1),
    PRIMARY KEY (ticket_no),
    UNIQUE KEY uk_ticket_seat (flight_no, dep_date, seat_row_no, seat_col_letter),
    CONSTRAINT fk_ticket_paxres    FOREIGN KEY (pnr, passenger_id)           REFERENCES passenger_reservation (pnr, passenger_id),
    CONSTRAINT fk_ticket_resflight FOREIGN KEY (pnr, flight_no, dep_date)    REFERENCES reservation_flight (pnr, flight_no, dep_date),
    CONSTRAINT fk_ticket_seat      FOREIGN KEY (seat_type_code, seat_row_no, seat_col_letter)
                                   REFERENCES seat (type_code, row_no, col_letter),
    CONSTRAINT chk_ticket_price    CHECK (price_paid >= 0),
    CONSTRAINT chk_ticket_status   CHECK (status IN ('ISSUED', 'CHECKED_IN', 'BOARDED', 'CANCELLED'))
);

CREATE TABLE extra_service (
    service_code  VARCHAR(10)    NOT NULL,
    name          VARCHAR(100)   NOT NULL,
    unit_price    DECIMAL(10,2)  NOT NULL,
    PRIMARY KEY (service_code),
    CONSTRAINT chk_service_price CHECK (unit_price >= 0)
);

-- Adds (M:N, attributes: quantity, pricePaid)
CREATE TABLE ticket_extra_service (
    ticket_no     VARCHAR(13)    NOT NULL,
    service_code  VARCHAR(10)    NOT NULL,
    quantity      INT            NOT NULL DEFAULT 1,
    price_paid    DECIMAL(10,2)  NOT NULL,
    PRIMARY KEY (ticket_no, service_code),
    CONSTRAINT fk_tes_ticket  FOREIGN KEY (ticket_no)    REFERENCES ticket (ticket_no) ON DELETE CASCADE,
    CONSTRAINT fk_tes_service FOREIGN KEY (service_code) REFERENCES extra_service (service_code),
    CONSTRAINT chk_tes_qty    CHECK (quantity > 0),
    CONSTRAINT chk_tes_price  CHECK (price_paid >= 0)
);

-- Checked on: her bagaj bir bilete bağlı
CREATE TABLE baggage (
    tag_no     VARCHAR(10)   NOT NULL,
    bag_type   VARCHAR(20)   NOT NULL,
    weight_kg  DECIMAL(5,2)  NOT NULL,
    ticket_no  VARCHAR(13)   NOT NULL,
    PRIMARY KEY (tag_no),
    CONSTRAINT fk_baggage_ticket FOREIGN KEY (ticket_no) REFERENCES ticket (ticket_no) ON DELETE CASCADE,
    CONSTRAINT chk_baggage_weight CHECK (weight_kg > 0)
);

-- ---------------------------------------------------------------------
-- Ödeme ve e-posta bildirimleri
-- ---------------------------------------------------------------------
-- Pays for: bir rezervasyonun birden fazla ödeme denemesi olabilir
CREATE TABLE payment (
    payment_id  BIGINT         NOT NULL AUTO_INCREMENT,
    amount      DECIMAL(10,2)  NOT NULL,
    method      VARCHAR(20)    NOT NULL,
    status      VARCHAR(20)    NOT NULL DEFAULT 'PENDING',
    paid_at     DATETIME,
    pnr         CHAR(6)        NOT NULL,
    PRIMARY KEY (payment_id),
    CONSTRAINT fk_payment_reservation FOREIGN KEY (pnr) REFERENCES reservation (pnr),
    CONSTRAINT chk_payment_amount CHECK (amount > 0),
    CONSTRAINT chk_payment_status CHECK (status IN ('PENDING', 'SUCCEEDED', 'FAILED', 'REFUNDED'))
);

-- Sent for: rezervasyonla ilgili gönderilen e-postalar
CREATE TABLE email_notification (
    notification_id  BIGINT        NOT NULL AUTO_INCREMENT,
    email_type       VARCHAR(30)   NOT NULL,
    delivery_status  VARCHAR(20)   NOT NULL DEFAULT 'QUEUED',
    sent_at          DATETIME,
    recipient_email  VARCHAR(255)  NOT NULL,
    pnr              CHAR(6)       NOT NULL,
    PRIMARY KEY (notification_id),
    CONSTRAINT fk_email_reservation FOREIGN KEY (pnr) REFERENCES reservation (pnr) ON DELETE CASCADE,
    CONSTRAINT chk_email_status CHECK (delivery_status IN ('QUEUED', 'SENT', 'FAILED'))
);
