-- Temporary links for people without a login. The link itself is not stored, only the hash of its secret.
CREATE TABLE document_links (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    document_id    BIGINT       NOT NULL,
    token_hash     VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    note           VARCHAR(200) NOT NULL,
    valid_until    DATETIME(6)  NOT NULL,
    may_download   BOOLEAN      NOT NULL,
    times_opened   INT          NOT NULL DEFAULT 0,
    last_opened_at DATETIME(6)  NULL,
    created_by     BIGINT       NOT NULL,
    created_at     DATETIME(6)  NOT NULL,
    revoked_at     DATETIME(6)  NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_document_links_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_document_links_document FOREIGN KEY (document_id) REFERENCES documents (id),
    CONSTRAINT fk_document_links_user FOREIGN KEY (created_by) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
