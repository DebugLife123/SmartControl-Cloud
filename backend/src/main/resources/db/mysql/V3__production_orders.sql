CREATE TABLE production_order (
    code varchar(191) PRIMARY KEY,
    batch varchar(191) NOT NULL UNIQUE,
    workshop_id bigint NOT NULL,
    quantity integer NOT NULL CHECK (quantity BETWEEN 1 AND 1000),
    state varchar(191) NOT NULL CHECK (state IN ('DRAFT','RELEASED','RUNNING','DONE')),
    version integer NOT NULL DEFAULT 0,
    FOREIGN KEY (workshop_id) REFERENCES workshop(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
CREATE TABLE board (
    sn varchar(191) PRIMARY KEY,
    order_code varchar(191) NOT NULL,
    FOREIGN KEY (order_code) REFERENCES production_order(code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
CREATE INDEX board_order_idx ON board(order_code,sn);
CREATE TABLE order_history (
    order_code varchar(191),
    version integer,
    state varchar(191) NOT NULL,
    actor varchar(191) NOT NULL,
    recorded_at datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY(order_code,version),
    FOREIGN KEY (order_code) REFERENCES production_order(code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
CREATE TABLE command_receipt (
    actor varchar(191),
    action varchar(191),
    request_id char(36),
    payload json NOT NULL,
    result json,
    PRIMARY KEY(actor,action,request_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
