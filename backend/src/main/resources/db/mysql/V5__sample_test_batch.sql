INSERT INTO production_order VALUES ('WO-A-001','BATCH-A-001',1,10,'RUNNING',2);
INSERT INTO board VALUES ('SN-A-001','WO-A-001'),('SN-A-002','WO-A-001'),('SN-A-003','WO-A-001'),('SN-A-004','WO-A-001'),('SN-A-005','WO-A-001'),('SN-A-006','WO-A-001'),('SN-A-007','WO-A-001'),('SN-A-008','WO-A-001'),('SN-A-009','WO-A-001'),('SN-A-010','WO-A-001');
INSERT INTO order_history VALUES
('WO-A-001',0,'DRAFT','planner.a','2026-12-15 00:30:00'),
('WO-A-001',1,'RELEASED','planner.a','2026-12-15 00:35:00'),
('WO-A-001',2,'RUNNING','planner.a','2026-12-15 00:40:00');
INSERT INTO inspection(sn,seq,device_id,inspector,passed,defect,recorded_at)
SELECT b.sn,1,d.id,'quality.a',b.sn<>'SN-A-010',CASE WHEN b.sn='SN-A-010' THEN 'F01' END,'2026-12-15 01:10:00'
FROM board b JOIN device d ON d.code='A01' WHERE b.order_code='WO-A-001';
INSERT INTO inspection(sn,seq,device_id,inspector,passed,prior_id,recorded_at)
SELECT sn,2,device_id,'quality.a',true,id,'2026-12-15 01:25:00' FROM inspection WHERE sn='SN-A-010' AND seq=1;
