ALTER TABLE outbox_event ADD COLUMN failures integer NOT NULL DEFAULT 0 CHECK(failures>=0);
