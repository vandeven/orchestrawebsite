package org.example.website.platform.internal.startup;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/**
 * The platform settings rules that depend on the launch mode. Every other rule is an annotation on
 * {@code PlatformConfig}, checked by Quarkus when the application starts (ARC-11).
 */
final class ConfigRules {

    static final int BASE_URL_MAX = 200;

    /** The log level to use, and whether it differs from what was asked for. */
    record LogLevel(String level, boolean downgraded) {}

    private ConfigRules() {}

    /**
     * An https:// address with only a host, at most {@value #BASE_URL_MAX} characters. {@code
     * http://localhost} is only accepted in the test and dev profiles ({@code
     * localAddressAllowed}).
     */
    static boolean validBaseUrl(String value, boolean localAddressAllowed) {
        if (value == null || value.isEmpty() || value.length() > BASE_URL_MAX) {
            return false;
        }
        URI uri;
        try {
            uri = new URI(value);
        } catch (URISyntaxException e) {
            return false;
        }
        String scheme = uri.getScheme();
        String host = uri.getHost();
        if (scheme == null || host == null || host.isEmpty()) {
            return false;
        }
        boolean local = scheme.equals("http") && host.equals("localhost");
        if (!scheme.equals("https") && !(local && localAddressAllowed)) {
            return false;
        }
        return uri.getUserInfo() == null
                && uri.getRawQuery() == null
                && uri.getRawFragment() == null
                && (uri.getRawPath() == null || uri.getRawPath().isEmpty());
    }

    /** DEBUG is not accepted in production: the level becomes INFO (LGG-6). */
    static LogLevel resolveLogLevel(String requested, boolean production) {
        String level = requested.trim().toUpperCase(Locale.ROOT);
        if (production && level.equals("DEBUG")) {
            return new LogLevel("INFO", true);
        }
        return new LogLevel(level, false);
    }
}
