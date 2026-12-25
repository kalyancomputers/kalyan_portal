package com.kalyancomputers.portal.auth;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("portal.auth")
record AuthProperties(String jwtSecret, Duration accessTokenTtl, Duration refreshIdleTtl, Duration refreshMaxTtl,
        boolean cookieSecure) {

    private static final int MIN_SECRET_BYTES = 32;

    /** Checked here and not with Bean Validation, which would print the rejected secret. */
    SecretKey signingKey() {
        byte[] secret = jwtSecret == null ? new byte[0] : jwtSecret.getBytes(StandardCharsets.UTF_8);
        if (secret.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET must be at least " + MIN_SECRET_BYTES + " bytes long");
        }
        return new SecretKeySpec(secret, "HmacSHA256");
    }

    @Override
    public String toString() {
        return "AuthProperties[secret hidden]";
    }
}
