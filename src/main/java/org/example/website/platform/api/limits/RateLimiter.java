package org.example.website.platform.api.limits;

import java.time.Duration;

/**
 * Counts requests per key in a fixed period (LOG-13, BAM-16). The counters are shared by all
 * instances of the application and expire by themselves. Keys must never contain an email address
 * or an IP address: use a hash.
 */
public interface RateLimiter {

    /**
     * Counts one more request for the key and returns how many there have been in the current
     * period. The period starts with the first request and is not extended by later ones.
     */
    Hit hit(String key, Duration period);

    /**
     * The count of the current period without counting this request, for a check before the work is
     * done (LOG-13: before a password is hashed). An expired or missing counter is {@link
     * Hit#NONE}.
     */
    Hit peek(String key);

    /** Forgets the counter, so the next request starts a new period. Not an error when none. */
    void reset(String key);

    /** The count so far (this request included) and how long until the period ends. */
    record Hit(int count, Duration untilReset) {

        /** No requests in a running period. */
        public static final Hit NONE = new Hit(0, Duration.ZERO);
    }
}
