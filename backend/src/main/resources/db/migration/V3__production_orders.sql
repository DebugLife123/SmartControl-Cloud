CREATE TABLE production_order (
    code text PRIMARY KEY, batch text NOT NULL UNIQUE, workshop_id bigint NOT NULL REFERENCES workshop,
    quantity integer NOT NULL CHECK (quantity BETWEEN 1 AND 1000),
    state text NOT NULL CHECK (state IN ('DRAFT','RELEASED','RUNNING','DONE')),
    version integer NOT NULL DEFAULT 0
);
CREATE TABLE board (sn text PRIMARY KEY, order_code text NOT NULL REFERENCES production_order);
CREATE INDEX board_order_idx ON board(order_code,sn);
CREATE TABLE order_history (
    order_code text REFERENCES production_order, version integer, state text NOT NULL,
    actor text NOT NULL, recorded_at timestamptz NOT NULL DEFAULT clock_timestamp(), PRIMARY KEY(order_code,version)
);
CREATE TABLE command_receipt (
    actor text, action text, request_id uuid, payload jsonb NOT NULL, result jsonb,
    PRIMARY KEY(actor,action,request_id)
);
