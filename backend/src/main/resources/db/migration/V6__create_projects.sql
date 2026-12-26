-- The last number given out per year, so that a project ID is never used twice.
CREATE TABLE project_numbers (
    project_year INT NOT NULL,
    last_number  INT NOT NULL,
    PRIMARY KEY (project_year)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE projects (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    code        VARCHAR(20)  NOT NULL,
    name        VARCHAR(200) NOT NULL,
    taluka_id   BIGINT       NOT NULL,
    engineer_id BIGINT       NULL,
    archived    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_projects_code UNIQUE (code),
    CONSTRAINT fk_projects_taluka FOREIGN KEY (taluka_id) REFERENCES talukas (id),
    CONSTRAINT fk_projects_engineer FOREIGN KEY (engineer_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- One row per submitted stage. No row means not submitted.
CREATE TABLE project_stages (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    project_id   BIGINT      NOT NULL,
    stage        VARCHAR(20) NOT NULL,
    done_on      DATE        NOT NULL,
    submitted_by BIGINT      NOT NULL,
    submitted_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_project_stages_stage UNIQUE (project_id, stage),
    CONSTRAINT fk_project_stages_project FOREIGN KEY (project_id) REFERENCES projects (id),
    CONSTRAINT fk_project_stages_user FOREIGN KEY (submitted_by) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- Expected days, counted from the stage before.
CREATE TABLE stage_timelines (
    stage         VARCHAR(20) NOT NULL,
    expected_days INT         NOT NULL,
    PRIMARY KEY (stage)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

INSERT INTO stage_timelines (stage, expected_days)
VALUES ('SURVEY', 15), ('SOFT_COPY', 30), ('HARD_COPY', 15), ('TS_ORDER', 30), ('COURIER', 7), ('RECEIVED', 10);
