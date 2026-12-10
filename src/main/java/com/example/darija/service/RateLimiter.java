package com.example.darija.service;

import com.example.darija.config.AppProperties;
import com.example.darija.exception.RateLimitExceededException;
import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Simple in-memory fixed-window limiter (one-minute windows) keyed by an arbitrary string such as
 * a username or an IP address. Per-instance state: fine for a single node, not for a cluster.
 */
@Component
public class RateLimiter {

    private static final long WINDOW_MILLIS = 60_000L;
    private static final int CLEANUP_THRESHOLD = 10_000;

    private record Window(long id, int count) {
    }

    private final int defaultLimit;
    private final Clock clock;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    @Autowired
    public RateLimiter(AppProperties properties) {
        this(properties.rateLimit().perMinute(), Clock.systemUTC());
    }

    RateLimiter(int defaultLimit, Clock clock) {
        this.defaultLimit = defaultLimit;
        this.clock = clock;
    }

    /** Counts one request for {@code key} using the default limit. */
    public void check(String key) {
        check(key, defaultLimit);
    }

    /**
     * Counts one request for {@code key}.
     *
     * @throws RateLimitExceededException (HTTP 429) when {@code limit} requests were already seen in this window
     */
    public void check(String key, int limit) {
        long now = clock.millis();
        long windowId = now / WINDOW_MILLIS;
        boolean[] allowed = {true};
        windows.compute(key, (k, current) -> {
            if (current == null || current.id() != windowId) {
                return new Window(windowId, 1);
            }
            if (current.count() >= limit) {
                allowed[0] = false;
                return current;
            }
            return new Window(windowId, current.count() + 1);
        });
        if (!allowed[0]) {
            long retryAfter = Math.max(1, (WINDOW_MILLIS - now % WINDOW_MILLIS + 999) / 1000);
            throw new RateLimitExceededException(retryAfter);
        }
        if (windows.size() > CLEANUP_THRESHOLD) {
            windows.entrySet().removeIf(entry -> entry.getValue().id() < windowId);
        }
    }
}
