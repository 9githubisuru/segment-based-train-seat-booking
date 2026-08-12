# Frontend — Colombo Fort–Badulla Seat Booking

React + Vite. Talks to the Spring Boot backend via `VITE_API_BASE_URL`.

## Run locally (outside Docker)

```bash
npm install
cp .env.example .env   # adjust VITE_API_BASE_URL if the backend isn't on localhost:8080
npm run dev
```

Opens on http://localhost:5173.

## Design notes

The core interaction is the **route line** — an interactive, proportionally-spaced
map of all stations (spacing reflects actual distance, not just station count).
Tapping a station sets it as origin, tapping a later one sets the destination,
mirroring how you'd read a real railway route map rather than filling in two
generic dropdowns.

Seat selection renders as an actual **coach-by-coach seat grid**, with booked
seats shown as taken (not just hidden) — this is only possible because the
backend's `/availability` endpoint returns the full seat inventory with an
`available` flag, not just the free seats.

A confirmed booking renders as a **ticket stub**, echoing a real train ticket's
layout (route, seat, fare, perforated divider) rather than a generic success
toast.

## Conflict handling

If a booking attempt returns `409` (the seat was taken by a concurrent request
between when availability was fetched and when the booking was submitted),
the UI surfaces a clear message, clears the stale seat selection, and
re-fetches availability automatically — rather than a raw error or a stuck
form.
