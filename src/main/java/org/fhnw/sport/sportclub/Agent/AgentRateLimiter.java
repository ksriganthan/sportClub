package org.fhnw.sport.sportclub.Agent;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Begrenzt die Agent-Anfragen pro Benutzer (gleitendes Fenster von einer Minute),
 * damit niemand ueber die UI oder die API unbegrenzt Token-Kosten erzeugt.
 */
@Component
public class AgentRateLimiter {

    static final Duration WINDOW = Duration.ofMinutes(1);

    private final int limit;
    private final Clock clock;
    private final Map<String, Deque<Instant>> requests = new ConcurrentHashMap<>();

    @Autowired
    public AgentRateLimiter(@Value("${sportclub.agent.requests-per-minute}") int limit) {
        this(limit, Clock.systemUTC());
    }

    AgentRateLimiter(int limit, Clock clock) {
        this.limit = limit;
        this.clock = clock;
    }

    /** true, wenn die Anfrage erlaubt ist (und gezaehlt wurde); false bei ueberschrittenem Limit. */
    public boolean tryAcquire(String user) {
        Instant now = clock.instant();
        Deque<Instant> times = requests.computeIfAbsent(user, u -> new ArrayDeque<>());
        synchronized (times) {
            while (!times.isEmpty() && !times.peekFirst().isAfter(now.minus(WINDOW))) {
                times.pollFirst();
            }
            if (times.size() >= limit) {
                return false;
            }
            times.addLast(now);
            return true;
        }
    }

    public int limit() {
        return limit;
    }
}
