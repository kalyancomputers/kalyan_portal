package com.kalyancomputers.portal.common.logging;

import com.kalyancomputers.portal.common.exception.ApiError;
import com.kalyancomputers.portal.common.exception.ApiErrorWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Runs before everything else: gives the request an ID and writes one line to request.log. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLogFilter extends OncePerRequestFilter {

    public static final String REQUEST_ID_HEADER = "X-Request-Id";

    private static final Logger log = LoggerFactory.getLogger(RequestLogFilter.class);
    private static final Logger requestLog = LoggerFactory.getLogger("portal.request");

    private final ApiErrorWriter errorWriter;

    RequestLogFilter(ApiErrorWriter errorWriter) {
        this.errorWriter = errorWriter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException {
        long start = System.nanoTime();
        // Always generated here: an ID sent by the client could be forged
        String requestId = UUID.randomUUID().toString();
        LogContext.start(requestId, request.getRemoteAddr());
        request.setAttribute(LogContext.REQUEST_ID, requestId);
        response.setHeader(REQUEST_ID_HEADER, requestId);
        try {
            chain.doFilter(request, response);
        } catch (Exception e) {
            log.error("Unhandled error", e);
            if (!response.isCommitted()) {
                errorWriter.write(response, ApiError.of(HttpStatus.INTERNAL_SERVER_ERROR));
            }
        } finally {
            // No query string: it can hold personal data or tokens
            requestLog.info("{} {} {} {}ms", request.getMethod(), LogText.clean(request.getRequestURI()),
                    response.getStatus(), TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
            MDC.clear();
        }
    }
}
