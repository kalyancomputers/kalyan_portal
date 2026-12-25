package com.kalyancomputers.portal.common.logging;

import org.slf4j.MDC;

/** Values attached to every log line of the current request. */
public final class LogContext {

    /** Also a request attribute, because the web server builds its error responses after the log context is gone. */
    public static final String REQUEST_ID = "requestId";
    private static final String USER = "user";
    private static final String IP = "ip";

    private LogContext() {
    }

    static void start(String requestId, String ip) {
        MDC.put(REQUEST_ID, requestId);
        MDC.put(IP, ip);
    }

    public static void setUser(String username) {
        MDC.put(USER, LogText.clean(username));
    }

    public static String requestId() {
        return MDC.get(REQUEST_ID);
    }

    public static String ip() {
        return MDC.get(IP);
    }
}
