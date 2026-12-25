package com.kalyancomputers.portal.auth;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Only the hash of the token is stored. All tokens of one login share the family ID. */
@Entity
@Table(name = "refresh_tokens")
class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long userId;
    private String tokenHash;
    private String familyId;
    private Instant createdAt;
    private Instant expiresAt;
    private Instant loginExpiresAt;
    private Instant revokedAt;

    protected RefreshToken() {
    }

    RefreshToken(Long userId, String tokenHash, String familyId, Instant createdAt, Instant expiresAt,
            Instant loginExpiresAt) {
        this.userId = userId;
        this.tokenHash = tokenHash;
        this.familyId = familyId;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.loginExpiresAt = loginExpiresAt;
    }

    Long getId() {
        return id;
    }

    Long getUserId() {
        return userId;
    }

    String getFamilyId() {
        return familyId;
    }

    Instant getExpiresAt() {
        return expiresAt;
    }

    Instant getLoginExpiresAt() {
        return loginExpiresAt;
    }
}
