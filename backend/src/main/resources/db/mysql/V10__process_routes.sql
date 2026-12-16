ALTER TABLE production_order ADD COLUMN route_id bigint;
CREATE TABLE process_route (
    id bigint AUTO_INCREMENT PRIMARY KEY,
    workshop_id bigint NOT NULL,
    code varchar(191) NOT NULL,
    name varchar(191) NOT NULL,
    version integer NOT NULL DEFAULT 1,
    active boolean NOT NULL DEFAULT true,
    UNIQUE(workshop_id, code, version),
    FOREIGN KEY (workshop_id) REFERENCES workshop(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
CREATE TABLE route_operation (
    id bigint AUTO_INCREMENT PRIMARY KEY,
    route_id bigint NOT NULL,
    seq integer NOT NULL CHECK(seq > 0),
    code varchar(191) NOT NULL,
    name varchar(191) NOT NULL,
    role_code varchar(191) NOT NULL,
    UNIQUE(route_id, seq),
    UNIQUE(route_id, code),
    FOREIGN KEY (route_id) REFERENCES process_route(id),
    FOREIGN KEY (role_code) REFERENCES app_role(code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
ALTER TABLE production_order ADD CONSTRAINT production_order_route_fk FOREIGN KEY(route_id) REFERENCES process_route(id);
INSERT INTO process_route(workshop_id,code,name,version) VALUES
 (1,'ROUTE-A-DEFAULT','A车间双工序测试路线',1), (2,'ROUTE-B-DEFAULT','B车间双工序测试路线',1);
INSERT INTO route_operation(route_id,seq,code,name,role_code)
SELECT r.id, v.seq, v.code, v.name, v.role_code
FROM process_route r JOIN (SELECT 1 seq,'FUNCTION_TEST' code,'功能测试' name,'OPERATOR' role_code UNION ALL SELECT 2,'QUALITY_CHECK','质量复核','QUALITY') v;
UPDATE production_order o JOIN process_route r ON r.workshop_id=o.workshop_id SET o.route_id=r.id WHERE r.code=CASE WHEN o.workshop_id=1 THEN 'ROUTE-A-DEFAULT' ELSE 'ROUTE-B-DEFAULT' END;
CREATE TABLE order_operation (
    id bigint AUTO_INCREMENT PRIMARY KEY,
    order_code varchar(191) NOT NULL,
    route_operation_id bigint NOT NULL,
    seq integer NOT NULL,
    code varchar(191) NOT NULL,
    name varchar(191) NOT NULL,
    role_code varchar(191) NOT NULL,
    state varchar(191) NOT NULL DEFAULT 'WAITING' CHECK(state IN ('WAITING','RUNNING','WAITING_INSPECTION','PAUSED','REWORK','COMPLETED')),
    version integer NOT NULL DEFAULT 0,
    started_at datetime(6),
    completed_at datetime(6),
    UNIQUE(order_code,seq),
    UNIQUE(order_code,code),
    FOREIGN KEY (order_code) REFERENCES production_order(code),
    FOREIGN KEY (route_operation_id) REFERENCES route_operation(id),
    FOREIGN KEY (role_code) REFERENCES app_role(code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
CREATE TABLE operation_history (
    order_code varchar(191) NOT NULL,
    operation_id bigint NOT NULL,
    version integer NOT NULL,
    state varchar(191) NOT NULL,
    action varchar(191) NOT NULL,
    actor varchar(191) NOT NULL,
    recorded_at datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY(operation_id,version),
    FOREIGN KEY (order_code) REFERENCES production_order(code),
    FOREIGN KEY (operation_id) REFERENCES order_operation(id),
    FOREIGN KEY (actor) REFERENCES app_user(username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
INSERT INTO order_operation(order_code,route_operation_id,seq,code,name,role_code,state)
SELECT o.code, ro.id, ro.seq, ro.code, ro.name, ro.role_code,
       CASE WHEN ro.seq=1 THEN 'COMPLETED' ELSE 'RUNNING' END
FROM production_order o JOIN route_operation ro ON ro.route_id=o.route_id
WHERE o.code='WO-A-001';
