package com.kalyancomputers.portal.common.exception;

import org.springframework.http.HttpStatus;

/** An expected failure. The message is shown to the user. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    ApiError toError() {
        return ApiError.of(status, code, getMessage());
    }

    public String getCode() {
        return code;
    }
}
