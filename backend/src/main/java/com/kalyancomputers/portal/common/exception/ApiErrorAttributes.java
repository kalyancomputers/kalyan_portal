package com.kalyancomputers.portal.common.exception;

import com.kalyancomputers.portal.common.logging.LogContext;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.web.error.ErrorAttributeOptions;
import org.springframework.boot.webmvc.error.DefaultErrorAttributes;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.WebRequest;

/** Gives errors raised by the web server itself the same body as ApiError. */
@Component
public class ApiErrorAttributes extends DefaultErrorAttributes {

    @Override
    public Map<String, Object> getErrorAttributes(WebRequest request, ErrorAttributeOptions options) {
        int status = (int) super.getErrorAttributes(request, options).getOrDefault("status", 500);
        ApiError error = ApiError.of(HttpStatusCode.valueOf(status));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", error.status());
        body.put("code", error.code());
        body.put("message", error.message());
        body.put("requestId", request.getAttribute(LogContext.REQUEST_ID, WebRequest.SCOPE_REQUEST));
        body.put("fieldErrors", error.fieldErrors());
        return body;
    }
}
