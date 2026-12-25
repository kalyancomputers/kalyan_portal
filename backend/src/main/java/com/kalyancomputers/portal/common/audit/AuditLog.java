package com.kalyancomputers.portal.common.audit;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Rows are only ever added. */
@Entity
@Table(name = "audit_log")
class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Instant occurredAt;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private AuditEvent event;
    private Long userId;
    private String entityType;
    private Long entityId;
    private String detail;
    private String ipAddress;
    private String requestId;

    protected AuditLog() {
    }

    AuditLog(Instant occurredAt, AuditEvent event, Long userId, String entityType, Long entityId, String detail,
            String ipAddress, String requestId) {
        this.occurredAt = occurredAt;
        this.event = event;
        this.userId = userId;
        this.entityType = entityType;
        this.entityId = entityId;
        this.detail = detail;
        this.ipAddress = ipAddress;
        this.requestId = requestId;
    }
}
