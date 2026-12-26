-- The PDFs themselves are in Google Drive. A document is never deleted, only marked as replaced.
CREATE TABLE documents (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    project_id   BIGINT       NOT NULL,
    kind         VARCHAR(20)  NOT NULL,
    name         VARCHAR(200) NOT NULL,
    order_number VARCHAR(100) NULL,
    file_name    VARCHAR(255) NOT NULL,
    size_bytes   BIGINT       NOT NULL,
    storage_id   VARCHAR(200) NOT NULL,
    uploaded_by  BIGINT       NOT NULL,
    uploaded_at  DATETIME(6)  NOT NULL,
    replaced_at  DATETIME(6)  NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_documents_storage_id UNIQUE (storage_id),
    CONSTRAINT fk_documents_project FOREIGN KEY (project_id) REFERENCES projects (id),
    CONSTRAINT fk_documents_user FOREIGN KEY (uploaded_by) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
