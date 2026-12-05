package org.fhnw.sport.sportclub.Agent;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class AgentRateLimiterTest {

    private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T10:00:00Z"));
    private final Clock clock = new Clock() {
        @Override
        public Instant instant() {
            return now.get();
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }
    };

    @Test
    void erlaubtHoechstensLimitAnfragenProMinuteUndBenutzer() {
        AgentRateLimiter limiter = new AgentRateLimiter(2, clock);
        assertThat(limiter.tryAcquire("anna")).isTrue();
        assertThat(limiter.tryAcquire("anna")).isTrue();
        assertThat(limiter.tryAcquire("anna")).isFalse();
        // Andere Benutzer haben ihr eigenes Kontingent
        assertThat(limiter.tryAcquire("ben")).isTrue();
    }

    @Test
    void nachEinerMinuteIstWiederPlatz() {
        AgentRateLimiter limiter = new AgentRateLimiter(1, clock);
        assertThat(limiter.tryAcquire("anna")).isTrue();
        now.set(now.get().plusSeconds(59));
        assertThat(limiter.tryAcquire("anna")).isFalse();
        now.set(now.get().plusSeconds(1));
        assertThat(limiter.tryAcquire("anna")).isTrue();
    }
}
