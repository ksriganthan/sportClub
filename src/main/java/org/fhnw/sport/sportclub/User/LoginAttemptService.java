package org.fhnw.sport.sportclub.User;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Schutz gegen Passwort-Raten: Nach {@link #MAX_FAILURES} Fehlversuchen in Folge ist ein Benutzername
 * fuer {@link #LOCK_DURATION} gesperrt. Der Zaehler liegt nur im Speicher und gilt pro Instanz.
 */
@Service
public class LoginAttemptService {

    public static final int MAX_FAILURES = 5;
    public static final Duration LOCK_DURATION = Duration.ofMinutes(5);
    // Obergrenze, damit Fehlversuche mit erfundenen Namen den Speicher nicht fuellen
    private static final int MAX_TRACKED = 10_000;

    private record Attempts(int failures, Instant lastFailure) {
    }

    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginAttemptService() {
        this(Clock.systemUTC());
    }

    LoginAttemptService(Clock clock) {
        this.clock = clock;
    }

    public void loginFailed(String username) {
        if (username == null) {
            return;
        }
        if (attempts.size() >= MAX_TRACKED) {
            attempts.values().removeIf(this::expired);
        }
        attempts.merge(key(username), new Attempts(1, clock.instant()),
                (old, n) -> new Attempts(expired(old) ? 1 : old.failures() + 1, clock.instant()));
    }

    public void loginSucceeded(String username) {
        if (username != null) {
            attempts.remove(key(username));
        }
    }

    public boolean isBlocked(String username) {
        if (username == null) {
            return false;
        }
        Attempts a = attempts.get(key(username));
        return a != null && a.failures() >= MAX_FAILURES && !expired(a);
    }

    private boolean expired(Attempts a) {
        return a.lastFailure().plus(LOCK_DURATION).isBefore(clock.instant());
    }

    private static String key(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }
}
