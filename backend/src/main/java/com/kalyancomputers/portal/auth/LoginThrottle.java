package com.kalyancomputers.portal.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Blocks a key for 15 minutes after 5 failed attempts. Kept in memory: a restart clears it. */
@Component
class LoginThrottle {

    static final int MAX_FAILURES = 5;
    static final Duration BLOCK = Duration.ofMinutes(15);
    /** Keeps memory bounded when someone tries endless usernames. */
    private static final int MAX_KEYS = 10_000;

    private record Attempts(int count, Instant last) {
    }

    private final Clock clock;
    private final Map<String, Attempts> attempts = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Attempts> eldest) {
            return size() > MAX_KEYS;
        }
    };

    static String loginKey(Long userId) {
        return "login:" + userId;
    }

    static String passwordChangeKey(Long userId) {
        return "password:" + userId;
    }

    LoginThrottle(Clock clock) {
        this.clock = clock;
    }

    /**
     * Call before checking the password. The attempt is counted at once, so parallel requests cannot get
     * extra guesses. Returns false if the key is blocked.
     */
    synchronized boolean tryAttempt(String key) {
        Instant now = clock.instant();
        Attempts previous = attempts.get(key);
        if (previous == null || !now.isBefore(previous.last().plus(BLOCK))) {
            previous = new Attempts(0, now);
        }
        if (previous.count() >= MAX_FAILURES) {
            return false;
        }
        attempts.put(key, new Attempts(previous.count() + 1, now));
        return true;
    }

    synchronized void succeeded(String key) {
        attempts.remove(key);
    }
}
