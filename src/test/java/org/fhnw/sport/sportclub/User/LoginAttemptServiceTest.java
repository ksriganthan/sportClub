package org.fhnw.sport.sportclub.User;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class LoginAttemptServiceTest {

    /** Uhr, die der Test vorstellen kann. */
    private static final class TestClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T10:00:00Z");

        void advance(Duration d) {
            now = now.plus(d);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }
    }

    private final TestClock clock = new TestClock();
    private final LoginAttemptService service = new LoginAttemptService(clock);

    private void fail(String user, int times) {
        for (int i = 0; i < times; i++) {
            service.loginFailed(user);
        }
    }

    @Test
    void sperrtErstNachMaxFehlversuchen() {
        fail("admin", LoginAttemptService.MAX_FAILURES - 1);
        assertThat(service.isBlocked("admin")).isFalse();
        service.loginFailed("admin");
        assertThat(service.isBlocked("admin")).isTrue();
    }

    @Test
    void sperreLaeuftAb() {
        fail("admin", LoginAttemptService.MAX_FAILURES);
        clock.advance(LoginAttemptService.LOCK_DURATION.plusSeconds(1));
        assertThat(service.isBlocked("admin")).isFalse();
        // Nach Ablauf beginnt die Zaehlung von vorn
        service.loginFailed("admin");
        assertThat(service.isBlocked("admin")).isFalse();
    }

    @Test
    void erfolgreicherLoginSetztZaehlerZurueck() {
        fail("admin", LoginAttemptService.MAX_FAILURES - 1);
        service.loginSucceeded("admin");
        service.loginFailed("admin");
        assertThat(service.isBlocked("admin")).isFalse();
    }

    @Test
    void grossKleinschreibungUndLeerzeichenZaehlenAlsGleicherName() {
        fail(" Admin ", LoginAttemptService.MAX_FAILURES);
        assertThat(service.isBlocked("admin")).isTrue();
        assertThat(service.isBlocked("user")).isFalse();
        assertThat(service.isBlocked(null)).isFalse();
    }
}
