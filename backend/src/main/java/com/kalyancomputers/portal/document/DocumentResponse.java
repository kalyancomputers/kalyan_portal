package com.kalyancomputers.portal.document;

import java.time.Instant;

/** @param replacedAt and removedAt are empty for a current document. Only the admin gets the others. */
record DocumentResponse(Long id, DocumentKind kind, String name, String orderNumber, String fileName, long sizeBytes,
        Instant uploadedAt, Instant replacedAt, Instant removedAt) {

    static DocumentResponse of(Document document) {
        return new DocumentResponse(document.getId(), document.getKind(), document.getName(),
                document.getOrderNumber(), document.getFileName(), document.getSizeBytes(), document.getUploadedAt(),
                document.getReplacedAt(), document.getRemovedAt());
    }
}
