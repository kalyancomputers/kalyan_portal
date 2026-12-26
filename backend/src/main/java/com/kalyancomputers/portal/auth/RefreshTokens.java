package com.kalyancomputers.portal.auth;

import com.kalyancomputers.portal.common.security.SecretTokens;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Creates and looks up refresh tokens. Must be called inside a transaction. */
@Component
class RefreshTokens {

    private final RefreshTokenRepository repository;
    private final AuthProperties properties;
    private final Clock clock;

    RefreshTokens(RefreshTokenRepository repository, AuthProperties properties, Clock clock) {
        this.repository = repository;
        this.properties = properties;
        this.clock = clock;
    }

    /** The value goes to the browser and is not kept on the server. */
    record Issued(String value, String familyId, Instant expiresAt) {

        @Override
        public String toString() {
            return "Issued[hidden]";
        }
    }

    Issued startLogin(Long userId) {
        Instant now = now();
        repository.deleteEndedLogins(userId, now);
        return issue(userId, UUID.randomUUID().toString(), now, now.plus(properties.refreshMaxTtl()));
    }

    Issued continueLogin(RefreshToken used) {
        return issue(used.getUserId(), used.getFamilyId(), now(), used.getLoginExpiresAt());
    }

    Optional<RefreshToken> find(String value) {
        return repository.findByTokenHash(SecretTokens.hash(value));
    }

    Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private Issued issue(Long userId, String familyId, Instant now, Instant loginExpiresAt) {
        String value = SecretTokens.create();
        Instant idleLimit = now.plus(properties.refreshIdleTtl());
        Instant expiresAt = idleLimit.isBefore(loginExpiresAt) ? idleLimit : loginExpiresAt;
        repository.save(new RefreshToken(userId, SecretTokens.hash(value), familyId, now, expiresAt,
                loginExpiresAt));
        return new Issued(value, familyId, expiresAt);
    }
}
