package com.example.darija.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.darija.exception.RateLimitExceededException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class RateLimiterTest {

    /** Clock whose time can be moved by tests. */
    static class MutableClock extends Clock {
        final AtomicLong millis = new AtomicLong(120_000L); // start of a window

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return Instant.ofEpochMilli(millis.get());
        }
    }

    private final MutableClock clock = new MutableClock();

    @Test
    void allowsUpToTheLimitThenRejects() {
        RateLimiter limiter = new RateLimiter(3, clock);

        assertThatCode(() -> {
            limiter.check("alice");
            limiter.check("alice");
            limiter.check("alice");
        }).doesNotThrowAnyException();
        assertThatThrownBy(() -> limiter.check("alice")).isInstanceOf(RateLimitExceededException.class);
    }

    @Test
    void keysAreIndependent() {
        RateLimiter limiter = new RateLimiter(1, clock);

        limiter.check("alice");
        assertThatCode(() -> limiter.check("bob")).doesNotThrowAnyException();
    }

    @Test
    void windowResetsAfterAMinute() {
        RateLimiter limiter = new RateLimiter(1, clock);
        limiter.check("alice");
        assertThatThrownBy(() -> limiter.check("alice")).isInstanceOf(RateLimitExceededException.class);

        clock.millis.addAndGet(60_000);

        assertThatCode(() -> limiter.check("alice")).doesNotThrowAnyException();
    }

    @Test
    void retryAfterReflectsTimeLeftInWindow() {
        RateLimiter limiter = new RateLimiter(1, clock);
        limiter.check("alice");
        clock.millis.addAndGet(45_000);

        assertThatThrownBy(() -> limiter.check("alice"))
                .isInstanceOfSatisfying(RateLimitExceededException.class,
                        e -> assertThat(e.getRetryAfterSeconds()).isEqualTo(15));
    }

    @Test
    void explicitLimitOverridesDefault() {
        RateLimiter limiter = new RateLimiter(100, clock);

        limiter.check("ip:1.2.3.4", 1);
        assertThatThrownBy(() -> limiter.check("ip:1.2.3.4", 1)).isInstanceOf(RateLimitExceededException.class);
    }
}
