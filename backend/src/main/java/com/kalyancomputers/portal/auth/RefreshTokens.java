package com.kalyancomputers.portal.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Creates and looks up refresh tokens. Must be called inside a transaction. */
@Component
class RefreshTokens {

    private static final int TOKEN_BYTES = 32;

    private final RefreshTokenRepository repository;
    private final AuthProperties properties;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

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
        return repository.findByTokenHash(hash(value));
    }

    Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private Issued issue(Long userId, String familyId, Instant now, Instant loginExpiresAt) {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        String value = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant idleLimit = now.plus(properties.refreshIdleTtl());
        Instant expiresAt = idleLimit.isBefore(loginExpiresAt) ? idleLimit : loginExpiresAt;
        repository.save(new RefreshToken(userId, hash(value), familyId, now, expiresAt, loginExpiresAt));
        return new Issued(value, familyId, expiresAt);
    }

    private static String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
