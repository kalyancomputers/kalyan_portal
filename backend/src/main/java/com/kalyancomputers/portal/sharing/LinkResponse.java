package com.kalyancomputers.portal.sharing;

import java.time.Instant;

/** For the admin's list. The link itself cannot be shown again. */
record LinkResponse(Long id, Long documentId, String note, Instant validUntil, boolean mayDownload, int timesOpened,
        Instant lastOpenedAt, Instant createdAt, Instant revokedAt) {

    static LinkResponse of(DocumentLink link) {
        return new LinkResponse(link.getId(), link.getDocumentId(), link.getNote(), link.getValidUntil(),
                link.isMayDownload(), link.getTimesOpened(), link.getLastOpenedAt(), link.getCreatedAt(),
                link.getRevokedAt());
    }
}
