ALTER TABLE team ADD UNIQUE(id,workshop_id);
ALTER TABLE device ADD FOREIGN KEY(team_id,workshop_id) REFERENCES team(id,workshop_id);
ALTER TABLE production_order ADD FOREIGN KEY(team_id,workshop_id) REFERENCES team(id,workshop_id);
ALTER TABLE operation_history ADD COLUMN note text;
ALTER TABLE inspection ADD COLUMN operation_id bigint, ADD FOREIGN KEY (operation_id) REFERENCES order_operation(id);
ALTER TABLE defect_code ADD COLUMN disposition varchar(191) NOT NULL DEFAULT 'REWORK';
