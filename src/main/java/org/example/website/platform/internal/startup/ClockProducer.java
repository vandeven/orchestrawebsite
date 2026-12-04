package org.example.website.platform.internal.startup;

import jakarta.annotation.Priority;
import jakarta.enterprise.inject.Produces;
import jakarta.enterprise.inject.Reserve;
import java.time.Clock;

/**
 * The clock of the application (ARC-6). Everything that needs the time asks for a {@link Clock}, so
 * tests can set the time, including the changes between summer and winter time. Moments are handled
 * in UTC and only converted to Europe/Amsterdam for display (plan: Language, dates and time zone).
 */
public class ClockProducer {

    // A reserve bean (CDI 5, replaces Quarkus' @DefaultBean): used unless a test brings its own
    // clock. Without @Priority a reserve is switched off, and the production build then fails.
    @Produces
    @Reserve
    @Priority(1)
    Clock clock() {
        return Clock.systemUTC();
    }
}
