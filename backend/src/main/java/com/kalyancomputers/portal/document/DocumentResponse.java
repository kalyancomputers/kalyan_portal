package com.kalyancomputers.portal.document;

import java.time.Instant;

/** @param replacedAt empty for a current document. Only the admin gets replaced ones. */
record DocumentResponse(Long id, DocumentKind kind, String name, String orderNumber, String fileName, long sizeBytes,
        Instant uploadedAt, Instant replacedAt) {

    static DocumentResponse of(Document document) {
        return new DocumentResponse(document.getId(), document.getKind(), document.getName(),
                document.getOrderNumber(), document.getFileName(), document.getSizeBytes(), document.getUploadedAt(),
                document.getReplacedAt());
    }
}
