package com.kalyancomputers.portal.common.audit;

import com.kalyancomputers.portal.common.logging.LogContext;
import com.kalyancomputers.portal.common.logging.LogText;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Records important operations in the audit_log table and in audit.log. */
@Service
public class AuditService {

    private static final Logger auditLog = LoggerFactory.getLogger("portal.audit");
    private static final int MAX_DETAIL = 500;

    private final AuditLogRepository repository;
    private final Clock clock;

    AuditService(AuditLogRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /**
     * Joins the caller's transaction, so the operation and its audit row are saved together or not at all.
     * Never put passwords, tokens or other secrets in the detail.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(AuditEvent event, Long userId, String entityType, Long entityId, String detail) {
        String safeDetail = LogText.clean(detail);
        if (safeDetail.length() > MAX_DETAIL) {
            safeDetail = safeDetail.substring(0, MAX_DETAIL);
        }
        repository.save(new AuditLog(clock.instant().truncatedTo(ChronoUnit.MICROS), event, userId, entityType,
                entityId, safeDetail, LogContext.ip(), LogContext.requestId()));
        auditLog.info("{} userId={} entity={}:{} ip={} detail={}",
                event, userId, entityType, entityId, LogContext.ip(), safeDetail);
    }
}
