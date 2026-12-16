-- An inspection without an operation (legacy) stays unattributed. ALL spans the whole SN.
CREATE VIEW quality_events AS
SELECT o.team_id,o.workshop_id,o.batch,i.sn,i.seq,(i.passed+0) AS passed,i.defect_code,i.recorded_at,
       coalesce(op.code,'UNASSIGNED') AS operation
FROM inspection i JOIN board b ON b.sn=i.sn JOIN production_order o ON o.code=b.order_code
LEFT JOIN order_operation op ON op.id=i.operation_id;
CREATE VIEW quality_units AS
SELECT team_id,workshop_id,batch,operation,sn,
       date(min(recorded_at) + interval 8 hour) AS business_day,
       max(CASE WHEN first_seq=1 THEN passed END) AS first_pass,
       max(CASE WHEN last_seq=1 THEN passed END) AS final_pass,
       count(*)>1 AS retested
FROM (SELECT x.*,row_number() over (partition by sn,operation order by seq) first_seq,row_number() over (partition by sn,operation order by seq desc) last_seq FROM (SELECT * FROM quality_events UNION ALL SELECT team_id,workshop_id,batch,sn,seq,passed,defect_code,recorded_at,'ALL' FROM quality_events) x) ranked
GROUP BY team_id,workshop_id,batch,operation,sn;
CREATE INDEX inspection_operation_idx ON inspection(operation_id,sn,seq);
