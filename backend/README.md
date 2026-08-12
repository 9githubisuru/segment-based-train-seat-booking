# Segment-Based Train Seat Booking — Colombo Fort–Badulla Line

A booking system that lets a single reserved seat be sold independently for
multiple, non-overlapping legs of the same journey (e.g. Colombo Fort→Kandy
to one passenger, Kandy→Badulla to another, on the same physical seat).

> **Status:** Backend and frontend both complete and integrated. See
> [Roadmap](#roadmap) for the full breakdown.

## Quick start

```bash
docker-compose up --build
```

Once running:
- **Frontend**: http://localhost:5173 — pick origin/destination on the route
  line, pick a seat, book it.
- API: http://localhost:8080/api/health — should return
  `{"status":"UP","journeysSeeded":1}` once Flyway migrations + seed data
  have applied.
- Postgres: exposed on `localhost:5432` (`booking_app` / `booking_app` /
  `train_booking`) if you want to inspect the schema directly.

No local Java/Maven install is required — the Dockerfile builds the app
inside a Maven container. If you want to run it outside Docker, you'll need
JDK 21 + Maven, and a local Postgres 16 instance matching the env vars in
`docker-compose.yml`.

## Architecture

- **Spring Boot 3 / Java 21** — REST API (`src/`)
- **PostgreSQL 16** — schema owned entirely by **Flyway** migrations
  (`src/main/resources/db/migration`); Hibernate is set to `ddl-auto: validate`
  and never generates schema.
- **React + Vite** (`frontend/`) — interactive route-line origin/destination
  picker, full coach seat-map, ticket-styled booking flow. Served via nginx
  in the `web` Docker service.

## Project structure

```
train-booking/
├── src/                    Spring Boot backend (Java)
├── frontend/                React + Vite frontend
│   └── README.md            Frontend-specific setup + design notes
├── docs/
│   ├── API_AND_LIBRARIES.md         Full endpoint reference + library rationale
│   └── Tech_Stack_and_API_Reference.docx   Same content, Word format
├── scripts/
│   └── test-concurrency.ps1  Manual concurrency demo against a running stack
├── docker-compose.yml        db + api + web, one-command startup
├── Dockerfile                Backend build
└── README.md                 This file
```

## Data model

```
Journey (e.g. "Colombo Fort - Badulla")
 └─ Station (ordered stop, 0-based order_index, cumulative distance_km)
 └─ Coach (RESERVED | UNRESERVED, belongs to a Journey)
     └─ Seat (physical seat within a Coach)
 └─ TrainRun (one calendar-date departure of a Journey)
     └─ Booking (one seat, one leg, one TrainRun)
```

Coaches, seats, and stations are all just rows — adding a coach or extending
the route to new stations is a data change, not a code change.

`TrainRun` is deliberately separate from `Journey`: availability is scoped to
a specific date's departure, so a seat becomes fully bookable again on a
different day without touching or archiving historical bookings.

## The core design decision: modelling segment occupancy

A seat isn't modelled as occupied/free (boolean). It's modelled as a set of
interval bookings along the route. A `Booking` stores `origin_index` and
`dest_index` — the 0-based station positions the passenger travels between.
Availability for a requested leg `[a, b)` is: *does any CONFIRMED booking on
this seat, for this train run, have an overlapping range?*

Two ranges `[a,b)` and `[c,d)` overlap iff `a < d AND c < b`. Adjacent legs
(Colombo→Kandy and Kandy→Badulla, i.e. `[0,2)` and `[2,10)`) do **not**
overlap, so the same seat can be sold to both passengers — this is the whole
point of the system.

**Why plain integer indices instead of a Postgres range type or a bitmask?**
- A bitmask-per-seat (one bit per segment) is faster but caps route length at
  the integer width used and is harder to extend when stations are inserted
  into an existing route. Rejected for extensibility.
- Postgres range types (`int4range`) are used, but only inside the exclusion
  constraint (see below) via a computed expression — the columns themselves
  stay as plain `INT`, so Hibernate/JPA never has to understand a Postgres-native
  type. This keeps the ORM mapping simple while still getting range-overlap
  semantics where it matters.

## Concurrency correctness: how double-booking is actually prevented

This is the part most likely to break under a naive implementation, so it's
worth being explicit about the failure mode and the fix.

**The naive approach** — check availability with a `SELECT`, then `INSERT` if
free — is inherently racy. Two concurrent requests can both run the
availability check before either commits its write, and both see the seat as
free. This is a classic check-then-act race and application-level "is it
free?" logic cannot close it on its own, no matter how careful the service
code is, because the check and the write are two separate statements.

**The fix used here**: a PostgreSQL `EXCLUDE` constraint
(`V1__init_schema.sql`, `no_overlapping_confirmed_bookings`):

```sql
CONSTRAINT no_overlapping_confirmed_bookings
    EXCLUDE USING gist (
        seat_id WITH =,
        train_run_id WITH =,
        int4range(origin_index, dest_index) WITH &&
    ) WHERE (status = 'CONFIRMED')
```

This makes it **physically impossible** for the database to hold two
CONFIRMED bookings on the same seat/run whose ranges overlap — checked
atomically by Postgres as part of the `INSERT`, regardless of how many
transactions are racing. The database is the single source of truth for
this invariant, not the application.

Practically, this means the booking service (tomorrow's work) doesn't need
row-locking gymnastics to be correct: it attempts the `INSERT`, and if the
seat/leg was taken by a concurrent request, Postgres raises a unique/exclusion
violation (`23P01`), which the service translates to an HTTP `409 Conflict`.
The availability query (`BookingRepository.findAvailableSeatIds`) exists
purely to give the *UI* a fast, mostly-accurate list of what to show —
it is not what guarantees correctness, and the code says so in a comment
at the point where that could be misread.

`btree_gist` is enabled because GIST indexes (needed for the range overlap
operator `&&`) don't support equality out of the box for non-range columns
like `seat_id`; the extension adds that support.

### Addendum: a deadlock under high concurrency, and the fix

Load-testing `BookingConcurrencyTest` with several simultaneous requests
against the *same* seat surfaced a real Postgres behaviour: concurrent
`INSERT`s that are all checked against the same GiST-backed exclusion
constraint can deadlock (SQLState `40P01`) while Postgres locks index
entries to perform the overlap check. This is documented Postgres behaviour
for `EXCLUDE` constraints under concurrent writes, not a bug in the schema.

Importantly, it's a **liveness** issue, not a **correctness** one — a
deadlock just means Postgres's deadlock detector aborts one of the two
transactions, so double-booking still can't happen either way. But an
aborted-by-deadlock request should surface to the client as a clean "seat
unavailable, try again," not a raw exception.

Fix: `BookingService.createBooking` now takes a Postgres **transaction-scoped
advisory lock** (`pg_advisory_xact_lock(seat_id)`) before attempting the
insert. This serializes concurrent booking attempts on the *same seat* -
they queue instead of colliding inside the GiST index - while leaving
attempts on *different* seats fully concurrent, since the lock is scoped per
seat id. `CannotAcquireLockException` is also caught as a defensive
safety-net and mapped to the same 409 outcome as an exclusion-constraint
violation, in case a deadlock ever slips through regardless.

## Fare calculation

Distance-based: `fare = (dest.distance_km - origin.distance_km) * rate_per_km`,
with a configurable minimum fare floor. Both values are environment-overridable
(`RESERVED_RATE_PER_KM`, `MINIMUM_FARE` — see `FareProperties` /
`application.yml`), not hardcoded into logic, so the department can adjust
pricing without a code change.

## Roadmap

- [x] Project scaffold, Docker Compose, Flyway migrations
- [x] Schema + exclusion constraint for overlap-safe bookings
- [x] JPA entities + repositories, including the availability read query
- [x] Seed data for the real Colombo Fort–Badulla line (11 stations, 3 reserved + 5 unreserved coaches), seeded across a rolling 60-day window
- [x] Fare calculation service (configurable rate/km + minimum fare floor)
- [x] Booking service (transactional insert, constraint-violation → 409 translation)
- [x] REST controllers: journeys/stations, availability, create booking
- [x] Concurrency correctness: DB exclusion constraint + advisory lock to avoid
      deadlocks under high same-seat contention (see addendum above)
- [x] Concurrency test (Testcontainers + real Postgres): N concurrent requests
      for the same seat/leg → exactly 1 success, N-1 clean 409s; adjacent
      non-overlapping legs on the same seat both succeed
- [x] Manual concurrency demo script (`scripts/test-concurrency.ps1`) for
      testing against a live `docker-compose` stack without Maven/Testcontainers
- [x] React frontend: interactive route line for origin/destination, full
      seat-map view (available + already-booked), ticket-styled booking flow,
      clean 409 handling with automatic availability refresh
- [x] Extra credit: seat map visualization + clear conflict handling, both
      built into core UX rather than bolted on (see `frontend/README.md`)
- [ ] Possible further extra credit: admin occupancy/revenue view (not built —
      out of scope for the remaining time budget)

## API endpoints (current)

```
GET  /api/journeys
GET  /api/journeys/{journeyId}/stations
GET  /api/journeys/{journeyId}/train-runs?date=YYYY-MM-DD   (defaults to soonest upcoming run)
GET  /api/train-runs/{trainRunId}/availability?originStationId=&destStationId=
POST /api/train-runs/{trainRunId}/bookings
       body: { seatId, originStationId, destStationId, passengerName, passengerEmail }
GET  /api/health
```

Full request/response shapes, status codes, and the rationale for every
library used: see [`docs/API_AND_LIBRARIES.md`](docs/API_AND_LIBRARIES.md)
(also available as a Word doc for submission purposes).

## Testing

### Automated (JUnit + Testcontainers)

Requires a local Maven install (no wrapper is committed) and Docker running,
since the concurrency test spins up a real Postgres container via
Testcontainers (needs internet access the first time, to pull the
`postgres:16-alpine` image):

```bash
mvn test
```

If the forked test JVM crashes on Windows before tests run, it's almost
always Testcontainers failing to reach Docker or the Ryuk resource-reaper
misbehaving — confirm Docker Desktop is running (`docker ps`), and if it
still fails, try:
```powershell
$env:TESTCONTAINERS_RYUK_DISABLED = "true"
mvn test
```

### Manual concurrency demo (no Maven/Testcontainers needed)

Against an already-running `docker-compose` stack, `scripts/test-concurrency.ps1`
fires several concurrent booking requests at the same seat/leg and reports
how many succeeded vs. were cleanly rejected:

```powershell
docker-compose up --build   # in one terminal, leave running
cd scripts
.\test-concurrency.ps1 -TrainRunId 1 -SeatId 1 -OriginStationId 1 -DestStationId 3 -Attempts 8
```

Expected: exactly 1 success (`201`), the rest rejected (`409`).

## Known limitations (by design, for scope)

- Unreserved coaches are modelled in the schema for completeness but are not
  bookable through this system (matches the brief — they're FCFS, no seat
  assignment).
- No authentication/payments — out of scope for this assignment.
- No cancellation/refund flow yet (bookings can be soft-cancelled via
  `status`, but there's no endpoint for it yet).
