ALTER TABLE users
    ADD COLUMN designation VARCHAR(100) NULL AFTER full_name;

-- What a government officer may see. Each row names exactly one place and covers everything under it.
CREATE TABLE officer_areas (
    id              BIGINT NOT NULL AUTO_INCREMENT,
    user_id         BIGINT NOT NULL,
    division_id     BIGINT NULL,
    sub_division_id BIGINT NULL,
    taluka_id       BIGINT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_officer_areas_division     UNIQUE (user_id, division_id),
    CONSTRAINT uk_officer_areas_sub_division UNIQUE (user_id, sub_division_id),
    CONSTRAINT uk_officer_areas_taluka       UNIQUE (user_id, taluka_id),
    CONSTRAINT fk_officer_areas_user         FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_officer_areas_division     FOREIGN KEY (division_id) REFERENCES divisions (id),
    CONSTRAINT fk_officer_areas_sub_division FOREIGN KEY (sub_division_id) REFERENCES sub_divisions (id),
    CONSTRAINT fk_officer_areas_taluka       FOREIGN KEY (taluka_id) REFERENCES talukas (id),
    CONSTRAINT ck_officer_areas_one_place CHECK (
        (division_id IS NOT NULL) + (sub_division_id IS NOT NULL) + (taluka_id IS NOT NULL) = 1)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
