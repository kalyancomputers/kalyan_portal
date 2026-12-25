package com.kalyancomputers.portal.auth;

import com.kalyancomputers.portal.common.exception.ApiException;
import com.kalyancomputers.portal.common.security.CurrentUser;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.time.Clock;
import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
class AuthController {

    static final String REFRESH_COOKIE = "refresh_token";

    private final AuthService service;
    private final AuthProperties properties;
    private final Clock clock;

    AuthController(AuthService service, AuthProperties properties, Clock clock) {
        this.service = service;
        this.properties = properties;
        this.clock = clock;
    }

    @PostMapping("/login")
    LoginResponse login(@Valid @RequestBody LoginRequest request, HttpServletResponse response) {
        return send(service.login(request), response);
    }

    @PostMapping("/refresh")
    LoginResponse refresh(@CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken,
            HttpServletResponse response) {
        try {
            return send(service.refresh(refreshToken), response);
        } catch (ApiException e) {
            clearCookie(response);
            throw e;
        }
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(@CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken,
            HttpServletResponse response) {
        service.logout(refreshToken);
        clearCookie(response);
    }

    @GetMapping("/me")
    UserResponse me(@AuthenticationPrincipal CurrentUser user) {
        return UserResponse.of(user);
    }

    /** Ends every login of the user, this one included. */
    @PostMapping("/change-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changePassword(@AuthenticationPrincipal CurrentUser user, @Valid @RequestBody ChangePasswordRequest request,
            HttpServletResponse response) {
        service.changePassword(user, request);
        clearCookie(response);
    }

    private LoginResponse send(AuthService.Session session, HttpServletResponse response) {
        setCookie(response, session.refreshToken().value(),
                Duration.between(clock.instant(), session.refreshToken().expiresAt()));
        return session.response();
    }

    private void clearCookie(HttpServletResponse response) {
        setCookie(response, "", Duration.ZERO);
    }

    private void setCookie(HttpServletResponse response, String value, Duration maxAge) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)
                .secure(properties.cookieSecure())
                .sameSite("Strict")
                .path("/api/auth")
                .maxAge(maxAge)
                .build().toString());
    }
}
