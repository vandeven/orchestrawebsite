package org.example.website.platform.internal.startup;

import io.quarkus.runtime.LaunchMode;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import java.util.Locale;
import java.util.logging.Level;
import org.example.website.platform.api.PlatformConfig;
import org.example.website.platform.api.PlatformConfig.Storage;
import org.jboss.logging.Logger;

/**
 * Checks the platform settings that depend on the launch mode when the application starts, and
 * refuses to start when they are invalid (ARC-11, hosting: configuration at startup). The other
 * rules are annotations on the config mappings, which Quarkus checks before this runs. It sets the
 * log level (LGG-6) and logs the result of the check with where the data is kept, never the values
 * (LGG-4). Memory in production is allowed, for the container smoke test, but always warned about
 * (ARC-6).
 */
@ApplicationScoped
public class PlatformStartup {

    private static final Logger LOG = Logger.getLogger(PlatformStartup.class);

    @Inject PlatformConfig config;

    void onStart(@Observes StartupEvent event) {
        boolean production = LaunchMode.current() == LaunchMode.NORMAL;
        if (!ConfigRules.validBaseUrl(config.publicBaseUrl(), !production)) {
            String problem =
                    "PUBLIC_BASE_URL must be an https:// address with only a host, at most "
                            + ConfigRules.BASE_URL_MAX
                            + " characters";
            LOG.errorf("Configuration check failed: %s", problem);
            throw new IllegalStateException(
                    "Invalid configuration, the application does not start: " + problem);
        }
        ConfigRules.LogLevel level = ConfigRules.resolveLogLevel(config.logLevel(), production);
        java.util.logging.Logger.getLogger("").setLevel(Level.parse(level.level()));
        if (level.downgraded()) {
            LOG.warn("LOG_LEVEL DEBUG is not accepted in production, using INFO");
        }
        if (production && config.storage() == Storage.MEMORY) {
            LOG.warn("STORAGE is memory: all data is lost when the application stops");
        }
        LOG.infof(
                "Configuration check passed (version %s, storage %s)",
                config.version(), config.storage().name().toLowerCase(Locale.ROOT));
    }
}
