package com.kalyancomputers.portal.document;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** A PDF of a project. The PDF itself is in the file storage. */
@Entity
@Table(name = "documents")
class Document {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long projectId;
    @Enumerated(EnumType.STRING)
    private DocumentKind kind;
    private String name;
    /** Only for TS and DTP orders. */
    private String orderNumber;
    private String fileName;
    private long sizeBytes;
    private String storageId;
    private Long uploadedBy;
    private Instant uploadedAt;
    private Instant replacedAt;
    private Instant removedAt;

    protected Document() {
    }

    Document(Long projectId, DocumentKind kind, String name, String orderNumber, String fileName, long sizeBytes,
            String storageId, Long uploadedBy, Instant uploadedAt) {
        this.projectId = projectId;
        this.kind = kind;
        this.name = name;
        this.orderNumber = orderNumber;
        this.fileName = fileName;
        this.sizeBytes = sizeBytes;
        this.storageId = storageId;
        this.uploadedBy = uploadedBy;
        this.uploadedAt = uploadedAt;
    }

    void markReplaced(Instant now) {
        this.replacedAt = now;
    }

    void markRemoved(Instant now) {
        this.removedAt = now;
    }

    /** Neither replaced nor removed. */
    boolean isCurrent() {
        return replacedAt == null && removedAt == null;
    }

    Long getId() {
        return id;
    }

    Long getProjectId() {
        return projectId;
    }

    DocumentKind getKind() {
        return kind;
    }

    String getName() {
        return name;
    }

    String getOrderNumber() {
        return orderNumber;
    }

    String getFileName() {
        return fileName;
    }

    long getSizeBytes() {
        return sizeBytes;
    }

    String getStorageId() {
        return storageId;
    }

    Instant getUploadedAt() {
        return uploadedAt;
    }

    Instant getReplacedAt() {
        return replacedAt;
    }

    Instant getRemovedAt() {
        return removedAt;
    }
}
