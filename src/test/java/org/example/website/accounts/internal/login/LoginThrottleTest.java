package org.example.website.accounts.internal.login;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.logging.LogRecord;
import org.example.website.TestAccounts;
import org.example.website.TestLogs;
import org.example.website.accounts.api.login.LoginResult;
import org.example.website.accounts.api.login.LoginService;
import org.example.website.accounts.api.users.Role;
import org.example.website.accounts.api.users.UserSummary;
import org.example.website.accounts.internal.config.AccountsConfig;
import org.example.website.accounts.internal.security.Fingerprints;
import org.example.website.platform.TestClock;
import org.example.website.platform.internal.limits.InMemoryRateLimiter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** LOG-13 (SIM-5): the three counters of failed logins, with a clock that tests control. */
@QuarkusTest
class LoginThrottleTest {

    @Inject TestAccounts accounts;
    @Inject LoginService login;
    @Inject LoginThrottle throttle;
    @Inject InMemoryRateLimiter limiter;
    @Inject TestClock clock;
    @Inject Fingerprints fingerprints;
    @Inject AccountsConfig config;

    @AfterEach
    void resetTheClock() {
        clock.reset();
    }

    private static String visitor() {
        return TestAccounts.randomAddress();
    }

    private LoginResult wrong(UserSummary user, String address) {
        return login.login(user.email(), "wrong-password-xyz", address);
    }

    private LoginResult right(UserSummary user, String address) {
        return login.login(user.email(), TestAccounts.PASSWORD, address);
    }

    private void wrongTimes(int times, UserSummary user, String address) {
        for (int i = 0; i < times; i++) {
            assertTrue(wrong(user, address) instanceof LoginResult.Failed, "failure " + (i + 1));
        }
    }

    /** The wait as the page reports it: whole seconds, rounded up. */
    private static long seconds(LoginResult result) {
        return (((LoginResult.Throttled) result).retryAfter().toMillis() + 999) / 1000;
    }

    // One account from one visitor: 5 failures in 5 minutes

    @Test
    void fourFailuresAreAllowedAndTheFifthMakesTheVisitorWait() {
        UserSummary user = accounts.newUser(Role.MEMBER);
        String address = visitor();
        wrongTimes(4, user, address);
        assertTrue(right(user, address) instanceof LoginResult.LoggedIn, "4 mistakes are fine");

        String other = visitor();
        wrongTimes(5, user, other);
        LoginResult refused = right(user, other);
        assertTrue(refused instanceof LoginResult.Throttled, "even the right password waits");
        assertEquals(300, seconds(refused), "the rest of the 5 minutes");
    }

    @Test
    void theWaitEndsWithTheFiveMinutes() {
        UserSummary user = accounts.newUser(Role.MEMBER);
        String address = visitor();
        wrongTimes(3, user, address);
        clock.advance(Duration.ofMinutes(2));
        wrongTimes(2, user, address);

        LoginResult refused = right(user, address);
        assertEquals(180, seconds(refused), "the period started with the first failure");
        clock.advance(Duration.ofMinutes(3).minusSeconds(1));
        assertTrue(right(user, address) instanceof LoginResult.Throttled);
        clock.advance(Duration.ofSeconds(1));
        assertTrue(right(user, address) instanceof LoginResult.LoggedIn, "a wait, not a lock");
    }

    @Test
    void aRightPasswordResetsTheCounterOfThatAccountAndVisitor() {
        UserSummary user = accounts.newUser(Role.MEMBER);
        String address = visitor();
        wrongTimes(4, user, address);
        assertTrue(right(user, address) instanceof LoginResult.LoggedIn);
        wrongTimes(4, user, address); // would be 8 without the reset
        assertTrue(right(user, address) instanceof LoginResult.LoggedIn);
    }

    @Test
    void anotherVisitorIsNotBlockedByTheFailuresOfThisOne() {
        // Nobody can lock a member out on purpose (LOG-13)
        UserSummary member = accounts.newUser(Role.MEMBER);
        String attacker = visitor();
        wrongTimes(5, member, attacker);
        assertTrue(right(member, attacker) instanceof LoginResult.Throttled);
        assertTrue(
                right(member, visitor()) instanceof LoginResult.LoggedIn,
                "the member's own visitor is fine");
    }

    @Test
    void failuresForOneAccountDoNotBlockAnotherAccountFromTheSameVisitor() {
        UserSummary a = accounts.newUser(Role.MEMBER);
        UserSummary b = accounts.newUser(Role.MEMBER);
        String address = visitor();
        wrongTimes(5, a, address);
        assertTrue(right(b, address) instanceof LoginResult.LoggedIn);
    }

    @Test
    void anAddressWithoutAnAccountIsRefusedInTheSameWay() {
        // Otherwise the waiting would show which addresses have an account
        String address = visitor();
        String unknown = "nobody-" + UUID.randomUUID() + "@example.test";
        for (int i = 0; i < 5; i++) {
            assertTrue(
                    login.login(unknown, "wrong-password-xyz", address)
                            instanceof LoginResult.Failed);
        }
        LoginResult refused = login.login(unknown, "wrong-password-xyz", address);
        assertTrue(refused instanceof LoginResult.Throttled);
        assertEquals(300, seconds(refused));
    }

    // One account from everybody: only the alert

    @Test
    void anAccountAttackedFromManyPlacesAlertsTheOwnerAndBlocksNobody() {
        UserSummary user = accounts.newUser(Role.MEMBER);
        List<LogRecord> logs =
                TestLogs.capture(() -> {
                    for (int i = 0; i < 150; i++) {
                        assertTrue(
                                wrong(user, visitor()) instanceof LoginResult.Failed,
                                "attempt " + i);
                    }
                });

        assertTrue(
                right(user, visitor()) instanceof LoginResult.LoggedIn,
                "the member can still log in: nobody is slowed down");
        long alerts = logs.stream().filter(r -> TestLogs.everything(r).contains("ALERT")).count();
        assertEquals(1, alerts, "the owner is alerted once, when the 100th failure is reached");
        for (LogRecord record : logs) {
            assertFalse(
                    TestLogs.everything(record).contains(user.email()), "no address in the log");
        }
    }

    // One visitor across all accounts: password spraying

    @Test
    void aVisitorWhoTriesManyAccountsIsRefusedForTheRestOfTheHour() {
        String sprayer = visitor();
        UserSummary victim = accounts.newUser(Role.MEMBER);
        List<LogRecord> logs =
                TestLogs.capture(() -> {
                    for (int i = 0; i < 200; i++) {
                        login.login("target-" + i + "@example.test", "Spring2026!pw", sprayer);
                    }
                });
        assertTrue(
                logs.stream()
                        .anyMatch(r -> TestLogs.everything(r).contains("is refused for the rest")));

        LoginResult refused = right(victim, sprayer);
        assertTrue(
                refused instanceof LoginResult.Throttled,
                "even a right password from that visitor");
        assertTrue(seconds(refused) > 3000, "about an hour is left");
        assertTrue(
                right(victim, visitor()) instanceof LoginResult.LoggedIn,
                "other visitors are not affected");

        clock.advance(Duration.ofHours(1).plusSeconds(1));
        assertTrue(
                right(victim, sprayer) instanceof LoginResult.LoggedIn,
                "the limit ends with the hour");
    }

    // A shared network (LOG-13)

    @Test
    void twentyMembersOnOneNetworkAreAllAccepted() {
        String sharedWifi = visitor();
        for (int i = 0; i < 20; i++) {
            UserSummary member = accounts.newUser(Role.MEMBER);
            assertTrue(right(member, sharedWifi) instanceof LoginResult.LoggedIn, "member " + i);
        }
    }

    @Test
    void aMemberOnTheNetworkOfASprayerIsOnlyRefusedAfter200Failures() {
        String sharedWifi = visitor();
        UserSummary member = accounts.newUser(Role.MEMBER);
        for (int i = 0; i < 199; i++) {
            login.login("target-" + i + "@example.test", "Spring2026!pw", sharedWifi);
        }
        assertTrue(right(member, sharedWifi) instanceof LoginResult.LoggedIn, "199 failures");
        login.login("target-199@example.test", "Spring2026!pw", sharedWifi);
        assertTrue(right(member, sharedWifi) instanceof LoginResult.Throttled, "200 failures");
    }

    @Test
    void membersWhoMistypeOnASharedNetworkOnlyWaitForThemselves() {
        String sharedWifi = visitor();
        UserSummary clumsy = accounts.newUser(Role.MEMBER);
        UserSummary careful = accounts.newUser(Role.MEMBER);
        wrongTimes(5, clumsy, sharedWifi);
        assertTrue(right(clumsy, sharedWifi) instanceof LoginResult.Throttled);
        assertTrue(right(careful, sharedWifi) instanceof LoginResult.LoggedIn);
    }

    // The counters

    @Test
    void theCountersHoldNoEmailAddressAndNoIpAddress() {
        UserSummary user = accounts.newUser(Role.MEMBER);
        String address = "198.51.100.23";
        wrong(user, address);
        List<String> keys = limiter.keys().stream().filter(k -> k.startsWith("login-")).toList();
        assertFalse(keys.isEmpty());
        for (String key : keys) {
            assertFalse(key.contains(user.email()), key);
            assertFalse(key.contains("example.test"), key);
            assertFalse(key.contains("198.51"), key);
            assertTrue(key.length() < 200, "only hashes");
        }
    }

    @Test
    void twoInstancesOfTheApplicationShareOneLimitThroughTheCounters() {
        // Two services that use the same counters behave as two instances that use one database
        LoginThrottle other = new LoginThrottle();
        other.limiter = limiter;
        other.fingerprints = fingerprints;
        other.config = config;

        String email = "shared-" + UUID.randomUUID() + "@example.test";
        String address = visitor();
        for (int i = 0; i < 5; i++) {
            throttle.recordFailure(email, address);
        }
        assertTrue(
                other.waitTime(email, address).isPresent(),
                "the second instance sees the first one's failures");
        assertEquals(
                throttle.waitTime(email, address).orElseThrow().toSeconds(),
                other.waitTime(email, address).orElseThrow().toSeconds(),
                "both instances ask for the same wait");
    }

    @Test
    void withoutAVisitorAddressNoLimitApplies() {
        UserSummary user = accounts.newUser(Role.MEMBER);
        for (int i = 0; i < 20; i++) {
            assertTrue(
                    login.login(user.email(), "wrong-password-xyz") instanceof LoginResult.Failed);
        }
    }
}
