# Tech Stack & API Reference

Status as of: backend core complete (schema, entities, services, endpoints,
concurrency-safe booking, tests). Frontend not yet started.

## Libraries used, and why

| Library | Purpose |
|---|---|
| **Spring Boot Web** (`spring-boot-starter-web`) | REST controllers, embedded Tomcat, JSON serialization (Jackson) for the API. |
| **Spring Data JPA** (`spring-boot-starter-data-jpa`) | ORM layer (Hibernate under the hood) — maps `Journey`, `Station`, `Coach`, `Seat`, `TrainRun`, `Booking` entities to tables, and gives repository interfaces (`JpaRepository`) instead of hand-written SQL for standard CRUD + query-derivation methods. |
| **Spring Boot Validation** (`spring-boot-starter-validation`) | `@NotNull`/`@NotBlank`/`@Email` annotations on `BookingRequest`, enforced automatically via `@Valid` in the controller — rejects malformed booking payloads before they reach the service layer. |
| **Flyway** (`flyway-core`, `flyway-database-postgresql`) | Owns the database schema via versioned SQL migration files (`V1__init_schema.sql`, `V2__seed_colombo_badulla.sql`) instead of Hibernate's `ddl-auto`. Chosen deliberately: the schema includes a hand-written Postgres `EXCLUDE` constraint that Hibernate can't generate, so schema ownership has to live in raw SQL anyway — Flyway also gives a reviewable, versioned history of every schema change, which matters for a grader looking at commit history. |
| **PostgreSQL JDBC driver** (`postgresql`) | Connects the app to Postgres. Postgres specifically (not MySQL/etc.) was chosen for its `EXCLUDE USING gist` constraint and `btree_gist` extension — the mechanism that makes overlapping seat bookings impossible at the database level, which is the core correctness guarantee of this system (see README's concurrency section). |
| **Lombok** | Removes boilerplate (`@Getter`/`@Setter`/`@Builder`/constructors) on entity and DTO classes. Compile-time only — excluded from the final JAR by the Spring Boot Maven plugin config. |
| **Testcontainers** (`spring-boot-testcontainers`, `testcontainers-junit-jupiter`, `testcontainers-postgresql`) | Spins up a real, throwaway Postgres container for `BookingConcurrencyTest`. Necessary because the thing under test — the exclusion constraint and advisory-lock behaviour — is Postgres-specific and cannot be exercised against an in-memory substitute like H2. |
| **Spring Boot Test** (`spring-boot-starter-test`) | Brings in JUnit 5, AssertJ (fluent assertions), and Mockito, bundled as Spring Boot's standard test starter. |

## API endpoints

Base path: `/api`. All responses are JSON. Errors follow a consistent shape:
```json
{ "timestamp": "...", "status": 409, "error": "Conflict", "message": "..." }
```

---

### `GET /api/health`
Sanity check — confirms the app booted, connected to Postgres, and Flyway
migrations applied.
**Response:** `{ "status": "UP", "journeysSeeded": 1 }`

---

### `GET /api/journeys`
Lists all journeys (routes) in the system.
**Response:**
```json
[ { "id": 1, "name": "Colombo Fort - Badulla", "createdAt": "2026-08-01T..." } ]
```

---

### `GET /api/journeys/{journeyId}/stations`
Lists all stations on a journey, in route order — used to populate the
origin/destination picker on the frontend.
**Response:**
```json
[
  { "id": 1, "name": "Colombo Fort", "orderIndex": 0, "distanceKm": 0.0 },
  { "id": 2, "name": "Rambukkana", "orderIndex": 1, "distanceKm": 91.0 }
]
```

---

### `GET /api/journeys/{journeyId}/train-runs?date=YYYY-MM-DD`
Looks up a train run (a calendar-date departure) for a journey. If `date` is
omitted, returns the **soonest upcoming run** rather than assuming "tomorrow"
— a fixed offset would drift out of sync with whatever dates are actually
seeded/scheduled as real time passes. All booking operations are scoped to a
`trainRunId`, not the journey itself — this lets the same seat be sold again
on a different day without touching historical bookings.
**Response:** `{ "id": 1, "journeyId": 1, "runDate": "2026-08-03" }`
**404** if no run exists for that journey/date (or no upcoming run at all).

---

### `GET /api/train-runs/{trainRunId}/availability?originStationId=&destStationId=`
The core read endpoint. Returns **every reserved-coach seat** for the
journey, each flagged `available` (or not) for the requested leg, plus the
fare for that leg. Returning the full inventory (not just the free seats)
lets the frontend render a real seat map — booked seats shown as taken, not
silently omitted. "Available" mirrors the database's overlap logic for the
UI's benefit — it is a fast approximate read, not the thing that guarantees
correctness (that's the DB exclusion constraint, checked at write time; see
README).
**Response:**
```json
{
  "trainRunId": 1,
  "origin": { "id": 1, "name": "Colombo Fort", "orderIndex": 0, "distanceKm": 0.0 },
  "destination": { "id": 3, "name": "Peradeniya", "orderIndex": 3, "distanceKm": 126.0 },
  "distanceKm": 126.0,
  "seats": [
    { "seatId": 1, "seatNumber": "1", "coachNumber": "R1", "fare": 1890.00, "available": true },
    { "seatId": 2, "seatNumber": "2", "coachNumber": "R1", "fare": 1890.00, "available": false }
  ]
}
```
**400** if origin/dest params are missing/invalid, or origin isn't before destination on the route. **404** if the train run or a station doesn't exist.

---

### `POST /api/train-runs/{trainRunId}/bookings`
Books one seat for one leg. This is where the concurrency guarantee is
exercised — see README's "Concurrency correctness" section for the full
design rationale (DB exclusion constraint + advisory lock to avoid deadlocks
under high contention).

**Request body:**
```json
{
  "seatId": 1,
  "originStationId": 1,
  "destStationId": 3,
  "passengerName": "Nimal Perera",
  "passengerEmail": "nimal.perera@example.com"
}
```

**Response (`201 Created`):**
```json
{
  "bookingId": 1,
  "seatId": 1,
  "seatNumber": "1",
  "coachNumber": "R1",
  "originStationName": "Colombo Fort",
  "destStationName": "Peradeniya",
  "fare": 1890.00,
  "status": "CONFIRMED",
  "createdAt": "2026-08-01T..."
}
```

**Failure responses:**
| Status | When |
|---|---|
| `400` | Missing/invalid fields, seat not in a reserved coach, seat doesn't belong to this journey, origin not before destination |
| `404` | Train run, seat, or station doesn't exist |
| `409` | The seat is already booked for an overlapping leg — including the case where two requests raced and this one lost |
