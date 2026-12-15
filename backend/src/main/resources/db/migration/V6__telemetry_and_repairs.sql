CREATE TABLE telemetry_event (
    device_id bigint REFERENCES device, event_id uuid, seq bigint NOT NULL,
    measured_at timestamptz NOT NULL, temperature numeric NOT NULL, late boolean NOT NULL,
    PRIMARY KEY(device_id,event_id)
);
CREATE INDEX telemetry_seq ON telemetry_event(device_id,seq DESC);
CREATE TABLE device_alarm (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY, device_id bigint NOT NULL REFERENCES device,
    kind text NOT NULL DEFAULT 'TEMPERATURE', opened_at timestamptz NOT NULL,
    opening_value numeric NOT NULL, sample_count integer NOT NULL DEFAULT 1,
    recovered_at timestamptz, recovery_value numeric
);
CREATE UNIQUE INDEX one_active_alarm ON device_alarm(device_id,kind) WHERE recovered_at IS NULL;
CREATE TABLE repair_ticket (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY, alarm_id bigint NOT NULL UNIQUE REFERENCES device_alarm,
    state text NOT NULL DEFAULT 'WAITING' CHECK(state IN ('WAITING','WORKING','REVIEW','CLOSED')),
    assignee text REFERENCES app_user, cause text, treatment text, closed_at timestamptz, version integer NOT NULL DEFAULT 0
);
CREATE TABLE repair_history (
    ticket_id bigint REFERENCES repair_ticket, version integer, action text NOT NULL, actor text REFERENCES app_user,
    recorded_at timestamptz NOT NULL DEFAULT clock_timestamp(), note text, cause text, treatment text,
    PRIMARY KEY(ticket_id,version)
);
