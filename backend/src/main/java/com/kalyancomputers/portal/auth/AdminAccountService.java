package com.kalyancomputers.portal.auth;

import com.kalyancomputers.portal.common.audit.AuditEvent;
import com.kalyancomputers.portal.common.audit.AuditService;
import com.kalyancomputers.portal.user.Role;
import com.kalyancomputers.portal.user.User;
import com.kalyancomputers.portal.user.UserRepository;
import java.time.Clock;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Used only by AdminCommand on the server itself. Must never be reachable through the API. */
@Service
@Transactional
public class AdminAccountService {

    static final String USERNAME = "kc";

    private static final Logger securityLog = LoggerFactory.getLogger("portal.security");
    private static final String SOURCE = "command line";

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;
    private final Clock clock;

    AdminAccountService(UserRepository users, RefreshTokenRepository refreshTokens, PasswordEncoder passwordEncoder,
            AuditService audit, Clock clock) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
        this.clock = clock;
    }

    /** Returns the reason why the first admin cannot be created, if there is one. */
    @Transactional(readOnly = true)
    public Optional<String> findReasonCreateIsRefused() {
        if (users.existsByRole(Role.ADMIN)) {
            return Optional.of("An admin already exists.");
        }
        return users.existsByUsername(USERNAME)
                ? Optional.of("The username " + USERNAME + " is already taken.") : Optional.empty();
    }

    @Transactional(readOnly = true)
    public Optional<String> findReasonResetIsRefused() {
        return users.existsByUsernameAndRole(USERNAME, Role.ADMIN)
                ? Optional.empty() : Optional.of("There is no admin " + USERNAME + ". Use --create-admin first.");
    }

    public void create(String fullName, String password) {
        throwIfRefused(findReasonCreateIsRefused());
        requireAllowed(password);
        User admin = users.save(new User(USERNAME, passwordEncoder.encode(password), fullName, Role.ADMIN));
        audit.record(AuditEvent.ADMIN_CREATED, admin.getId(), "USER", admin.getId(), SOURCE);
        securityLog.info("ADMIN_CREATED userId={}", admin.getId());
    }

    public void resetPassword(String password) {
        throwIfRefused(findReasonResetIsRefused());
        requireAllowed(password);
        User admin = users.findByUsernameForUpdate(USERNAME).orElseThrow();
        admin.changePassword(passwordEncoder.encode(password));
        refreshTokens.revokeAllLogins(admin.getId(), clock.instant());
        audit.record(AuditEvent.ADMIN_PASSWORD_RESET, admin.getId(), "USER", admin.getId(), SOURCE);
        securityLog.warn("ADMIN_PASSWORD_RESET userId={}", admin.getId());
    }

    private static void throwIfRefused(Optional<String> refusalReason) {
        refusalReason.ifPresent(reason -> {
            throw new IllegalStateException(reason);
        });
    }

    private static void requireAllowed(String password) {
        if (!PasswordRules.allows(password)) {
            throw new IllegalArgumentException(PasswordRules.MESSAGE);
        }
    }
}
