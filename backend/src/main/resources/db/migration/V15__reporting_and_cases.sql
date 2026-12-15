CREATE TABLE daily_report (
 team_id bigint REFERENCES team, business_day date, kind text, version int NOT NULL DEFAULT 1,
 generated_at timestamptz NOT NULL DEFAULT now(), payload jsonb, status text NOT NULL,
 PRIMARY KEY(team_id,business_day,kind)
);
CREATE TABLE report_run (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,team_id bigint REFERENCES team,business_day date,
 status text NOT NULL,detail text,recorded_at timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE case_feedback (
 username text REFERENCES app_user,ticket_id bigint REFERENCES repair_ticket,case_id bigint REFERENCES repair_ticket,
 adopted boolean NOT NULL,updated_at timestamptz NOT NULL DEFAULT now(),PRIMARY KEY(username,ticket_id,case_id)
);
CREATE VIEW confirmed_case AS
 SELECT t.id,d.team_id,d.model_code,a.kind,t.closed_at,t.cause,t.treatment
 FROM repair_ticket t JOIN device_alarm a ON a.id=t.alarm_id JOIN device d ON d.id=a.device_id
 WHERE t.state='CLOSED' AND length(trim(t.cause))>0 AND length(trim(t.treatment))>0
 AND EXISTS(SELECT FROM repair_history h WHERE h.ticket_id=t.id AND h.version=t.version AND h.action='APPROVE');
CREATE INDEX closed_case_idx ON repair_ticket(closed_at DESC) WHERE state='CLOSED';
CREATE VIEW authorized_quality AS SELECT u.*,g.username FROM quality_units u JOIN user_authorized_team g ON g.team_id=u.team_id;
