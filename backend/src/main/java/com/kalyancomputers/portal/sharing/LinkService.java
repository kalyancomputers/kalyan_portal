package com.kalyancomputers.portal.sharing;

import com.kalyancomputers.portal.common.audit.AuditEvent;
import com.kalyancomputers.portal.common.audit.AuditService;
import com.kalyancomputers.portal.common.exception.ApiException;
import com.kalyancomputers.portal.common.logging.LogContext;
import com.kalyancomputers.portal.common.security.CurrentUser;
import com.kalyancomputers.portal.common.security.SecretTokens;
import com.kalyancomputers.portal.common.storage.StorageException;
import com.kalyancomputers.portal.document.SharedDocuments;
import com.kalyancomputers.portal.document.SharedDocuments.SharedDocument;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A link opens one document until its time is over, it is revoked, or the document cannot be shared any more.
 * All of this is checked at every opening. The secret of a link is never logged or stored.
 */
@Service
class LinkService {

    private static final Logger log = LoggerFactory.getLogger(LinkService.class);
    private static final Duration LONGEST = Duration.ofDays(7);
    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    private final DocumentLinkRepository links;
    private final SharedDocuments documents;
    private final OpeningLimiter limiter;
    private final AuditService audit;
    private final Clock clock;

    LinkService(DocumentLinkRepository links, SharedDocuments documents, OpeningLimiter limiter, AuditService audit,
            Clock clock) {
        this.links = links;
        this.documents = documents;
        this.limiter = limiter;
        this.audit = audit;
        this.clock = clock;
    }

    /** The newest first. */
    List<LinkResponse> findAll() {
        return links.findAllByOrderByIdDesc().stream().map(LinkResponse::of).toList();
    }

    @Transactional
    NewLinkResponse create(NewLinkRequest request, CurrentUser admin) {
        Instant now = clock.instant();
        Instant validUntil = request.validUntil().atZone(INDIA).toInstant();
        if (!validUntil.isAfter(now)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "TIME_IN_THE_PAST", "This time is already over.");
        }
        if (validUntil.isAfter(now.plus(LONGEST))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "TIME_TOO_LONG", "A link can be valid for 7 days at most.");
        }
        SharedDocument document = documents.checkMayBeShared(request.documentId(), admin);
        String token = SecretTokens.create();
        DocumentLink link = links.save(new DocumentLink(document.id(), SecretTokens.hash(token), request.note(),
                validUntil, request.mayDownload(), admin.id(), now));
        String detail = "%s %s, until %s, %s, for %s".formatted(document.projectCode(), document.name(),
                request.validUntil(), request.mayDownload() ? "view and download" : "view only", request.note());
        audit.record(AuditEvent.LINK_CREATED, admin.id(), "LINK", link.getId(), detail);
        log.info("{} id={} document={} {}", AuditEvent.LINK_CREATED, link.getId(), document.id(), detail);
        return new NewLinkResponse(token);
    }

    @Transactional
    void revoke(Long id, CurrentUser admin) {
        DocumentLink link = links.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND",
                "This link does not exist."));
        if (links.revoke(id, clock.instant()) == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_REVOKED", "This link is already revoked.");
        }
        audit.record(AuditEvent.LINK_REVOKED, admin.id(), "LINK", id, "for " + link.getNote());
        log.info("{} id={} document={}", AuditEvent.LINK_REVOKED, id, link.getDocumentId());
    }

    SharedDocumentResponse describe(String token) {
        DocumentLink link = findValid(token);
        SharedDocument document = documents.findShared(link.getDocumentId()).orElseThrow(unavailable(link));
        return new SharedDocumentResponse(document.name(), link.getValidUntil(), link.isMayDownload(),
                link.isMayDownload() ? document.fileName() : null);
    }

    byte[] read(String token) {
        DocumentLink link = findValid(token);
        if (!limiter.allows(link.getId())) {
            throw refused(link, HttpStatus.TOO_MANY_REQUESTS, "OPENED_TOO_OFTEN",
                    "This link was opened too often. Wait a minute and try again.");
        }
        byte[] content;
        try {
            content = documents.readShared(link.getDocumentId()).orElseThrow(unavailable(link));
        } catch (StorageException e) {
            // Its message is written for the admin
            log.warn("LINK_FAILED id={} {}", link.getId(), e.getMessage());
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "TRY_LATER",
                    "The document cannot be loaded at the moment. Please try again later.");
        }
        links.countOpening(link.getId(), clock.instant());
        log.info("LINK_OPENED id={} document={} ip={}", link.getId(), link.getDocumentId(), LogContext.ip());
        return content;
    }

    private DocumentLink findValid(String token) {
        DocumentLink link = links.findByTokenHash(SecretTokens.hash(token)).orElseThrow(() -> {
            log.info("LINK_REFUSED unknown ip={}", LogContext.ip());
            return new ApiException(HttpStatus.NOT_FOUND, "LINK_NOT_VALID",
                    "This link is not valid. Check that you copied all of it.");
        });
        if (link.getRevokedAt() != null) {
            throw refused(link, HttpStatus.GONE, "LINK_REVOKED", "This link was revoked by Kalyan Computers.");
        }
        if (!clock.instant().isBefore(link.getValidUntil())) {
            throw refused(link, HttpStatus.GONE, "LINK_EXPIRED",
                    "This link has expired. Ask Kalyan Computers for a new one.");
        }
        return link;
    }

    private static Supplier<ApiException> unavailable(DocumentLink link) {
        return () -> refused(link, HttpStatus.GONE, "DOCUMENT_UNAVAILABLE", "This document is no longer available.");
    }

    private static ApiException refused(DocumentLink link, HttpStatus status, String code, String message) {
        log.info("LINK_REFUSED id={} {} ip={}", link.getId(), code, LogContext.ip());
        return new ApiException(status, code, message);
    }
}
