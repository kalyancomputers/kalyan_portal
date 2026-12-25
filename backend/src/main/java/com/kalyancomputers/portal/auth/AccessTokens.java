package com.kalyancomputers.portal.auth;

import com.kalyancomputers.portal.common.logging.LogContext;
import com.kalyancomputers.portal.common.security.CurrentUser;
import com.kalyancomputers.portal.common.security.PortalAuthentication;
import com.kalyancomputers.portal.user.User;
import com.kalyancomputers.portal.user.UserRepository;
import java.time.Clock;
import java.time.Instant;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;

/** Issues access tokens and turns a verified one back into the current user. */
@Component
class AccessTokens implements Converter<Jwt, AbstractAuthenticationToken> {

    private static final String LOGIN_ID = "sid";

    private final JwtEncoder encoder;
    private final AuthProperties properties;
    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final Clock clock;

    AccessTokens(JwtEncoder encoder, AuthProperties properties, UserRepository users,
            RefreshTokenRepository refreshTokens, Clock clock) {
        this.encoder = encoder;
        this.properties = properties;
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.clock = clock;
    }

    String issue(User user, String familyId) {
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(JwtConfig.ISSUER)
                .subject(user.getId().toString())
                .claim(LOGIN_ID, familyId)
                .issuedAt(now)
                .expiresAt(now.plus(properties.accessTokenTtl()))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    /**
     * Role and status come from the database on every request, never from the token. A disabled user, a logout
     * and a password change therefore take effect at once.
     */
    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Long userId = Long.valueOf(jwt.getSubject());
        User user = users.findById(userId)
                .filter(User::isEnabled)
                .filter(found -> refreshTokens.isLoginActive(jwt.getClaimAsString(LOGIN_ID), userId, clock.instant()))
                .orElseThrow(() -> new InvalidBearerTokenException("The login has ended"));
        LogContext.setUser(user.getUsername());
        return new PortalAuthentication(new CurrentUser(user.getId(), user.getUsername(), user.getFullName(),
                user.getRole(), user.isMustChangePassword()));
    }
}
