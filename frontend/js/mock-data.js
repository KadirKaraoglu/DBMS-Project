/**
 * Realistic Mock Database matching backend schema & seed data exactly
 * Used for development/testing when backend server is offline.
 */

const MockData = (() => {
  const airports = [
    { airportCode: "IAH", name: "George Bush Intercontinental Airport", city: "Houston", country: "United States" },
    { airportCode: "DFW", name: "Dallas Fort Worth International Airport", city: "Dallas", country: "United States" },
    { airportCode: "AUS", name: "Austin-Bergstrom International Airport", city: "Austin", country: "United States" },
    { airportCode: "SAT", name: "San Antonio International Airport", city: "San Antonio", country: "United States" },
    { airportCode: "LAX", name: "Los Angeles International Airport", city: "Los Angeles", country: "United States" },
    { airportCode: "JFK", name: "John F. Kennedy International Airport", city: "New York", country: "United States" },
    { airportCode: "ORD", name: "O'Hare International Airport", city: "Chicago", country: "United States" },
    { airportCode: "DEN", name: "Denver International Airport", city: "Denver", country: "United States" },
    { airportCode: "ATL", name: "Hartsfield-Jackson Atlanta International Airport", city: "Atlanta", country: "United States" },
    { airportCode: "SEA", name: "Seattle-Tacoma International Airport", city: "Seattle", country: "United States" }
  ];

  const popularRoutes = [
    { originAirport: "IAH", destinationAirport: "DFW", originCity: "Houston", destinationCity: "Dallas", fromFare: 89.00, flightCount: 4 },
    { originAirport: "DFW", destinationAirport: "JFK", originCity: "Dallas", destinationCity: "New York", fromFare: 149.00, flightCount: 2 },
    { originAirport: "IAH", destinationAirport: "LAX", originCity: "Houston", destinationCity: "Los Angeles", fromFare: 139.00, flightCount: 2 },
    { originAirport: "DFW", destinationAirport: "DEN", originCity: "Dallas", destinationCity: "Denver", fromFare: 99.00, flightCount: 2 }
  ];

  const cabinClasses = [
    { cabinCode: "BUS", name: "Business" },
    { cabinCode: "ECO", name: "Economy" }
  ];

  const extraServices = [
    { serviceCode: "MEAL", name: "Meal", unitPrice: 15.00 },
    { serviceCode: "PRIORITY", name: "Priority boarding", unitPrice: 12.00 },
    { serviceCode: "WIFI", name: "Wi-Fi", unitPrice: 10.00 },
    { serviceCode: "XBAG", name: "Extra checked bag", unitPrice: 35.00 }
  ];

  // Helper to get today's date YYYY-MM-DD
  function getTodayStr(offsetDays = 0) {
    const d = new Date();
    d.setDate(d.getDate() + offsetDays);
    return d.toISOString().split("T")[0];
  }

  // Pre-seed some reservations in localStorage if not exists
  if (!localStorage.getItem("mock_reservations")) {
    const initialReservations = [
      {
        pnr: "TK9X2A",
        status: "CONFIRMED",
        createdAt: `${getTodayStr(-5)}T10:15:00`,
        holdExpiresAt: null,
        tripType: "ONE_WAY",
        totalAmount: 238.00,
        flights: [
          {
            flightNo: "SH101",
            depDate: getTodayStr(3),
            originAirport: "IAH",
            originCity: "Houston",
            destinationAirport: "DFW",
            destinationCity: "Dallas",
            departureTime: "08:20",
            arrivalTime: "09:25",
            status: "SCHEDULED",
            aircraftModel: "737-800"
          }
        ],
        passengers: [
          {
            passengerId: 1,
            firstName: "Alex",
            lastName: "Morgan",
            dateOfBirth: "1994-03-18",
            email: "alex.morgan@example.com",
            phone: "555-0142",
            ticket: {
              ticketNo: "0012345678901",
              cabinCode: "ECO",
              cabinName: "Economy",
              seat: "12A",
              status: "ISSUED",
              pricePaid: 119.00,
              extras: [{ serviceCode: "WIFI", name: "Wi-Fi", pricePaid: 10.00, quantity: 1 }],
              bags: []
            }
          }
        ],
        payments: [
          { paymentId: 101, amount: 129.00, method: "SIMULATED_CARD", status: "SUCCEEDED", paidAt: `${getTodayStr(-5)}T10:20:00` }
        ]
      }
    ];
    localStorage.setItem("mock_reservations", JSON.stringify(initialReservations));
  }

  // Generate aircraft seat map for A320 or B738
  function generateSeatMap(aircraftTypeCode = "B738", occupiedSeats = ["1A", "3C", "12B", "14A", "14B"]) {
    const isB738 = aircraftTypeCode === "B738";
    const busRows = isB738 ? 4 : 3;
    const totalRows = 28;
    const rows = [];

    for (let r = 1; r <= totalRows; r++) {
      const isBus = r <= busRows;
      const cabinCode = isBus ? "BUS" : "ECO";
      const letters = isBus ? ["A", "C", "D", "F"] : ["A", "B", "C", "D", "E", "F"];
      const seats = letters.map(col => {
        const seatNo = `${r}${col}`;
        const isOccupied = occupiedSeats.includes(seatNo);
        return {
          rowNo: r,
          colLetter: col,
          seatNo: seatNo,
          cabinCode: cabinCode,
          occupied: isOccupied
        };
      });
      rows.push({
        rowNo: r,
        cabinCode: cabinCode,
        seats: seats
      });
    }

    return {
      typeCode: aircraftTypeCode,
      model: isB738 ? "737-800" : "A320",
      manufacturer: isB738 ? "Boeing" : "Airbus",
      businessRows: busRows,
      totalRows: totalRows,
      rows: rows
    };
  }

  // Dynamic flight search
  function searchFlights(origin, destination, date, passengers = 1) {
    const originAp = airports.find(a => a.airportCode === origin);
    const destAp = airports.find(a => a.airportCode === destination);
    if (!originAp || !destAp) return [];

    // Realistic schedules between pairs
    return [
      {
        flightNo: "SH101",
        depDate: date,
        originAirport: origin,
        originCity: originAp.city,
        destinationAirport: destination,
        destinationCity: destAp.city,
        departureTime: "08:20",
        arrivalTime: "10:15",
        status: "SCHEDULED",
        aircraftModel: "Boeing 737-800",
        aircraftTypeCode: "B738",
        fares: [
          { cabinCode: "ECO", cabinName: "Economy", fare: 119.00, availableSeats: 48 },
          { cabinCode: "BUS", cabinName: "Business", fare: 329.00, availableSeats: 6 }
        ]
      },
      {
        flightNo: "SH102",
        depDate: date,
        originAirport: origin,
        originCity: originAp.city,
        destinationAirport: destination,
        destinationCity: destAp.city,
        departureTime: "13:45",
        arrivalTime: "15:40",
        status: "SCHEDULED",
        aircraftModel: "Airbus A320",
        aircraftTypeCode: "A320",
        fares: [
          { cabinCode: "ECO", cabinName: "Economy", fare: 99.00, availableSeats: 12 },
          { cabinCode: "BUS", cabinName: "Business", fare: 289.00, availableSeats: 0 } // Sold out demonstration
        ]
      },
      {
        flightNo: "SH104",
        depDate: date,
        originAirport: origin,
        originCity: originAp.city,
        destinationAirport: destination,
        destinationCity: destAp.city,
        departureTime: "18:10",
        arrivalTime: "20:05",
        status: "SCHEDULED",
        aircraftModel: "Boeing 737-800",
        aircraftTypeCode: "B738",
        fares: [
          { cabinCode: "ECO", cabinName: "Economy", fare: 145.00, availableSeats: 64 },
          { cabinCode: "BUS", cabinName: "Business", fare: 350.00, availableSeats: 8 }
        ]
      }
    ];
  }

  return {
    airports,
    popularRoutes,
    cabinClasses,
    extraServices,
    generateSeatMap,
    searchFlights,
    getTodayStr
  };
})();

window.MockData = MockData;
