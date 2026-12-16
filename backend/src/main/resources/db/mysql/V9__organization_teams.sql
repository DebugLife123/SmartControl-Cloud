CREATE TABLE team (
    id bigint PRIMARY KEY,
    workshop_id bigint NOT NULL,
    name varchar(191) NOT NULL,
    UNIQUE(workshop_id, name),
    FOREIGN KEY (workshop_id) REFERENCES workshop(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
INSERT INTO team(id, workshop_id, name) VALUES
    (11, 1, 'A班组-1'), (12, 1, 'A班组-2'),
    (21, 2, 'B班组-1'), (22, 2, 'B班组-2');
ALTER TABLE device ADD COLUMN team_id bigint, ADD FOREIGN KEY (team_id) REFERENCES team(id);
UPDATE device SET team_id=CASE WHEN workshop_id=1 THEN 11 ELSE 21 END WHERE team_id IS NULL;
ALTER TABLE device MODIFY team_id bigint NOT NULL;
ALTER TABLE production_order ADD COLUMN team_id bigint, ADD FOREIGN KEY (team_id) REFERENCES team(id);
UPDATE production_order SET team_id=CASE WHEN workshop_id=1 THEN 11 ELSE 21 END WHERE team_id IS NULL;
ALTER TABLE production_order MODIFY team_id bigint NOT NULL;
CREATE TABLE user_factory (
    username varchar(191) NOT NULL,
    factory_id bigint NOT NULL,
    PRIMARY KEY(username, factory_id),
    FOREIGN KEY (username) REFERENCES app_user(username),
    FOREIGN KEY (factory_id) REFERENCES factory(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
CREATE TABLE user_team (
    username varchar(191) NOT NULL,
    team_id bigint NOT NULL,
    PRIMARY KEY(username, team_id),
    FOREIGN KEY (username) REFERENCES app_user(username),
    FOREIGN KEY (team_id) REFERENCES team(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
ALTER TABLE app_user ADD COLUMN enabled boolean NOT NULL DEFAULT true;

CREATE OR REPLACE VIEW user_authorized_team AS
SELECT username, team_id FROM user_team
UNION
SELECT uw.username, t.id FROM user_workshop uw JOIN team t ON t.workshop_id=uw.workshop_id
UNION
SELECT uf.username, t.id FROM user_factory uf JOIN workshop w ON w.factory_id=uf.factory_id JOIN team t ON t.workshop_id=w.id;
INSERT INTO app_role(code,name) VALUES
 ('PLANT_MANAGER','工厂负责人'),('TEAM_LEAD','班组长'),('OPERATOR','生产操作员')
;
