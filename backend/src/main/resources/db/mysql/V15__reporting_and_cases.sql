CREATE TABLE daily_report (
    team_id bigint,
    business_day date,
    kind varchar(191),
    version int NOT NULL DEFAULT 1,
    generated_at datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    payload json,
    status varchar(191) NOT NULL,
    PRIMARY KEY(team_id,business_day,kind),
    FOREIGN KEY (team_id) REFERENCES team(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
CREATE TABLE report_run (
    id bigint AUTO_INCREMENT PRIMARY KEY,
    team_id bigint,
    business_day date,
    status varchar(191) NOT NULL,
    detail text,
    recorded_at datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    FOREIGN KEY (team_id) REFERENCES team(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
CREATE TABLE case_feedback (
    username varchar(191),
    ticket_id bigint,
    case_id bigint,
    adopted boolean NOT NULL,
    updated_at datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY(username,ticket_id,case_id),
    FOREIGN KEY (username) REFERENCES app_user(username),
    FOREIGN KEY (ticket_id) REFERENCES repair_ticket(id),
    FOREIGN KEY (case_id) REFERENCES repair_ticket(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
CREATE VIEW confirmed_case AS
 SELECT t.id,d.team_id,d.model_code,a.kind,t.closed_at,t.cause,t.treatment
 FROM repair_ticket t JOIN device_alarm a ON a.id=t.alarm_id JOIN device d ON d.id=a.device_id
 WHERE t.state='CLOSED' AND length(trim(t.cause))>0 AND length(trim(t.treatment))>0
 AND EXISTS(SELECT 1 FROM repair_history h WHERE h.ticket_id=t.id AND h.version=t.version AND h.action='APPROVE');
CREATE INDEX closed_case_idx ON repair_ticket(state,closed_at DESC);
CREATE SQL SECURITY DEFINER VIEW authorized_quality AS SELECT u.*,g.username FROM quality_units u JOIN user_authorized_team g ON g.team_id=u.team_id;
