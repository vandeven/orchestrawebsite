package org.example.website.accounts.internal;

import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import java.util.List;
import org.example.website.accounts.internal.config.AccountsConfig;
import org.jboss.logging.Logger;

/**
 * Checks the accounts configuration when the application starts and refuses to start when it is
 * invalid (ARC-11, LOG-19). The values are never logged. The master account is not set up here:
 * that is the job's work (USR-15, HOS-19), or {@code LocalMasterAccount} in development and tests.
 */
@ApplicationScoped
class AccountsStartup {

    private static final Logger LOG = Logger.getLogger(AccountsStartup.class);

    @Inject AccountsConfig config;

    void onStart(@Observes StartupEvent event) {
        List<String> problems =
                AccountsConfigRules.problems(config.passwordPepper(), config.maxConcurrentHashes());
        if (!problems.isEmpty()) {
            LOG.errorf("Accounts configuration check failed: %s", String.join("; ", problems));
            throw new IllegalStateException(
                    "Invalid configuration, the application does not start: "
                            + String.join("; ", problems));
        }
        LOG.infof(
                "Accounts configuration check passed (storage: %s)",
                config.allowInMemoryStorage() ? "in memory" : "firestore");
    }
}
