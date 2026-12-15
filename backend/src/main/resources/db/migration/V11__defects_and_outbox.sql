CREATE TABLE defect_code (
    code text PRIMARY KEY,
    name text NOT NULL,
    severity text NOT NULL CHECK(severity IN ('MINOR','MAJOR','CRITICAL')),
    enabled boolean NOT NULL DEFAULT true
);
INSERT INTO defect_code VALUES
 ('F01','温度超限','MAJOR',true),('F02','外观划伤','MINOR',true),('F03','功能无响应','CRITICAL',true)
ON CONFLICT DO NOTHING;
ALTER TABLE inspection ADD COLUMN defect_code text REFERENCES defect_code;
UPDATE inspection SET defect_code='F01' WHERE defect='F01' AND defect_code IS NULL;
CREATE TABLE outbox_event (
    event_id uuid PRIMARY KEY,
    event_type text NOT NULL,
    aggregate_id text NOT NULL,
    payload jsonb NOT NULL,
    status text NOT NULL DEFAULT 'PENDING' CHECK(status IN ('PENDING','PUBLISHED','PROCESSING','DONE','DEAD')),
    attempts integer NOT NULL DEFAULT 0,
    next_attempt_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    last_error text,
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    published_at timestamptz,
    processed_at timestamptz
);
CREATE UNIQUE INDEX outbox_aggregate_once ON outbox_event(event_type,aggregate_id);
CREATE INDEX outbox_pending_idx ON outbox_event(status,next_attempt_at);
CREATE TABLE outbox_replay_audit (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    event_id uuid NOT NULL REFERENCES outbox_event,
    actor text NOT NULL REFERENCES app_user,
    recorded_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    note text
);
