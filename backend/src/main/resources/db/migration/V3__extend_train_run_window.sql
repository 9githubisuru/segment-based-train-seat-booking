-- The original seed (V2) only inserted a single train_run row
-- (CURRENT_DATE + 1), which drifts stale the day after the DB is first
-- initialized. Seed a rolling window of future dates instead so the demo
-- data stays usable for the lifetime of this assignment without needing
-- manual re-seeding. (In a real system this would be a scheduled job that
-- creates each day's run in advance, not a one-off migration.)

INSERT INTO train_runs (journey_id, run_date)
SELECT 1, CURRENT_DATE + day_offset
FROM generate_series(0, 60) AS day_offset
ON CONFLICT (journey_id, run_date) DO NOTHING;
