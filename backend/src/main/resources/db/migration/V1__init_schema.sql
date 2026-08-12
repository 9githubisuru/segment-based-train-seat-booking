-- Required for the EXCLUDE constraint below: GIST indexes only support equality
-- comparisons on non-range types (seat_id, train_run_id) via the btree_gist extension.
CREATE EXTENSION IF NOT EXISTS btree_gist;

-- ============================================================
-- Journey: a named route, e.g. "Colombo Fort - Badulla"
-- ============================================================
CREATE TABLE journeys (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(200) NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- ============================================================
-- Station: an ordered stop on a journey. order_index defines the
-- sequence (0-based) and is what segment math is built on -
-- station names/positions can change without touching booking logic.
-- ============================================================
CREATE TABLE stations (
    id              BIGSERIAL PRIMARY KEY,
    journey_id      BIGINT NOT NULL REFERENCES journeys(id) ON DELETE CASCADE,
    name            VARCHAR(200) NOT NULL,
    order_index     INT NOT NULL,
    distance_km     NUMERIC(7,2) NOT NULL, -- cumulative distance from journey origin, for fare calc
    CONSTRAINT uq_station_journey_order UNIQUE (journey_id, order_index),
    CONSTRAINT chk_order_index_nonneg CHECK (order_index >= 0),
    CONSTRAINT chk_distance_nonneg CHECK (distance_km >= 0)
);

-- ============================================================
-- Coach: reserved coaches have assigned seats; unreserved coaches
-- are out of scope for this booking system (first-come-first-served,
-- no seat map) but are modelled for completeness / future capacity planning.
-- ============================================================
CREATE TABLE coaches (
    id              BIGSERIAL PRIMARY KEY,
    journey_id      BIGINT NOT NULL REFERENCES journeys(id) ON DELETE CASCADE,
    coach_number    VARCHAR(10) NOT NULL,
    coach_type      VARCHAR(20) NOT NULL CHECK (coach_type IN ('RESERVED', 'UNRESERVED')),
    seat_count      INT NOT NULL CHECK (seat_count > 0),
    display_order   INT NOT NULL,
    CONSTRAINT uq_coach_journey_number UNIQUE (journey_id, coach_number)
);

-- ============================================================
-- Seat: a physical, bookable seat within a reserved coach.
-- ============================================================
CREATE TABLE seats (
    id              BIGSERIAL PRIMARY KEY,
    coach_id        BIGINT NOT NULL REFERENCES coaches(id) ON DELETE CASCADE,
    seat_number      VARCHAR(10) NOT NULL,
    CONSTRAINT uq_seat_coach_number UNIQUE (coach_id, seat_number)
);

-- ============================================================
-- TrainRun: one physical departure of a journey on a specific date.
-- Availability is scoped to a run, not to the journey template -
-- this is what lets the same physical seat be booked again on a
-- different day without ever touching historical bookings.
-- ============================================================
CREATE TABLE train_runs (
    id              BIGSERIAL PRIMARY KEY,
    journey_id      BIGINT NOT NULL REFERENCES journeys(id) ON DELETE CASCADE,
    run_date        DATE NOT NULL,
    CONSTRAINT uq_run_journey_date UNIQUE (journey_id, run_date)
);

-- ============================================================
-- Booking: one passenger's reservation of one seat for one leg
-- (origin_index -> dest_index) of one specific train run.
--
-- origin_index/dest_index are denormalised copies of the relevant
-- station's order_index at booking time, purely so the exclusion
-- constraint below can do integer-range math without a join.
-- ============================================================
CREATE TABLE bookings (
    id                  BIGSERIAL PRIMARY KEY,
    seat_id             BIGINT NOT NULL REFERENCES seats(id),
    train_run_id        BIGINT NOT NULL REFERENCES train_runs(id),
    origin_station_id   BIGINT NOT NULL REFERENCES stations(id),
    dest_station_id     BIGINT NOT NULL REFERENCES stations(id),
    origin_index        INT NOT NULL,
    dest_index          INT NOT NULL,
    status              VARCHAR(20) NOT NULL DEFAULT 'CONFIRMED'
                            CHECK (status IN ('CONFIRMED', 'CANCELLED')),
    fare                NUMERIC(10,2) NOT NULL CHECK (fare >= 0),
    passenger_name      VARCHAR(200) NOT NULL,
    passenger_email     VARCHAR(200),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT chk_leg_direction CHECK (origin_index < dest_index),

    -- The correctness guarantee for concurrent bookings: Postgres will refuse
    -- to commit any INSERT whose (seat, run, [origin_index, dest_index)) range
    -- overlaps an existing CONFIRMED booking for that same seat and run - even
    -- under concurrent transactions. This is enforced by the database itself,
    -- not by an application-level check-then-write, so it can't be raced.
    CONSTRAINT no_overlapping_confirmed_bookings
        EXCLUDE USING gist (
            seat_id WITH =,
            train_run_id WITH =,
            int4range(origin_index, dest_index) WITH &&
        ) WHERE (status = 'CONFIRMED')
);

CREATE INDEX idx_bookings_train_run ON bookings(train_run_id);
CREATE INDEX idx_bookings_seat ON bookings(seat_id, train_run_id) WHERE status = 'CONFIRMED';
CREATE INDEX idx_stations_journey ON stations(journey_id, order_index);
CREATE INDEX idx_coaches_journey ON coaches(journey_id, display_order);
CREATE INDEX idx_seats_coach ON seats(coach_id);
