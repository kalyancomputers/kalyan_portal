package com.kalyancomputers.portal.auth;

import com.kalyancomputers.portal.common.audit.AuditEvent;
import com.kalyancomputers.portal.common.audit.AuditService;
import com.kalyancomputers.portal.common.exception.ApiException;
import com.kalyancomputers.portal.common.logging.LogContext;
import com.kalyancomputers.portal.common.security.CurrentUser;
import com.kalyancomputers.portal.user.User;
import com.kalyancomputers.portal.user.UserRepository;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** ApiException does not roll back: the audit row and the revoked tokens of a refused request must be saved. */
@Service
@Transactional(noRollbackFor = ApiException.class)
class AuthService {

    private static final Logger securityLog = LoggerFactory.getLogger("portal.security");
    private static final Logger userLog = LoggerFactory.getLogger("com.kalyancomputers.portal.user.password");
    private static final int BCRYPT_MAX_BYTES = 72;
    private static final String USER = "USER";

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokenRepository;
    private final RefreshTokens refreshTokens;
    private final AccessTokens accessTokens;
    private final LoginThrottle throttle;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;
    private final AuthProperties properties;
    private final String unknownUserHash;

    AuthService(UserRepository users, RefreshTokenRepository refreshTokenRepository, RefreshTokens refreshTokens,
            AccessTokens accessTokens, LoginThrottle throttle, PasswordEncoder passwordEncoder, AuditService audit,
            AuthProperties properties) {
        this.users = users;
        this.refreshTokenRepository = refreshTokenRepository;
        this.refreshTokens = refreshTokens;
        this.accessTokens = accessTokens;
        this.throttle = throttle;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
        this.properties = properties;
        this.unknownUserHash = passwordEncoder.encode("no user has this password");
    }

    record Session(LoginResponse response, RefreshTokens.Issued refreshToken) {
    }

    Session login(LoginRequest request) {
        Optional<User> found = users.findByUsernameForUpdate(request.username());
        // By ID when possible: MySQL treats "kc", "KC" and accented variants as the same username
        String key = found.map(user -> "login:" + user.getId())
                .orElseGet(() -> "login:?" + request.username().toLowerCase(Locale.ROOT));
        Long userId = found.map(User::getId).orElse(null);
        if (!throttle.tryAttempt(key)) {
            securityLog.warn("LOGIN_BLOCKED userId={} ip={}", userId, LogContext.ip());
            throw tooManyAttempts();
        }
        // Always one BCrypt check, so the response time does not show whether the username exists
        boolean passwordMatches = passwordEncoder.matches(request.password(),
                found.map(User::getPasswordHash).orElse(unknownUserHash));
        if (found.isEmpty() || !passwordMatches || !found.get().isEnabled()) {
            // The typed username is not recorded: it is sometimes a password entered in the wrong field
            String reason = found.isEmpty() ? "unknown username" : passwordMatches ? "user disabled" : "wrong password";
            audit.record(AuditEvent.LOGIN_FAILED, userId, USER, userId, reason);
            securityLog.warn("LOGIN_FAILED userId={} ip={} reason={}", userId, LogContext.ip(), reason);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Wrong username or password.");
        }
        User user = found.get();
        throttle.succeeded(key);
        LogContext.setUser(user.getUsername());
        RefreshTokens.Issued refreshToken = refreshTokens.startLogin(userId);
        audit.record(AuditEvent.LOGIN_SUCCEEDED, userId, USER, userId, "");
        securityLog.info("LOGIN_SUCCEEDED userId={} ip={}", userId, LogContext.ip());
        return session(user, refreshToken);
    }

    Session refresh(String tokenValue) {
        RefreshToken token = Optional.ofNullable(tokenValue).flatMap(refreshTokens::find)
                .orElseThrow(() -> loginEnded("unknown token"));
        User user = users.findByIdForUpdate(token.getUserId()).orElseThrow(() -> loginEnded("unknown user"));
        LogContext.setUser(user.getUsername());
        if (!token.getExpiresAt().isAfter(refreshTokens.now())) {
            throw loginEnded("expired");
        }
        if (!user.isEnabled()) {
            refreshTokenRepository.revokeAllLogins(user.getId(), refreshTokens.now());
            throw loginEnded("user disabled");
        }
        if (refreshTokenRepository.markUsed(token.getId(), refreshTokens.now()) == 0) {
            // Used twice: either the user or a thief holds an old copy. End the login for both.
            if (refreshTokenRepository.revokeLogin(token.getFamilyId(), refreshTokens.now()) > 0) {
                audit.record(AuditEvent.REFRESH_TOKEN_REUSED, user.getId(), USER, user.getId(), "login ended");
                securityLog.warn("REFRESH_REUSED userId={} ip={}", user.getId(), LogContext.ip());
            }
            throw loginEnded("already used or logged out");
        }
        return session(user, refreshTokens.continueLogin(token));
    }

    void logout(String tokenValue) {
        Optional.ofNullable(tokenValue).flatMap(refreshTokens::find).ifPresent(token -> {
            // Same lock order as refresh, so a refresh at the same moment cannot keep the login alive
            users.findByIdForUpdate(token.getUserId()).ifPresent(user -> LogContext.setUser(user.getUsername()));
            if (refreshTokenRepository.revokeLogin(token.getFamilyId(), refreshTokens.now()) > 0) {
                audit.record(AuditEvent.LOGOUT, token.getUserId(), USER, token.getUserId(), "");
                securityLog.info("LOGOUT userId={} ip={}", token.getUserId(), LogContext.ip());
            }
        });
    }

    void changePassword(CurrentUser currentUser, ChangePasswordRequest request) {
        User user = users.findByIdForUpdate(currentUser.id()).orElseThrow();
        String key = "password:" + user.getId();
        if (!throttle.tryAttempt(key)) {
            securityLog.warn("PASSWORD_CHANGE_BLOCKED userId={} ip={}", user.getId(), LogContext.ip());
            throw tooManyAttempts();
        }
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            audit.record(AuditEvent.PASSWORD_CHANGE_FAILED, user.getId(), USER, user.getId(), "wrong password");
            securityLog.warn("PASSWORD_CHANGE_FAILED userId={} ip={}", user.getId(), LogContext.ip());
            throw badRequest("WRONG_PASSWORD", "The current password is wrong.");
        }
        throttle.succeeded(key);
        if (request.newPassword().equals(request.currentPassword())) {
            throw badRequest("PASSWORD_UNCHANGED", "Choose a password different from the current one.");
        }
        if (request.newPassword().getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            throw badRequest("PASSWORD_TOO_LONG", "The new password is too long.");
        }
        user.changePassword(passwordEncoder.encode(request.newPassword()));
        refreshTokenRepository.revokeAllLogins(user.getId(), refreshTokens.now());
        audit.record(AuditEvent.PASSWORD_CHANGED, user.getId(), USER, user.getId(), "all logins ended");
        securityLog.info("PASSWORD_CHANGED userId={} ip={}", user.getId(), LogContext.ip());
        userLog.info("User {} changed their own password", user.getId());
    }

    private Session session(User user, RefreshTokens.Issued refreshToken) {
        return new Session(new LoginResponse(accessTokens.issue(user, refreshToken.familyId()),
                properties.accessTokenTtl().toSeconds(), UserResponse.of(user)), refreshToken);
    }

    private static ApiException loginEnded(String reason) {
        securityLog.info("REFRESH_REFUSED ip={} reason={}", LogContext.ip(), reason);
        return new ApiException(HttpStatus.UNAUTHORIZED, "LOGIN_ENDED", "Please log in again.");
    }

    private static ApiException tooManyAttempts() {
        return new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_ATTEMPTS",
                "Too many failed attempts. Try again in 15 minutes.");
    }

    private static ApiException badRequest(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }
}
