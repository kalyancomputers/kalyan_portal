CREATE TABLE audit_log (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    occurred_at DATETIME(6)  NOT NULL,
    event       VARCHAR(50)  NOT NULL,
    user_id     BIGINT       NULL,
    entity_type VARCHAR(50)  NULL,
    entity_id   BIGINT       NULL,
    detail      VARCHAR(500) NULL,
    ip_address  VARCHAR(45)  NULL,
    request_id  VARCHAR(36)  NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_audit_log_user FOREIGN KEY (user_id) REFERENCES users (id),
    INDEX ix_audit_log_occurred_at (occurred_at),
    INDEX ix_audit_log_event_occurred_at (event, occurred_at),
    INDEX ix_audit_log_entity (entity_type, entity_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
