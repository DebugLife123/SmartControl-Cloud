ALTER TABLE outbox_event ADD COLUMN failures integer NOT NULL DEFAULT 0 CHECK(failures>=0);
-- An inspection without an operation (legacy) stays unattributed. ALL spans the whole SN.
CREATE VIEW quality_events AS
SELECT o.team_id,o.workshop_id,o.batch,i.sn,i.seq,i.passed,i.defect_code,i.recorded_at,
       coalesce(op.code,'UNASSIGNED') AS operation
FROM inspection i JOIN board b ON b.sn=i.sn JOIN production_order o ON o.code=b.order_code
LEFT JOIN order_operation op ON op.id=i.operation_id;
CREATE VIEW quality_units AS
SELECT team_id,workshop_id,batch,operation,sn,
       (min(recorded_at) AT TIME ZONE 'Asia/Shanghai')::date AS business_day,
       (array_agg(passed ORDER BY seq))[1] AS first_pass,
       (array_agg(passed ORDER BY seq DESC))[1] AS final_pass,
       count(*)>1 AS retested
FROM (SELECT * FROM quality_events UNION ALL SELECT team_id,workshop_id,batch,sn,seq,passed,defect_code,recorded_at,'ALL' FROM quality_events) x
GROUP BY team_id,workshop_id,batch,operation,sn;
CREATE INDEX inspection_operation_idx ON inspection(operation_id,sn,seq);
