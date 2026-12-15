-- V9 copied workshop grants into user_factory; a workshop is NOT a plant grant.
DELETE FROM user_factory f WHERE EXISTS (SELECT FROM user_workshop uw JOIN workshop w ON w.id=uw.workshop_id WHERE uw.username=f.username AND w.factory_id=f.factory_id);
INSERT INTO user_factory SELECT DISTINCT uw.username,w.factory_id FROM user_workshop uw JOIN workshop w ON w.id=uw.workshop_id JOIN user_role ur ON ur.username=uw.username WHERE ur.role_code='ADMIN' ON CONFLICT DO NOTHING;
ALTER TABLE team ADD UNIQUE(id,workshop_id);
ALTER TABLE device ADD FOREIGN KEY(team_id,workshop_id) REFERENCES team(id,workshop_id);
ALTER TABLE production_order ADD FOREIGN KEY(team_id,workshop_id) REFERENCES team(id,workshop_id);
ALTER TABLE operation_history ADD COLUMN note text;
ALTER TABLE inspection ADD COLUMN operation_id bigint REFERENCES order_operation;
ALTER TABLE defect_code ADD COLUMN disposition text NOT NULL DEFAULT 'REWORK';
