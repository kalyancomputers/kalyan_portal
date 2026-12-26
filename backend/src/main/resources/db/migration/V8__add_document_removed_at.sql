-- Set when the admin deletes a document that was added on the Documents screen. The PDF is kept.
ALTER TABLE documents
    ADD COLUMN removed_at DATETIME(6) NULL;
