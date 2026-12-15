INSERT INTO production_order VALUES ('WO-A-001','BATCH-A-001',1,10,'RUNNING',2);
INSERT INTO board SELECT 'SN-A-'||lpad(n::text,3,'0'),'WO-A-001' FROM generate_series(1,10) n;
INSERT INTO order_history VALUES
('WO-A-001',0,'DRAFT','planner.a','2026-12-15 08:30+08'),
('WO-A-001',1,'RELEASED','planner.a','2026-12-15 08:35+08'),
('WO-A-001',2,'RUNNING','planner.a','2026-12-15 08:40+08');
INSERT INTO inspection(sn,seq,device_id,inspector,passed,defect,recorded_at)
SELECT b.sn,1,d.id,'quality.a',b.sn<>'SN-A-010',CASE WHEN b.sn='SN-A-010' THEN 'F01' END,'2026-12-15 09:10+08'
FROM board b JOIN device d ON d.code='A01' WHERE b.order_code='WO-A-001';
INSERT INTO inspection(sn,seq,device_id,inspector,passed,prior_id,recorded_at)
SELECT sn,2,device_id,'quality.a',true,id,'2026-12-15 09:25+08' FROM inspection WHERE sn='SN-A-010' AND seq=1;
