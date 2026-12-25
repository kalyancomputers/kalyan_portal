package com.kalyancomputers.portal.common.exception;

import com.kalyancomputers.portal.common.logging.LogContext;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

/** The body of every error response. */
public record ApiError(int status, String code, String message, String requestId, Map<String, String> fieldErrors) {

    public static ApiError of(HttpStatusCode status) {
        HttpStatus known = HttpStatus.resolve(status.value());
        String code = known == null ? "ERROR" : known.name();
        String message = switch (status.value()) {
            case 400 -> "The request is not valid.";
            case 401 -> "Please log in.";
            case 403 -> "You do not have permission to do this.";
            case 404 -> "Not found.";
            default -> status.is5xxServerError()
                    ? "Something went wrong. Please try again."
                    : "The request could not be processed.";
        };
        return of(status, code, message);
    }

    public static ApiError of(HttpStatusCode status, String code, String message) {
        return new ApiError(status.value(), code, message, LogContext.requestId(), Map.of());
    }

    public ApiError withFieldErrors(Map<String, String> errors) {
        return new ApiError(status, code, message, requestId, errors);
    }
}
