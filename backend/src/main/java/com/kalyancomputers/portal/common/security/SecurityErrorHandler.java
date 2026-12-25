package com.kalyancomputers.portal.common.security;

import com.kalyancomputers.portal.common.exception.ApiError;
import com.kalyancomputers.portal.common.exception.ApiErrorWriter;
import com.kalyancomputers.portal.common.logging.LogContext;
import com.kalyancomputers.portal.common.logging.LogText;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/** Answers 401 and 403 as JSON and writes them to security.log. */
@Component
class SecurityErrorHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    private static final Logger securityLog = LoggerFactory.getLogger("portal.security");

    private final ApiErrorWriter errorWriter;

    SecurityErrorHandler(ApiErrorWriter errorWriter) {
        this.errorWriter = errorWriter;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException e)
            throws IOException {
        // Only the type: the message can describe the token
        securityLog.info("UNAUTHENTICATED {} {} ip={} reason={}", request.getMethod(),
                LogText.clean(request.getRequestURI()), LogContext.ip(), e.getClass().getSimpleName());
        errorWriter.write(response, ApiError.of(HttpStatus.UNAUTHORIZED));
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException e)
            throws IOException {
        securityLog.warn("ACCESS_DENIED {} {} ip={}", request.getMethod(), LogText.clean(request.getRequestURI()),
                LogContext.ip());
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        boolean mustChangePassword = authentication != null
                && authentication.getPrincipal() instanceof CurrentUser user && user.mustChangePassword();
        errorWriter.write(response, mustChangePassword
                ? ApiError.of(HttpStatus.FORBIDDEN, PortalAuthentication.PASSWORD_CHANGE_REQUIRED,
                        "Please change your temporary password first.")
                : ApiError.of(HttpStatus.FORBIDDEN));
    }
}
