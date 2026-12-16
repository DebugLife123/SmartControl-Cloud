CREATE TABLE audit_event (
    id bigint AUTO_INCREMENT PRIMARY KEY,
    actor varchar(191) NOT NULL,
    event_type varchar(191) NOT NULL,
    target varchar(191) NOT NULL,
    detail text,
    recorded_at datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    FOREIGN KEY (actor) REFERENCES app_user(username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
