package com.kalyancomputers.portal.common.clienterror;

import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Counts reports per minute. The total limit also keeps the map small. */
@Component
class ClientErrorLimiter {

    static final int PER_COMPUTER = 10;
    static final int IN_TOTAL = 60;

    private final Clock clock;
    private final Map<String, Integer> perComputer = new HashMap<>();
    private long minute;
    private int total;

    ClientErrorLimiter(Clock clock) {
        this.clock = clock;
    }

    synchronized boolean allows(String ip) {
        long now = clock.millis() / 60_000;
        if (now != minute) {
            minute = now;
            total = 0;
            perComputer.clear();
        }
        if (total >= IN_TOTAL || perComputer.getOrDefault(ip, 0) >= PER_COMPUTER) {
            return false;
        }
        total++;
        perComputer.merge(ip, 1, Integer::sum);
        return true;
    }
}
