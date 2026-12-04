package org.example.website.accounts.internal;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.util.Optional;

/**
 * Configuration of the accounts component (ARC-11). Checked when the application starts. Public,
 * unlike the rest of this package, because Quarkus validates a config mapping from its own code.
 */
@ConfigMapping(prefix = "accounts")
public interface AccountsConfig {

    /** The shortest pepper the application accepts (LOG-19). */
    int PEPPER_MIN_LENGTH = 32;

    /** The secret that is mixed into every password before hashing (LOG-18). Never logged. */
    @Size(min = PEPPER_MIN_LENGTH, message = "must be at least 32 characters")
    String passwordPepper();

    /**
     * The master account's address. Only the master setup needs it (the job, or development and
     * tests), so the website does not have it (USR-14).
     */
    Optional<String> masterEmail();

    /** The password of the master account (USR-14). Never logged, and not given to the website. */
    Optional<String> masterPassword();

    /** How many password hashes may run at the same time (LOG-23, HOS-24). */
    @WithDefault("4")
    @Min(1)
    @Max(32)
    int maxConcurrentHashes();

    /**
     * Failed logins for one account from one visitor before that visitor must wait for the rest of
     * {@link #accountVisitorPeriod()} (LOG-13). A right password resets it.
     */
    @WithDefault("5")
    @Min(1)
    int accountVisitorFailures();

    /** The counting period of one account from one visitor, and so the longest wait. */
    @WithDefault("PT5M")
    Duration accountVisitorPeriod();

    /** Failed logins from one visitor across all accounts before that visitor is refused. */
    @WithDefault("200")
    @Min(1)
    int visitorFailures();

    /**
     * Failed logins for one account from everybody before the owner is alerted. Nobody is slowed
     * down by it, so nobody can lock a member out on purpose.
     */
    @WithDefault("100")
    @Min(1)
    int accountAlertFailures();

    /** The counting period of the visitor and the account counters. */
    @WithDefault("PT1H")
    Duration failurePeriod();

    /**
     * A recovery request takes at least this long, so its time does not show whether an email was
     * sent.
     */
    @WithDefault("PT1.5S")
    Duration recoveryMinResponse();
}
