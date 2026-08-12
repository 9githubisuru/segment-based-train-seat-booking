-- Seed data for the Colombo Fort - Badulla scenic line.
-- Distances are approximate cumulative km from Colombo Fort (public timetable figures).

INSERT INTO journeys (id, name) VALUES (1, 'Colombo Fort - Badulla');
SELECT setval('journeys_id_seq', 1);

INSERT INTO stations (journey_id, name, order_index, distance_km) VALUES
    (1, 'Colombo Fort',   0,   0.0),
    (1, 'Rambukkana',     1,  91.0),
    (1, 'Kandy',          2, 121.0),
    (1, 'Peradeniya',     3, 126.0),
    (1, 'Nawalapitiya',   4, 153.0),
    (1, 'Hatton',         5, 195.0),
    (1, 'Nanu Oya',       6, 224.0),
    (1, 'Haputale',       7, 253.0),
    (1, 'Bandarawela',    8, 265.0),
    (1, 'Ella',           9, 279.0),
    (1, 'Badulla',       10, 294.0);

-- 3 reserved coaches (this system) + 5 unreserved coaches (modelled, not bookable here)
INSERT INTO coaches (journey_id, coach_number, coach_type, seat_count, display_order) VALUES
    (1, 'R1', 'RESERVED',   40, 1),
    (1, 'R2', 'RESERVED',   40, 2),
    (1, 'R3', 'RESERVED',   40, 3),
    (1, 'U1', 'UNRESERVED', 80, 4),
    (1, 'U2', 'UNRESERVED', 80, 5),
    (1, 'U3', 'UNRESERVED', 80, 6),
    (1, 'U4', 'UNRESERVED', 80, 7),
    (1, 'U5', 'UNRESERVED', 80, 8);

-- Generate seats 1..seat_count for every coach, reserved or not (kept for completeness).
INSERT INTO seats (coach_id, seat_number)
SELECT c.id, gs::text
FROM coaches c
CROSS JOIN LATERAL generate_series(1, c.seat_count) AS gs
WHERE c.journey_id = 1;

-- One sample train run so the API/frontend has something to query against out of the box.
INSERT INTO train_runs (journey_id, run_date) VALUES (1, CURRENT_DATE + 1);
