CREATE TABLE factory (
    id bigint PRIMARY KEY,
    name varchar(191) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
CREATE TABLE workshop (
    id bigint PRIMARY KEY,
    factory_id bigint NOT NULL,
    name varchar(191) NOT NULL,
    UNIQUE (factory_id, name),
    FOREIGN KEY (factory_id) REFERENCES factory(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
CREATE TABLE app_user (
    username varchar(191) PRIMARY KEY,
    password_hash varchar(191) NOT NULL,
    display_name varchar(191) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
CREATE TABLE app_role (
    code varchar(191) PRIMARY KEY,
    name varchar(191) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
CREATE TABLE user_role (
    username varchar(191),
    role_code varchar(191),
    PRIMARY KEY (username, role_code),
    FOREIGN KEY (username) REFERENCES app_user(username),
    FOREIGN KEY (role_code) REFERENCES app_role(code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
CREATE TABLE user_workshop (
    username varchar(191),
    workshop_id bigint,
    PRIMARY KEY (username, workshop_id),
    FOREIGN KEY (username) REFERENCES app_user(username),
    FOREIGN KEY (workshop_id) REFERENCES workshop(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
CREATE TABLE device (
    id bigint AUTO_INCREMENT PRIMARY KEY,
    code varchar(191) NOT NULL UNIQUE,
    name varchar(191) NOT NULL,
    workshop_id bigint NOT NULL,
    station varchar(191) NOT NULL,
    FOREIGN KEY (workshop_id) REFERENCES workshop(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
CREATE INDEX device_workshop_idx ON device(workshop_id);
