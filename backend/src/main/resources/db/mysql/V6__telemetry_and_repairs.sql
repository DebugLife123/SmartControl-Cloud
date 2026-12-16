CREATE TABLE telemetry_event (
    device_id bigint,
    event_id char(36),
    seq bigint NOT NULL,
    measured_at datetime(6) NOT NULL,
    temperature decimal(24,8) NOT NULL,
    late boolean NOT NULL,
    PRIMARY KEY(device_id,event_id),
    FOREIGN KEY (device_id) REFERENCES device(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
CREATE INDEX telemetry_seq ON telemetry_event(device_id,seq DESC);
CREATE TABLE device_alarm (
    id bigint AUTO_INCREMENT PRIMARY KEY,
    device_id bigint NOT NULL,
    kind varchar(191) NOT NULL DEFAULT 'TEMPERATURE',
    opened_at datetime(6) NOT NULL,
    opening_value decimal(24,8) NOT NULL,
    sample_count integer NOT NULL DEFAULT 1,
    recovered_at datetime(6),
    recovery_value decimal(24,8),
    FOREIGN KEY (device_id) REFERENCES device(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
ALTER TABLE device_alarm ADD active_slot tinyint GENERATED ALWAYS AS (IF(recovered_at IS NULL,1,NULL)) STORED, ADD UNIQUE KEY one_active_alarm(device_id,kind,active_slot);
CREATE TABLE repair_ticket (
    id bigint AUTO_INCREMENT PRIMARY KEY,
    alarm_id bigint NOT NULL UNIQUE,
    state varchar(191) NOT NULL DEFAULT 'WAITING' CHECK(state IN ('WAITING','WORKING','REVIEW','CLOSED')),
    assignee varchar(191),
    cause text,
    treatment text,
    closed_at datetime(6),
    version integer NOT NULL DEFAULT 0,
    FOREIGN KEY (alarm_id) REFERENCES device_alarm(id),
    FOREIGN KEY (assignee) REFERENCES app_user(username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
CREATE TABLE repair_history (
    ticket_id bigint,
    version integer,
    action varchar(191) NOT NULL,
    actor varchar(191),
    recorded_at datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    note text,
    cause text,
    treatment text,
    PRIMARY KEY(ticket_id,version),
    FOREIGN KEY (ticket_id) REFERENCES repair_ticket(id),
    FOREIGN KEY (actor) REFERENCES app_user(username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
