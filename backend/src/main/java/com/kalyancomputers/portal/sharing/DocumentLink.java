package com.kalyancomputers.portal.sharing;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** A temporary link to one document. Only the hash of its secret is stored. */
@Entity
@Table(name = "document_links")
class DocumentLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long documentId;
    private String tokenHash;
    /** Who the link is for. */
    private String note;
    private Instant validUntil;
    private boolean mayDownload;
    private int timesOpened;
    private Instant lastOpenedAt;
    private Long createdBy;
    private Instant createdAt;
    private Instant revokedAt;

    protected DocumentLink() {
    }

    DocumentLink(Long documentId, String tokenHash, String note, Instant validUntil, boolean mayDownload,
            Long createdBy, Instant createdAt) {
        this.documentId = documentId;
        this.tokenHash = tokenHash;
        this.note = note;
        this.validUntil = validUntil;
        this.mayDownload = mayDownload;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    Long getId() {
        return id;
    }

    Long getDocumentId() {
        return documentId;
    }

    String getNote() {
        return note;
    }

    Instant getValidUntil() {
        return validUntil;
    }

    boolean isMayDownload() {
        return mayDownload;
    }

    int getTimesOpened() {
        return timesOpened;
    }

    Instant getLastOpenedAt() {
        return lastOpenedAt;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    Instant getRevokedAt() {
        return revokedAt;
    }
}
