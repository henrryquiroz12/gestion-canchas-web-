package com.canchas.web.config;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** Bounded per-process limiter for password reset POSTs, keyed only by client IP. */
@Component
public class PasswordResetRateLimiter {
    private static final int MAX_TRACKED_ADDRESSES = 10_000;
    private final Clock clock;
    private final PasswordResetProperties properties;
    private final Map<String, Window> windows = new HashMap<>();

    public PasswordResetRateLimiter(Clock clock, PasswordResetProperties properties) {
        this.clock = clock;
        this.properties = properties;
    }

    public synchronized boolean allow(String address) {
        Instant now = clock.instant();
        Duration duration = properties.getRateWindow();
        if (duration == null || duration.isZero() || duration.isNegative()
                || properties.getMaxRequestsPerWindow() < 1) return false;

        Window current = windows.get(address);
        if (current == null || !now.isBefore(current.startedAt().plus(duration))) {
            if (windows.size() >= MAX_TRACKED_ADDRESSES) {
                Iterator<Map.Entry<String, Window>> iterator = windows.entrySet().iterator();
                while (iterator.hasNext()) {
                    Window candidate = iterator.next().getValue();
                    if (!now.isBefore(candidate.startedAt().plus(duration))) iterator.remove();
                }
                if (windows.size() >= MAX_TRACKED_ADDRESSES && current == null) return false;
            }
            windows.put(address, new Window(now, 1));
            return true;
        }
        if (current.count() >= properties.getMaxRequestsPerWindow()) return false;
        windows.put(address, new Window(current.startedAt(), current.count() + 1));
        return true;
    }

    private record Window(Instant startedAt, int count) {}
}
