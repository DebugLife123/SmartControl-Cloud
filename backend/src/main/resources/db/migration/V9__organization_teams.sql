CREATE TABLE team (
    id bigint PRIMARY KEY,
    workshop_id bigint NOT NULL REFERENCES workshop,
    name text NOT NULL,
    UNIQUE(workshop_id, name)
);
INSERT INTO team(id, workshop_id, name) VALUES
    (11, 1, 'A班组-1'), (12, 1, 'A班组-2'),
    (21, 2, 'B班组-1'), (22, 2, 'B班组-2');
ALTER TABLE device ADD COLUMN team_id bigint REFERENCES team;
UPDATE device SET team_id=CASE WHEN workshop_id=1 THEN 11 ELSE 21 END WHERE team_id IS NULL;
ALTER TABLE device ALTER COLUMN team_id SET NOT NULL;
ALTER TABLE production_order ADD COLUMN team_id bigint REFERENCES team;
UPDATE production_order SET team_id=CASE WHEN workshop_id=1 THEN 11 ELSE 21 END WHERE team_id IS NULL;
ALTER TABLE production_order ALTER COLUMN team_id SET NOT NULL;
CREATE TABLE user_factory (
    username text NOT NULL REFERENCES app_user,
    factory_id bigint NOT NULL REFERENCES factory,
    PRIMARY KEY(username, factory_id)
);
CREATE TABLE user_team (
    username text NOT NULL REFERENCES app_user,
    team_id bigint NOT NULL REFERENCES team,
    PRIMARY KEY(username, team_id)
);
ALTER TABLE app_user ADD COLUMN enabled boolean NOT NULL DEFAULT true;
INSERT INTO user_factory(username, factory_id)
SELECT DISTINCT uw.username, w.factory_id FROM user_workshop uw JOIN workshop w ON w.id=uw.workshop_id
ON CONFLICT DO NOTHING;
CREATE OR REPLACE VIEW user_authorized_team AS
SELECT username, team_id FROM user_team
UNION
SELECT uw.username, t.id FROM user_workshop uw JOIN team t ON t.workshop_id=uw.workshop_id
UNION
SELECT uf.username, t.id FROM user_factory uf JOIN workshop w ON w.factory_id=uf.factory_id JOIN team t ON t.workshop_id=w.id;
INSERT INTO app_role(code,name) VALUES
 ('PLANT_MANAGER','工厂负责人'),('TEAM_LEAD','班组长'),('OPERATOR','生产操作员')
ON CONFLICT DO NOTHING;
