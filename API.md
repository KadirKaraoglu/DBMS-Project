# API contract

The contract between the frontend and the backend. The backend implements exactly this; if an endpoint has to change, `API.md` changes in the same commit. Swagger (`http://localhost:8080/swagger-ui.html`) shows the same endpoints once they exist.

**Status:** each endpoint is marked **planned** or **ready**. Only build pages against **ready** endpoints.

## Conventions

- Base URL: `http://localhost:8080/api`. JSON in and out, field names in `camelCase`.
- **Auth:** send `Authorization: Bearer <token>`. Endpoints are marked **public**, **customer** (any signed-in user) or **admin**. A customer only ever sees their own data.
- **Dates** are `"2026-11-20"`. **Date-times** are Central Time without an offset, `"2026-11-20T06:15:00"` (seconds may be left out when they are zero: `"2026-11-20T06:15"`); show them as they are, with "CT". Never convert them to the browser's time zone.
- **Money** is a number in USD with two decimals: `119.00`.
- **Enums** are upper-case strings: `"CONFIRMED"`, `"ECO"`.
- **Flights** are identified by flight number and departure date: `/flights/SH101/2026-11-20`. `flightNo` is stored as `SH101`; show it as `SH 101`.
- Lists are plain arrays, never paged.
- **Names** (passenger and crew `firstName`, `lastName`) accept letters, spaces, periods, hyphens and apostrophes only; **phone** accepts digits, spaces and `+ ( ) - .`. Anything else answers `400 VALIDATION_FAILED` on that field. The frontend still escapes every API value before inserting it as HTML.

## Errors

Every error has the same shape:

```json
{
  "status": 409,
  "code": "SEAT_TAKEN",
  "message": "Seat 14C on SH 101 was just taken. Please pick another one.",
  "fieldErrors": []
}
```

`message` is written for the user and can be shown as it is. `fieldErrors` is filled only for `VALIDATION_FAILED`:

```json
{
  "status": 400,
  "code": "VALIDATION_FAILED",
  "message": "Some fields are not valid.",
  "fieldErrors": [
    { "field": "password", "message": "Use at least 8 characters with a letter and a digit." }
  ]
}
```

| HTTP | `code` | When |
|---|---|---|
| 400 | `VALIDATION_FAILED` | A field is missing or wrong |
| 401 | `UNAUTHORIZED` | No token, expired token, bad token, wrong email or password. The frontend clears the token and goes to the login page. |
| 403 | `FORBIDDEN` | Signed in but not allowed (customer on an admin path) |
| 404 | `NOT_FOUND` | No such record, or it belongs to someone else |
| 409 | see each endpoint | A business rule stopped the request |
| 423 | `ACCOUNT_LOCKED` | 5 wrong passwords; `message` says when to try again |

## Endpoint index

| Method and path | Access | Status |
|---|---|---|
| `POST /auth/register` | public | ready |
| `POST /auth/login` | public | ready |
| `POST /auth/google` | public | ready |
| `GET /me` | customer | ready |
| `PUT /me/passenger` | customer | ready |
| `PUT /me/password` | customer | ready |
| `GET /me/passengers` | customer | ready |
| `POST /me/loyalty` | customer | ready |
| `GET /me/loyalty/flights` | customer | ready |
| `GET /airports` | public | ready |
| `GET /cabin-classes` | public | ready |
| `GET /extra-services` | public | ready |
| `GET /routes/popular` | public | ready |
| `GET /flights/search` | public | ready |
| `GET /flights/{flightNo}/{depDate}/seats` | customer | ready |
| `POST /reservations` | customer | ready |
| `GET /reservations` | customer | ready |
| `GET /reservations/{pnr}` | customer | ready |
| `POST /reservations/{pnr}/payments` | customer | ready |
| `POST /reservations/{pnr}/cancel` | customer | ready |
| `POST /tickets/{ticketNo}/check-in` | customer | ready |
| `PUT /tickets/{ticketNo}/seat` | customer | ready |
| `POST /tickets/{ticketNo}/bags` | customer | ready |
| `DELETE /tickets/{ticketNo}/bags/{tagNo}` | customer | ready |
| `GET /admin/dashboard` | admin | ready |
| `GET, POST /admin/airports`, `PUT, DELETE /admin/airports/{code}` | admin | ready |
| `GET, POST /admin/routes`, `PUT, DELETE /admin/routes/{flightNo}` | admin | ready |
| `GET /admin/aircraft-types` | admin | ready |
| `GET, POST /admin/aircraft`, `PUT, DELETE /admin/aircraft/{regNo}` | admin | ready |
| `GET, POST /admin/flights` | admin | ready |
| `GET, PUT /admin/flights/{flightNo}/{depDate}` | admin | ready |
| `POST /admin/flights/{flightNo}/{depDate}/status` | admin | ready |
| `GET /admin/flights/{flightNo}/{depDate}/available-crew` | admin | ready |
| `POST /admin/flights/{flightNo}/{depDate}/crew`, `DELETE .../crew/{employeeId}` | admin | ready |
| `GET, POST /admin/crew`, `PUT, DELETE /admin/crew/{employeeId}` | admin | ready |
| `GET, POST /admin/extra-services`, `PUT, DELETE /admin/extra-services/{code}` | admin | ready |
| `GET /admin/reservations` | admin | ready |
| `GET /admin/reservations/{pnr}` | admin | ready |
| `POST /admin/reservations/{pnr}/cancel` | admin | ready |
| `GET /admin/emails` | admin | ready |

---

## Account

### `POST /auth/register` · public · ready

```json
{ "email": "alex.morgan@example.com", "password": "DemoPass1" }
```

Password: at least 8 characters with at least one letter and one digit. Returns `201` and the same body as login. Errors: `VALIDATION_FAILED`, `409 EMAIL_TAKEN`.

### `POST /auth/login` · public · ready

```json
{ "email": "alex.morgan@example.com", "password": "DemoPass1" }
```

```json
{
  "token": "eyJhbGciOi...",
  "expiresAt": "2026-11-09T16:41:00",
  "user": { "userId": 12, "email": "alex.morgan@example.com", "role": "CUSTOMER" }
}
```

The token is valid for 2 hours; there is no refresh. Store it in `sessionStorage`. `role` is `CUSTOMER` or `ADMIN`; send admins to the admin panel. Errors: `401 UNAUTHORIZED` (wrong email or password), `423 ACCOUNT_LOCKED`.

### `POST /auth/google` · public · ready

```json
{ "idToken": "<Google ID token from Google Identity Services>" }
```

Same response as login. The backend checks the token with Google (signature, expiry, our client ID, verified email). If an account with the same email exists, the user is signed into it, also one made with a password; otherwise a customer account without a password is created (`hasPassword` is `false` in `GET /me`; the user can set one with `PUT /me/password`).

The page needs the same Google client ID as the backend (`app.google.client-id`) to show the Google button. Errors: `VALIDATION_FAILED` (no token), `401 UNAUTHORIZED` (invalid or expired token, or the Google email is not verified), `409 GOOGLE_NOT_CONFIGURED` (no client ID on this server: hide the Google button or show the message).

### `GET /me` · customer · ready

```json
{
  "userId": 12,
  "email": "alex.morgan@example.com",
  "role": "CUSTOMER",
  "hasPassword": true,
  "passenger": { "passengerId": 40, "firstName": "Alex", "lastName": "Morgan", "dateOfBirth": "1994-03-18", "email": null, "phone": "555-0142" },
  "loyalty": { "memberNo": "FF20417733", "holderName": "Alex Morgan", "tier": "GOLD", "milesBalance": 18240, "extrasDiscountPercent": 20 }
}
```

`passenger` is `null` until the user enters their details (first booking or profile). `loyalty` is `null` for non-members. `hasPassword` is `false` for Google-only accounts.

### `PUT /me/passenger` · customer · ready

```json
{ "firstName": "Alex", "lastName": "Morgan", "dateOfBirth": "1994-03-18", "phone": "555-0142" }
```

Creates or updates the account holder's passenger details; returns the passenger. `dateOfBirth` must be in the past. Email cannot change.

### `PUT /me/password` · customer · ready

```json
{ "currentPassword": "DemoPass1", "newPassword": "NewPass22" }
```

Returns `204`. `currentPassword` is required when `hasPassword` is `true`. Errors: `VALIDATION_FAILED`; a wrong current password is also `400 VALIDATION_FAILED`, with a `fieldErrors` entry for `currentPassword` (not 401, so the user stays signed in).

### `GET /me/passengers` · customer · ready

People the user can add to a booking with one click: the account holder first, then passengers from earlier bookings.

```json
[
  { "passengerId": 40, "firstName": "Alex", "lastName": "Morgan", "dateOfBirth": "1994-03-18", "email": null, "phone": "555-0142", "isAccountHolder": true },
  { "passengerId": 41, "firstName": "Jamie", "lastName": "Morgan", "dateOfBirth": "1996-07-02", "email": null, "phone": null, "isAccountHolder": false }
]
```

### `POST /me/loyalty` · customer · ready

No body. Joins the loyalty program and returns `201` with the `loyalty` object of `GET /me`: a new member number (`FF` + 8 digits), the passenger's name as `holderName`, tier `BASIC`, 0 miles. Earlier flights do not earn miles. Errors: `409 PASSENGER_DETAILS_REQUIRED` (fill in `PUT /me/passenger` first), `409 ALREADY_MEMBER`.

```json
{ "memberNo": "FF37036571", "holderName": "Jamie Lee", "tier": "BASIC", "milesBalance": 0, "extrasDiscountPercent": 0 }
```

Miles are added when the admin sets a flight to `DEPARTED`: the account holder's own checked-in ticket earns the route's distance (tickets of other passengers in the booking do not). The tier rises with the balance (5,000 Silver, 15,000 Gold, 30,000 Platinum) and never drops. Reload `GET /me` to show the new balance.

### `GET /me/loyalty/flights` · customer · ready

The account holder's own flown (`BOARDED`) tickets, newest first; `miles` is the route distance. An empty array for non-members. The schema keeps no join date, so for a member who flew before joining, those earlier flights are listed too although they earned no miles.

```json
[
  { "flightNo": "SH233", "depDate": "2026-10-03", "from": "DFW", "to": "JFK", "miles": 1391 }
]
```

---

## Reference data

### `GET /airports` · public · ready

All airports (a short list); the search form filters it while the user types.

```json
[ { "code": "IAH", "name": "George Bush Intercontinental", "city": "Houston", "country": "United States" } ]
```

### `GET /cabin-classes` · public · ready

```json
[ { "code": "BUS", "name": "Business" }, { "code": "ECO", "name": "Economy" } ]
```

### `GET /extra-services` · public · ready

```json
[
  { "code": "MEAL", "name": "Meal", "unitPrice": 15.00 },
  { "code": "PRIORITY", "name": "Priority boarding", "unitPrice": 12.00 },
  { "code": "WIFI", "name": "Wi-Fi", "unitPrice": 10.00 },
  { "code": "XBAG", "name": "Extra checked bag", "unitPrice": 35.00 }
]
```

Show the member discount from `GET /me` (`extrasDiscountPercent`); the server calculates the final prices.

### `GET /routes/popular` · public · ready

The 4 airport pairs with the most tickets sold (cancelled tickets do not count). Before any sales, `ticketsSold` is `0` and the list is still 4 long.

```json
[ { "from": "IAH", "fromCity": "Houston", "to": "DFW", "toCity": "Dallas/Fort Worth", "ticketsSold": 182 } ]
```

---

## Flights

### `GET /flights/search` · public · ready

`/flights/search?from=IAH&to=DFW&date=2026-11-20&passengers=2&departAfter=2026-11-20T08:25:00`

- `passengers` 1 to 9. `date` cannot be in the past.
- `departAfter` is optional. For the return list of a round trip, pass the outbound arrival time plus 1 hour; earlier flights are left out.
- Returns only `SCHEDULED` and `DELAYED` flights that leave at least 1 hour from now, sorted by departure time. Sorting by price and the filters (time of day, price range, seats left in a cabin) are done in the browser.

```json
[
  {
    "flightNo": "SH111",
    "depDate": "2026-11-20",
    "from": "IAH",
    "to": "DFW",
    "departureTime": "2026-11-20T13:50:00",
    "arrivalTime": "2026-11-20T15:00:00",
    "status": "DELAYED",
    "aircraftModel": "Airbus A320",
    "cabins": [
      { "cabinCode": "ECO", "cabinName": "Economy", "fare": 109.00, "seatsLeft": 41, "soldOut": false },
      { "cabinCode": "BUS", "cabinName": "Business", "fare": 259.00, "seatsLeft": 0, "soldOut": true }
    ]
  }
]
```

`soldOut` is `true` when fewer free seats are left than `passengers`. For a `DELAYED` flight, `departureTime` and `arrivalTime` are already the new times; the original time is not stored, so show a "Delayed" badge without the old time. `cabins` are sorted by fare.

Errors: `400 VALIDATION_FAILED` for a past `date`, `passengers` outside 1 to 9, or the same airport twice. An unknown airport code returns `[]`.

### `GET /flights/{flightNo}/{depDate}/seats` · customer · ready

The seat map of the flight's aircraft.

```json
{
  "flightNo": "SH101",
  "depDate": "2026-11-20",
  "aircraftType": "A320",
  "aircraftModel": "Airbus A320",
  "cabins": [ { "cabinCode": "BUS", "cabinName": "Business" }, { "cabinCode": "ECO", "cabinName": "Economy" } ],
  "seats": [
    { "row": 1, "letter": "A", "cabinCode": "BUS", "available": false },
    { "row": 14, "letter": "C", "cabinCode": "ECO", "available": true }
  ]
}
```

Seats are listed row by row, letters in order. The frontend draws the aisle from the letters (A-C left, D-F right; Business has A, C, D, F). Seats held by unpaid bookings count as taken.

---

## Booking

### `POST /reservations` · customer · ready

Created at the Review step. The server checks everything again and calculates every price.

```json
{
  "tripType": "ROUND_TRIP",
  "flights": [
    { "flightNo": "SH101", "depDate": "2026-11-20" },
    { "flightNo": "SH214", "depDate": "2026-11-22" }
  ],
  "passengers": [
    {
      "passengerId": 40,
      "seats": [
        { "flightNo": "SH101", "depDate": "2026-11-20", "row": 14, "letter": "C" },
        { "flightNo": "SH214", "depDate": "2026-11-22", "row": 9, "letter": "C" }
      ],
      "extras": [
        { "flightNo": "SH101", "depDate": "2026-11-20", "serviceCode": "MEAL", "quantity": 1 },
        { "flightNo": "SH101", "depDate": "2026-11-20", "serviceCode": "WIFI", "quantity": 1 }
      ]
    },
    {
      "passengerId": null,
      "firstName": "Jamie",
      "lastName": "Morgan",
      "dateOfBirth": "1996-07-02",
      "email": null,
      "phone": null,
      "seats": [
        { "flightNo": "SH101", "depDate": "2026-11-20", "row": 14, "letter": "D" },
        { "flightNo": "SH214", "depDate": "2026-11-22", "row": 9, "letter": "D" }
      ],
      "extras": []
    }
  ]
}
```

- `tripType` is `ONE_WAY` (1 flight) or `ROUND_TRIP` (2 flights, the second going back).
- A passenger is either an existing one (`passengerId` from `GET /me/passengers`) or a new one (`passengerId: null` plus the details).
- Every passenger needs exactly one seat on every flight. The cabin comes from the seat.
- 1 to 9 passengers.

Returns `201` and the reservation detail (see `GET /reservations/{pnr}`) with status `PENDING` and `holdExpiresAt` 15 minutes ahead. When the hold runs out without a successful payment, the server cancels the booking and frees the seats (it checks every 30 seconds).

- A new passenger with the same name and date of birth as someone in `GET /me/passengers` is linked to that person, not created twice.
- Extras: the same `serviceCode` twice for one ticket is added up. Members pay the discounted price (`extrasDiscountPercent` of `GET /me`).

Errors (`409` unless noted): `SEAT_TAKEN`, `SEAT_NOT_ON_AIRCRAFT`, `FLIGHT_NOT_BOOKABLE` (cancelled, departed or less than 1 hour away), `RETURN_TOO_EARLY` (return leaves less than 1 hour after the outbound lands), `TOO_MANY_PASSENGERS`, `DUPLICATE_PASSENGER` (same person twice on a flight), `400 VALIDATION_FAILED`.

### `GET /reservations` · customer · ready

`/reservations?tab=upcoming` with `tab` = `upcoming`, `past` or `cancelled`.

```json
[
  {
    "pnr": "K7R4XM",
    "status": "CONFIRMED",
    "tripType": "ROUND_TRIP",
    "from": "IAH",
    "to": "DFW",
    "firstDeparture": "2026-11-20T06:15:00",
    "lastDeparture": "2026-11-22T17:10:00",
    "passengerCount": 2,
    "holdExpiresAt": null,
    "checkInOpen": false,
    "checkInOpensAt": "2026-11-19T06:15:00",
    "milesEarned": null,
    "refundedAmount": null
  }
]
```

- `upcoming`: `PENDING` and `CONFIRMED` whose last flight has not departed. `past`: `CONFIRMED` whose flights have all departed. `cancelled`: `CANCELLED`.
- `holdExpiresAt` is set only for `PENDING`.
- `milesEarned` is set on past trips that earned miles; `refundedAmount` on cancelled trips that were paid.

### `GET /reservations/{pnr}` · customer · ready

```json
{
  "pnr": "K7R4XM",
  "status": "CONFIRMED",
  "tripType": "ROUND_TRIP",
  "createdAt": "2026-11-09T14:39:00",
  "holdExpiresAt": null,
  "cancellableUntil": "2026-11-19T06:15:00",
  "canCancel": true,
  "totals": { "tickets": 496.00, "extras": 32.00, "total": 528.00, "extrasDiscountPercent": 20 },
  "flights": [
    {
      "flightNo": "SH101",
      "depDate": "2026-11-20",
      "from": "IAH",
      "to": "DFW",
      "departureTime": "2026-11-20T06:15:00",
      "arrivalTime": "2026-11-20T07:25:00",
      "status": "SCHEDULED",
      "checkInOpensAt": "2026-11-19T06:15:00",
      "checkInClosesAt": "2026-11-20T05:15:00",
      "checkInOpen": false
    }
  ],
  "passengers": [
    {
      "passengerId": 40,
      "firstName": "Alex",
      "lastName": "Morgan",
      "tickets": [
        {
          "ticketNo": "2041700000123",
          "flightNo": "SH101",
          "depDate": "2026-11-20",
          "seat": { "row": 14, "letter": "C" },
          "cabinCode": "ECO",
          "cabinName": "Economy",
          "status": "ISSUED",
          "pricePaid": 119.00,
          "checkInTime": null,
          "extras": [ { "serviceCode": "MEAL", "name": "Meal", "quantity": 1, "pricePaid": 12.00 } ],
          "bags": [ { "tagNo": "SH4K9X2M7Q", "bagType": "SUITCASE", "weightKg": 21.0 } ],
          "bagAllowance": 1
        }
      ]
    }
  ],
  "payments": [
    { "paymentId": 88, "amount": 528.00, "method": "CARD", "status": "FAILED", "attemptedAt": "2026-11-09T14:41:00" },
    { "paymentId": 89, "amount": 528.00, "method": "CARD", "status": "SUCCEEDED", "attemptedAt": "2026-11-09T14:43:00" }
  ]
}
```

- `seat`, `cabinCode` and `cabinName` are `null` only on cancelled tickets: cancelling releases the seat, and the cabin comes from the seat.
- `extrasDiscountPercent` is the member discount the extras were sold with; `0` when the booking has no extras.
- `canCancel` is `true` for `PENDING` ("Release seats") and for `CONFIRMED` until `cancellableUntil`.
- `bagAllowance` = 1 free bag + the number of "Extra checked bag" bought for that ticket.
- The boarding pass is built from this response (checked-in tickets only).

### `POST /reservations/{pnr}/payments` · customer · ready

The simulated payment page. No card details are ever sent.

```json
{ "outcome": "SUCCESS" }
```

`outcome` is `SUCCESS` (the Pay button) or `FAILURE` (Simulate failure). The server records an attempt for the full amount and returns it:

```json
{ "paymentId": 89, "amount": 528.00, "method": "CARD", "status": "SUCCEEDED", "attemptedAt": "2026-11-09T14:43:00", "reservationStatus": "CONFIRMED" }
```

A failure returns `200` with `"status": "FAILED"` and the reservation stays `PENDING`. A success sends the confirmation email. Errors: `409 HOLD_EXPIRED` (the 15 minutes ran out or the booking was cancelled), `409 NOT_PENDING` (already paid).

### `POST /reservations/{pnr}/cancel` · customer · ready

No body. `PENDING`: cancelled right away, seats released, nothing to refund ("Release seats"). `CONFIRMED`: cancelled with a full refund until 24 hours before the first flight. Returns the reservation detail. Errors: `409 CANCELLATION_CLOSED`, `409 ALREADY_CANCELLED`.

---

## Check-in and baggage

### `POST /tickets/{ticketNo}/check-in` · customer · ready

No body. Opens 24 hours before departure, closes 1 hour before. Returns the ticket (same shape as in the reservation detail) with status `CHECKED_IN` and `checkInTime`. Checking in a ticket that is already checked in changes nothing and returns it again. Errors: `409 CHECK_IN_NOT_OPEN` (`message` says when it opens), `409 CHECK_IN_CLOSED` (less than 1 hour to departure, or the flight has departed), `409 TICKET_NOT_ACTIVE` (cancelled or boarded ticket, or the booking is not paid yet), `404` for another user's ticket.

### `PUT /tickets/{ticketNo}/seat` · customer · ready

```json
{ "row": 15, "letter": "A" }
```

Only while check-in is open (before or after checking in), only within the same cabin. Returns the ticket; the old seat is free again. Errors: `409 SEAT_TAKEN`, `409 DIFFERENT_CABIN`, `409 CHECK_IN_NOT_OPEN`, `409 CHECK_IN_CLOSED`, `409 TICKET_NOT_ACTIVE`, `404` when the seat does not exist on the aircraft, `400 VALIDATION_FAILED`.

### `POST /tickets/{ticketNo}/bags` · customer · ready

```json
{ "bagType": "SUITCASE", "weightKg": 18.5 }
```

`bagType`: `SUITCASE`, `DUFFEL_BAG`, `SPORTS_EQUIPMENT`, `OTHER`. `weightKg` above 0 with at most 2 decimals. Only for a checked-in ticket while check-in is open. Returns `201` and the bag with its generated `tagNo` (`SH` + 8 characters):

```json
{ "tagNo": "SH4K9X2M7Q", "bagType": "SUITCASE", "weightKg": 18.50 }
```

The allowance is `bagAllowance` of the ticket: 1 free bag + one per "Extra checked bag" bought. Errors: `409 BAG_ALLOWANCE_EXCEEDED`, `409 BAG_TOO_HEAVY` (over 23 kg), `409 NOT_CHECKED_IN`, `409 CHECK_IN_CLOSED`, `400 VALIDATION_FAILED`, `404` for another user's ticket.

### `DELETE /tickets/{ticketNo}/bags/{tagNo}` · customer · ready

Removes a bag while check-in is open; its place in the allowance is free again. Returns `204`. Errors: `409 CHECK_IN_CLOSED`, `404` when the bag is not on this ticket or the ticket is not the user's.

---

## Admin

All admin endpoints need a token with role `ADMIN` (a customer gets `403`). Deleting a row that other records still use returns `409 IN_USE` with a readable message ("Routes still use this airport.").

For airports, routes, aircraft and extra services: codes are stored in upper case (`msy` becomes `MSY`). `POST` returns `201` and the new row; creating a code that exists returns `409 ALREADY_EXISTS`. On `PUT` the code comes from the path and cannot change (a code in the body is ignored); an unknown code returns `404`. `DELETE` returns `204`. A reference to a missing airport or aircraft type is a field error (`400 VALIDATION_FAILED`).

### `GET /admin/dashboard` · admin · ready

```json
{
  "today": "2026-11-10",
  "flightsToday": 14,
  "delayedToday": 2,
  "cancelledToday": 1,
  "bookingsToday": 37,
  "pendingToday": 5,
  "revenueLast7Days": 48230.00,
  "failedEmails": 2,
  "todayFlights": [
    { "flightNo": "SH105", "from": "IAH", "to": "DFW", "departureTime": "2026-11-10T09:40:00", "status": "BOARDING", "seatsSold": 168, "seatsTotal": 174, "loadPercent": 97 }
  ],
  "revenueByDay": [ { "date": "2026-11-04", "bookings": 41, "revenue": 6120.00 } ],
  "latestBookings": [ { "pnr": "P8T3VZ", "email": "riley.chen@example.com", "from": "AUS", "to": "ORD", "status": "PENDING", "createdAt": "2026-11-10T09:02:00" } ]
}
```

Revenue counts successful payments minus refunds (read from the view `v_daily_revenue`): payments that are still `SUCCEEDED` (a refund turns a payment into `REFUNDED`), by the day they were paid. `revenueByDay` has the last 7 days with today last; `bookings` there and `bookingsToday` count bookings created that day. `todayFlights` are the rows of `GET /admin/flights` for today (with `depDate`). `latestBookings` are the 10 newest bookings, `from`/`to` of their first flight. `failedEmails` counts every `FAILED` email.

### Airports · admin · ready

- `GET /admin/airports` returns the same objects as `GET /airports`.
- `POST /admin/airports` with `{ "code": "MSY", "name": "Louis Armstrong New Orleans International", "city": "New Orleans", "country": "United States" }`, returns `201`.
- `PUT /admin/airports/{code}` with the same body (the code cannot change).
- `DELETE /admin/airports/{code}` returns `204` or `409 IN_USE`.

### Routes · admin · ready

```json
{ "flightNo": "SH233", "from": "DFW", "to": "LAX", "distanceMiles": 1235 }
```

`GET /admin/routes`, `POST /admin/routes`, `PUT /admin/routes/{flightNo}`, `DELETE /admin/routes/{flightNo}`. `from` and `to` must differ. A flight number is one route in one direction: 2 letters and up to 4 digits. Once a route has flights, only its distance can change (`409 IN_USE`); it cannot be deleted while it has flights.

### Aircraft · admin · ready

`GET /admin/aircraft-types` (read-only; types and seat maps come from the test data):

```json
[ { "typeCode": "A320", "model": "A320", "manufacturer": "Airbus", "seats": { "BUS": 12, "ECO": 150 } } ]
```

Aircraft:

```json
{ "regNo": "N301SH", "typeCode": "A320", "inServiceSince": "2019-04-12" }
```

`GET /admin/aircraft`, `POST /admin/aircraft`, `PUT /admin/aircraft/{regNo}`, `DELETE /admin/aircraft/{regNo}`. `inServiceSince` cannot be in the future. Once an aircraft has flights, its type cannot change (the seat map comes from the type) and it cannot be deleted (`409 IN_USE`).

### Flights · admin · ready

`GET /admin/flights?date=2026-11-10&flightNo=SH1&status=DELAYED` (all parameters optional) returns rows like `todayFlights` in the dashboard, plus `depDate` (needed to open the detail), in departure order. `flightNo` matches the start of the number (`SH1` finds `SH101`-`SH122`). With no parameter at all, today's flights. `seatsSold` counts tickets that are not cancelled; `seatsTotal` is every seat of the aircraft type.

```json
[ { "flightNo": "SH117", "depDate": "2026-11-15", "from": "DFW", "to": "SEA", "departureTime": "2026-11-15T06:00:00", "status": "SCHEDULED", "seatsSold": 2, "seatsTotal": 162, "loadPercent": 1 } ]
```

`POST /admin/flights`:

```json
{
  "flightNo": "SH233",
  "depDate": "2026-12-01",
  "departureTime": "2026-12-01T10:20:00",
  "arrivalTime": "2026-12-01T13:45:00",
  "regNo": "N301SH",
  "fares": [ { "cabinCode": "BUS", "fare": 389.00 }, { "cabinCode": "ECO", "fare": 179.00 } ]
}
```

Returns `201` and the flight detail with status `SCHEDULED`. The route of `flightNo` must exist; `departureTime` must be on `depDate` and in the future, `arrivalTime` after it. `fares` needs at least one cabin of the aircraft type, each once; a cabin without a fare is not sold on this flight. Errors: `409 AIRCRAFT_BUSY` (the aircraft is on an overlapping flight; cancelled flights do not count), `409 FLIGHT_EXISTS`, `400 VALIDATION_FAILED` (field errors on `flightNo`, `departureTime`, `arrivalTime`, `regNo`, `fares`).

`GET /admin/flights/{flightNo}/{depDate}`:

```json
{
  "flightNo": "SH233",
  "depDate": "2026-11-10",
  "from": "DFW",
  "to": "LAX",
  "distanceMiles": 1235,
  "departureTime": "2026-11-10T10:20:00",
  "arrivalTime": "2026-11-10T13:45:00",
  "status": "SCHEDULED",
  "aircraft": { "regNo": "N321SH", "typeCode": "A320", "model": "Airbus A320" },
  "cabins": [ { "cabinCode": "BUS", "cabinName": "Business", "fare": 389.00, "seatsSold": 8, "seatsTotal": 12 } ],
  "crew": [ { "employeeId": 3, "firstName": "Dana", "lastName": "Ruiz", "dutyRole": "CAPTAIN" } ],
  "boardingBlockers": [ "Assign a first officer." ],
  "manifest": [
    { "seat": "1A", "firstName": "Riley", "lastName": "Chen", "cabinCode": "BUS", "pnr": "P8T3VZ", "ticketNo": "2041700000311", "status": "CHECKED_IN", "bags": 2 }
  ]
}
```

`boardingBlockers` is empty when the flight may go to `BOARDING`. `cabins` lists every cabin of the aircraft type; `fare` is `null` for a cabin that is not sold on this flight. `manifest` has the tickets that are not cancelled, by seat. Unknown flight: `404`.

`PUT /admin/flights/{flightNo}/{depDate}` takes `departureTime`, `arrivalTime`, `regNo` and `fares` (same as create, same time rules). Once tickets are sold, `regNo` can only change to an aircraft of the same type (`409 DIFFERENT_AIRCRAFT_TYPE`). `fares` replaces the fares: listed cabins get the new fare, cabins left out stop selling; tickets already sold keep their price. Only `SCHEDULED` and `DELAYED` flights can be edited (`409 FLIGHT_NOT_EDITABLE`). Also `409 AIRCRAFT_BUSY`, and `409 CREW_BUSY` when an assigned crew member is on another flight at the new times. No email is sent; use `DELAYED` to tell passengers.

`POST /admin/flights/{flightNo}/{depDate}/status`:

```json
{ "status": "DELAYED", "departureTime": "2026-11-10T11:05:00", "arrivalTime": "2026-11-10T14:30:00" }
```

- `DELAYED` needs the new times, later than the current departure (field errors otherwise); allowed again on a delayed flight. `dep_date` never changes, even when the delay passes midnight. `409 AIRCRAFT_BUSY` or `409 CREW_BUSY` when the new times overlap another flight of the aircraft or crew. Every booking on the flight that is not cancelled gets the delay email.
- `BOARDING` needs a captain, a first officer and at least one cabin crew member (`409 CREW_INCOMPLETE`).
- `DEPARTED` turns checked-in tickets into `BOARDED` and gives miles to members. Tickets that were not checked in stay `ISSUED` (no-show). Backend hand-off between F9 and F11: the status change calls `ILoyaltyService.creditMiles(List<Ticket> boardedTickets)` once per flight, in the same transaction (`LoyaltyServiceImpl`, F11).
- `CANCELLED` cancels every booking on the flight (the whole booking, so a round trip loses both flights), refunds successful payments, frees the seats and emails the account holders, unpaid bookings included.
- Allowed order: `SCHEDULED` or `DELAYED` → `BOARDING` → `DEPARTED` → `ARRIVED`; `CANCELLED` from `SCHEDULED`, `DELAYED` or `BOARDING`. Anything else is `409 INVALID_STATUS_CHANGE`.

Returns the flight detail.

### Crew · admin · ready

```json
{
  "employeeId": 3,
  "kind": "PILOT",
  "firstName": "Dana",
  "lastName": "Ruiz",
  "licenseNo": "ATP-448812",
  "rank": "CAPTAIN",
  "qualifiedTypes": ["A320", "B738"],
  "position": null
}
```

`kind` is `PILOT` (with `licenseNo`, `rank` `CAPTAIN` or `FIRST_OFFICER`, `qualifiedTypes`) or `CABIN_CREW` (with `position` `PURSER` or `FLIGHT_ATTENDANT`). `GET /admin/crew`, `POST /admin/crew`, `PUT /admin/crew/{employeeId}`, `DELETE /admin/crew/{employeeId}`.

- The list is sorted by last name. Pilot fields are `null` for cabin crew and the other way round. `employeeId` is generated; `POST` returns `201`.
- A pilot needs `licenseNo` (unique, stored in upper case: `409 ALREADY_EXISTS`), `rank` and at least one aircraft type; cabin crew needs `position` (field errors otherwise).
- `PUT` takes the same body; `kind` cannot change (a field error). A change that would break an assignment on a flight that has not landed (new rank, a type removed, new position) returns `409 IN_USE` naming the flight.
- `DELETE` returns `204`, or `409 IN_USE` while the person is on a flight that has not landed. Assignments on landed or cancelled flights are deleted with the person.

Assignments:

- `GET /admin/flights/{flightNo}/{depDate}/available-crew?dutyRole=FIRST_OFFICER` lists crew who fit: matching rank or position, qualified on the aircraft type, not on an overlapping flight (cancelled flights do not count; people already on this flight are left out). `dutyRole` is required. Same objects as `GET /admin/crew`.
- `POST /admin/flights/{flightNo}/{depDate}/crew` with `{ "employeeId": 7, "dutyRole": "FIRST_OFFICER" }`. `dutyRole`: `CAPTAIN`, `FIRST_OFFICER`, `PURSER`, `FLIGHT_ATTENDANT`. Returns `201` and the flight detail (crew and `boardingBlockers` updated). A pilot flies as their rank, cabin crew as their position. A flight has one captain and one first officer at most; cabin crew has no limit. Errors: `409 NOT_QUALIFIED`, `409 CREW_BUSY`, `409 ROLE_MISMATCH`, `409 ROLE_TAKEN` (the flight already has a captain or first officer), `409 ALREADY_ASSIGNED`, `404` (unknown person or flight).
- `DELETE /admin/flights/{flightNo}/{depDate}/crew/{employeeId}` returns `204`, or `404` when the person is not on the flight.
- The crew of a flight changes only while it is `SCHEDULED` or `DELAYED`; from `BOARDING` on, both calls return `409 FLIGHT_NOT_EDITABLE`.

### Extra services · admin · ready

```json
{ "code": "MEAL", "name": "Meal", "unitPrice": 15.00 }
```

`GET /admin/extra-services`, `POST /admin/extra-services`, `PUT /admin/extra-services/{code}`, `DELETE /admin/extra-services/{code}`. A price change never affects tickets already sold. A service that was ever sold cannot be deleted (`409 IN_USE`).

### Reservations · admin · ready

- `GET /admin/reservations?query=K7R4XM` searches by PNR or account email; without `query`, the latest 50. Rows like `GET /reservations` plus `email`. The PNR must match exactly (any case); the email matches any part (`maria` finds `maria.garcia@example.com`). Newest first.
- `GET /admin/reservations/{pnr}` returns the same detail as the customer endpoint plus `email`.
- `POST /admin/reservations/{pnr}/cancel` cancels with a full refund at any time before departure and emails the account holder (`BOOKING_CANCELLED`). No body; returns the detail with `email`. Errors: `409 ALREADY_CANCELLED`, `409 CANCELLATION_CLOSED` (the first flight has left), `404`.

### Emails · admin · ready

`GET /admin/emails?status=FAILED`:

```json
[ { "notificationId": 512, "emailType": "BOOKING_CONFIRMED", "deliveryStatus": "FAILED", "recipientEmail": "jamie.lee@example.com", "pnr": "D5N2TA", "sentAt": null } ]
```

`status` (`QUEUED`, `SENT`, `FAILED`) is optional; without it, every email. Newest first.
