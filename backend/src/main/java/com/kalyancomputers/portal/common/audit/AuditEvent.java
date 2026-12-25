package com.kalyancomputers.portal.common.audit;

public enum AuditEvent {
    LOGIN_SUCCEEDED,
    LOGIN_FAILED,
    LOGOUT,
    REFRESH_TOKEN_REUSED,
    PASSWORD_CHANGED,
    PASSWORD_CHANGE_FAILED,
    ADMIN_CREATED,
    ADMIN_PASSWORD_RESET
}
