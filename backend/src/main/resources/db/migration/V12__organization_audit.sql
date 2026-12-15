CREATE TABLE audit_event (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 actor text NOT NULL REFERENCES app_user,
 event_type text NOT NULL,
 target text NOT NULL,
 detail text,
 recorded_at timestamptz NOT NULL DEFAULT clock_timestamp()
);
