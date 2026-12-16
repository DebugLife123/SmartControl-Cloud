CREATE TABLE inspection (
    id bigint AUTO_INCREMENT PRIMARY KEY,
    sn varchar(191) NOT NULL,
    seq integer NOT NULL CHECK (seq>0),
    device_id bigint NOT NULL,
    inspector varchar(191) NOT NULL,
    passed boolean NOT NULL,
    defect text,
    prior_id bigint,
    recorded_at datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE(sn,seq),
    UNIQUE(sn,id),
    FOREIGN KEY(sn,prior_id) REFERENCES inspection(sn,id),
    CHECK ((seq=1) = (prior_id IS NULL)),
    CHECK (passed OR length(trim(defect))>0 AND defect IS NOT NULL),
    FOREIGN KEY (sn) REFERENCES board(sn),
    FOREIGN KEY (device_id) REFERENCES device(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
