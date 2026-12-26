CREATE TABLE divisions (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    name       VARCHAR(100) NOT NULL,
    created_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_divisions_name UNIQUE (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE sub_divisions (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    division_id BIGINT       NOT NULL,
    name        VARCHAR(100) NOT NULL,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_sub_divisions_division_name UNIQUE (division_id, name),
    CONSTRAINT fk_sub_divisions_division FOREIGN KEY (division_id) REFERENCES divisions (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE talukas (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    sub_division_id BIGINT       NOT NULL,
    name            VARCHAR(100) NOT NULL,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_talukas_sub_division_name UNIQUE (sub_division_id, name),
    CONSTRAINT fk_talukas_sub_division FOREIGN KEY (sub_division_id) REFERENCES sub_divisions (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
