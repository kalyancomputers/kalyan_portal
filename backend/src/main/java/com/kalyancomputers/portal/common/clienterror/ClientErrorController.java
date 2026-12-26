package com.kalyancomputers.portal.common.clienterror;

import com.kalyancomputers.portal.common.exception.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Writes errors from the browser to application.log. Works without a login, because the login page can fail too,
 * so the text is untrusted. It is a warning and not an error, so that outsiders cannot fill error.log.
 */
@RestController
class ClientErrorController {

    private static final Logger log = LoggerFactory.getLogger(ClientErrorController.class);
    private static final int MAX_BYTES = 4096;

    private final ClientErrorLimiter limiter;

    ClientErrorController(ClientErrorLimiter limiter) {
        this.limiter = limiter;
    }

    /** Reads the body itself, so that a huge report is never held in memory. */
    @PostMapping(path = "/api/client-errors", consumes = MediaType.TEXT_PLAIN_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void report(HttpServletRequest request) throws IOException {
        if (!limiter.allows(request.getRemoteAddr())) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_REPORTS", "Too many error reports.");
        }
        byte[] body = request.getInputStream().readNBytes(MAX_BYTES + 1);
        if (body.length > MAX_BYTES) {
            throw new ApiException(HttpStatus.CONTENT_TOO_LARGE, "REPORT_TOO_LARGE", "The error report is too large.");
        }
        // The log format removes line breaks and masks tokens
        log.warn("Browser error: {}", new String(body, StandardCharsets.UTF_8));
    }
}
