ALTER TABLE production_order ADD COLUMN route_id bigint;
CREATE TABLE process_route (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    workshop_id bigint NOT NULL REFERENCES workshop,
    code text NOT NULL,
    name text NOT NULL,
    version integer NOT NULL DEFAULT 1,
    active boolean NOT NULL DEFAULT true,
    UNIQUE(workshop_id, code, version)
);
CREATE TABLE route_operation (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    route_id bigint NOT NULL REFERENCES process_route,
    seq integer NOT NULL CHECK(seq > 0),
    code text NOT NULL,
    name text NOT NULL,
    role_code text NOT NULL REFERENCES app_role,
    UNIQUE(route_id, seq), UNIQUE(route_id, code)
);
ALTER TABLE production_order ADD CONSTRAINT production_order_route_fk FOREIGN KEY(route_id) REFERENCES process_route;
INSERT INTO process_route(workshop_id,code,name,version) VALUES
 (1,'ROUTE-A-DEFAULT','A车间双工序测试路线',1), (2,'ROUTE-B-DEFAULT','B车间双工序测试路线',1);
INSERT INTO route_operation(route_id,seq,code,name,role_code)
SELECT r.id, v.seq, v.code, v.name, v.role_code
FROM process_route r CROSS JOIN (VALUES
 (1,'FUNCTION_TEST','功能测试','OPERATOR'),
 (2,'QUALITY_CHECK','质量复核','QUALITY')
) v(seq,code,name,role_code);
UPDATE production_order o SET route_id=r.id FROM process_route r WHERE r.workshop_id=o.workshop_id AND r.code=CASE WHEN o.workshop_id=1 THEN 'ROUTE-A-DEFAULT' ELSE 'ROUTE-B-DEFAULT' END;
CREATE TABLE order_operation (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_code text NOT NULL REFERENCES production_order,
    route_operation_id bigint NOT NULL REFERENCES route_operation,
    seq integer NOT NULL,
    code text NOT NULL,
    name text NOT NULL,
    role_code text NOT NULL REFERENCES app_role,
    state text NOT NULL DEFAULT 'WAITING' CHECK(state IN ('WAITING','RUNNING','WAITING_INSPECTION','PAUSED','REWORK','COMPLETED')),
    version integer NOT NULL DEFAULT 0,
    started_at timestamptz,
    completed_at timestamptz,
    UNIQUE(order_code,seq), UNIQUE(order_code,code)
);
CREATE TABLE operation_history (
    order_code text NOT NULL REFERENCES production_order,
    operation_id bigint NOT NULL REFERENCES order_operation,
    version integer NOT NULL,
    state text NOT NULL,
    action text NOT NULL,
    actor text NOT NULL REFERENCES app_user,
    recorded_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    PRIMARY KEY(operation_id,version)
);
INSERT INTO order_operation(order_code,route_operation_id,seq,code,name,role_code,state)
SELECT o.code, ro.id, ro.seq, ro.code, ro.name, ro.role_code,
       CASE WHEN ro.seq=1 THEN 'COMPLETED' ELSE 'RUNNING' END
FROM production_order o JOIN route_operation ro ON ro.route_id=o.route_id
WHERE o.code='WO-A-001';
