package org.example.website.accounts.internal.login;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.time.Duration;
import java.util.Optional;
import org.example.website.accounts.internal.config.AccountsConfig;
import org.example.website.accounts.internal.security.Fingerprints;
import org.example.website.platform.api.limits.RateLimiter;
import org.example.website.platform.api.limits.RateLimiter.Hit;
import org.jboss.logging.Logger;

/**
 * Rate limiting of failed logins that works on shared networks (LOG-13, SIM-5). Members often log
 * in from the same WiFi and share one IP address, so nobody can lock a member out on purpose. Only
 * failures count; a right password never makes things worse. There are three counters, all in the
 * platform's {@link RateLimiter}:
 *
 * <ul>
 *   <li><b>One account from one visitor:</b> after 5 failures in 5 minutes that visitor waits for
 *       the rest of those 5 minutes. A right password resets it. It only concerns that one visitor.
 *   <li><b>One visitor across all accounts:</b> after 200 failures in an hour that visitor is
 *       refused until the hour is over, which stops password spraying without blocking a network
 *       full of members who all type the right password.
 *   <li><b>One account from everybody:</b> after 100 failures in an hour the owner is alerted.
 *       Nobody is slowed down by it.
 * </ul>
 *
 * The same counters exist for addresses that have no account, so the answer never shows which
 * accounts exist. The keys are keyed hashes, never an address. All checks are cheap and happen
 * before any password is hashed.
 */
@ApplicationScoped
public class LoginThrottle {

    private static final Logger LOG = Logger.getLogger(LoginThrottle.class);

    @Inject RateLimiter limiter;
    @Inject Fingerprints fingerprints;
    @Inject AccountsConfig config;

    /**
     * How long this attempt must wait, or nothing when it may go ahead.
     *
     * @param visitorAddress the visitor's address, or null when it is not known (then no limit
     *     applies: only web requests are limited, and the web layer always knows an address)
     */
    public Optional<Duration> waitTime(String normalizedEmail, String visitorAddress) {
        if (visitorAddress == null) {
            return Optional.empty();
        }
        String account = fingerprints.email(normalizedEmail);
        String visitor = fingerprints.address(visitorAddress);
        Duration wait =
                longer(
                        refusedFor(
                                limiter.peek(accountVisitorKey(account, visitor)),
                                config.accountVisitorFailures()),
                        refusedFor(limiter.peek(visitorKey(visitor)), config.visitorFailures()));
        return wait.isZero() ? Optional.empty() : Optional.of(wait);
    }

    public void recordFailure(String normalizedEmail, String visitorAddress) {
        String account = fingerprints.email(normalizedEmail);
        Hit total = limiter.hit(accountKey(account), config.failurePeriod());
        if (total.count() == config.accountAlertFailures()) {
            // The owner is alerted through the log (LGG-4, LOG-13). No address is in the message.
            LOG.errorf(
                    "ALERT: one account had %d failed logins within %s",
                    total.count(), config.failurePeriod());
        }
        if (visitorAddress == null) {
            return;
        }
        String visitor = fingerprints.address(visitorAddress);
        limiter.hit(accountVisitorKey(account, visitor), config.accountVisitorPeriod());
        Hit spraying = limiter.hit(visitorKey(visitor), config.failurePeriod());
        if (spraying.count() == config.visitorFailures()) {
            LOG.warnf(
                    "One visitor had %d failed logins within %s and is refused for the rest of that time",
                    spraying.count(), config.failurePeriod());
        }
    }

    /** A right password ends the waiting for that account and visitor. Other counters stay. */
    public void recordSuccess(String normalizedEmail, String visitorAddress) {
        if (visitorAddress != null) {
            limiter.reset(
                    accountVisitorKey(
                            fingerprints.email(normalizedEmail),
                            fingerprints.address(visitorAddress)));
        }
    }

    /** The rest of the period when the limit is reached, otherwise zero. */
    private static Duration refusedFor(Hit hit, int limit) {
        return hit.count() >= limit ? hit.untilReset() : Duration.ZERO;
    }

    private static Duration longer(Duration a, Duration b) {
        return a.compareTo(b) >= 0 ? a : b;
    }

    private static String accountKey(String account) {
        return "login-account:" + account;
    }

    private static String visitorKey(String visitor) {
        return "login-visitor:" + visitor;
    }

    private static String accountVisitorKey(String account, String visitor) {
        return "login-account-visitor:" + account + ":" + visitor;
    }
}
