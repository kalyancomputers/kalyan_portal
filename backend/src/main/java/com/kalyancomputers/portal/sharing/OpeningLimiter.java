package com.kalyancomputers.portal.sharing;

import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Every opening loads a PDF from the storage, so one link cannot be opened without end. */
@Component
class OpeningLimiter {

    static final int PER_MINUTE = 20;

    private final Clock clock;
    private final Map<Long, Integer> openings = new HashMap<>();
    private long minute;

    OpeningLimiter(Clock clock) {
        this.clock = clock;
    }

    synchronized boolean allows(Long linkId) {
        long now = clock.millis() / 60_000;
        if (now != minute) {
            minute = now;
            openings.clear();
        }
        return openings.merge(linkId, 1, Integer::sum) <= PER_MINUTE;
    }
}
