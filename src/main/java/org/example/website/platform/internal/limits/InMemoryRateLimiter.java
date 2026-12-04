package org.example.website.platform.internal.limits;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Typed;
import jakarta.inject.Inject;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.example.website.platform.api.limits.RateLimiter;

/** The counters in memory, for tests and local work. Lost when the application stops. */
@ApplicationScoped
@Typed(InMemoryRateLimiter.class)
public class InMemoryRateLimiter implements RateLimiter {

    private record Window(int count, Instant start, Instant end) {}

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final Clock clock;

    @Inject
    public InMemoryRateLimiter(Clock clock) {
        this.clock = clock;
    }

    @Override
    public Hit hit(String key, Duration period) {
        Instant now = clock.instant();
        Window window =
                windows.compute(
                        key,
                        (k, old) ->
                                old == null || !now.isBefore(old.end())
                                        ? new Window(1, now, now.plus(period))
                                        : new Window(old.count() + 1, old.start(), old.end()));
        return new Hit(window.count(), Duration.between(now, window.end()));
    }

    @Override
    public Hit peek(String key) {
        Instant now = clock.instant();
        Window window = windows.get(key);
        if (window == null || !now.isBefore(window.end())) {
            return Hit.NONE;
        }
        return new Hit(window.count(), Duration.between(now, window.end()));
    }

    @Override
    public void reset(String key) {
        windows.remove(key);
    }

    /** For tests: the keys of the counters, to check that they hold no address. */
    public Set<String> keys() {
        return Set.copyOf(windows.keySet());
    }

    /** For tests: forgets every counter. */
    public void clear() {
        windows.clear();
    }
}
