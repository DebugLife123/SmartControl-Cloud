CREATE TABLE defect_code (
    code varchar(191) PRIMARY KEY,
    name varchar(191) NOT NULL,
    severity varchar(191) NOT NULL CHECK(severity IN ('MINOR','MAJOR','CRITICAL')),
    enabled boolean NOT NULL DEFAULT true
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
INSERT INTO defect_code VALUES
 ('F01','温度超限','MAJOR',true),('F02','外观划伤','MINOR',true),('F03','功能无响应','CRITICAL',true)
;
ALTER TABLE inspection ADD COLUMN defect_code varchar(191), ADD FOREIGN KEY (defect_code) REFERENCES defect_code(code);
UPDATE inspection SET defect_code='F01' WHERE defect='F01' AND defect_code IS NULL;
CREATE TABLE outbox_event (
    event_id char(36) PRIMARY KEY,
    event_type varchar(191) NOT NULL,
    aggregate_id varchar(191) NOT NULL,
    payload json NOT NULL,
    status varchar(191) NOT NULL DEFAULT 'PENDING' CHECK(status IN ('PENDING','PUBLISHED','PROCESSING','DONE','DEAD')),
    attempts integer NOT NULL DEFAULT 0,
    next_attempt_at datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    last_error text,
    created_at datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    published_at datetime(6),
    processed_at datetime(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
CREATE UNIQUE INDEX outbox_aggregate_once ON outbox_event(event_type,aggregate_id);
CREATE INDEX outbox_pending_idx ON outbox_event(status,next_attempt_at);
CREATE TABLE outbox_replay_audit (
    id bigint AUTO_INCREMENT PRIMARY KEY,
    event_id char(36) NOT NULL,
    actor varchar(191) NOT NULL,
    recorded_at datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    note text,
    FOREIGN KEY (event_id) REFERENCES outbox_event(event_id),
    FOREIGN KEY (actor) REFERENCES app_user(username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
