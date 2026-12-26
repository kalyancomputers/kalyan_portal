package com.kalyancomputers.portal.auth;

import com.kalyancomputers.portal.user.UserLogins;
import java.time.Clock;
import org.springframework.stereotype.Component;

@Component
class UserLoginsImpl implements UserLogins {

    private final RefreshTokenRepository refreshTokens;
    private final LoginThrottle throttle;
    private final Clock clock;

    UserLoginsImpl(RefreshTokenRepository refreshTokens, LoginThrottle throttle, Clock clock) {
        this.refreshTokens = refreshTokens;
        this.throttle = throttle;
        this.clock = clock;
    }

    @Override
    public void endAll(Long userId) {
        refreshTokens.revokeAllLogins(userId, clock.instant());
    }

    @Override
    public void unblock(Long userId) {
        throttle.succeeded(LoginThrottle.loginKey(userId));
        throttle.succeeded(LoginThrottle.passwordChangeKey(userId));
    }
}
