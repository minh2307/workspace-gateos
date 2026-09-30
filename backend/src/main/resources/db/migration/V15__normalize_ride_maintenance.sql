-- The codebase historically mapped two maintenance models to this table.
-- The REST maintenance contract uses start/end timestamps; legacy scheduled_date is optional.
ALTER TABLE ride_maintenances MODIFY scheduled_date DATE NULL;
