package org.example.website.platform.internal.mail;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.example.website.ConfigCheck;
import org.junit.jupiter.api.Test;

/**
 * The email settings are checked at startup: the single settings by the annotations on {@link
 * MailConfig}, the rules that combine settings by {@link MailConfigRules}. Valid, boundary and
 * invalid input.
 */
class MailConfigRulesTest {

    private static final String KEY = "k".repeat(20);

    private static final Map<String, String> VALID =
            Map.of(
                    "mail.provider", "outbox",
                    "mail.sender-address", "no-reply@example.org",
                    "mail.sender-name", "The Orchestra");

    private static List<String> setting(String key, String value) {
        return ConfigCheck.problems(MailConfig.class, ConfigCheck.with(VALID, key, value));
    }

    private static List<String> combined(
            String provider, boolean allowOutbox, boolean production, String key) {
        return MailConfigRules.problems(
                provider,
                allowOutbox,
                production,
                Optional.ofNullable(key),
                "https://api.brevo.com/v3/smtp/email");
    }

    @Test
    void validConfigurations() {
        assertEquals(List.of(), ConfigCheck.problems(MailConfig.class, VALID));
        assertEquals(List.of(), setting("mail.reply-to", "b@example.org"));
        assertEquals(List.of(), combined("brevo", false, true, KEY));
        assertEquals(List.of(), combined("outbox", false, false, null));
        assertEquals(List.of(), combined("outbox", true, true, null));
    }

    @Test
    void theProviderMustBeKnown() {
        assertEquals(1, setting("mail.provider", "smtp").size());
        assertEquals(1, setting("mail.provider", null).size(), "the provider is required");
    }

    @Test
    void theOutboxSendsNothingSoItIsNotAllowedInProduction() {
        assertEquals(1, combined("outbox", false, true, null).size());
    }

    @Test
    void brevoNeedsAnApiKeyOfSomeLength() {
        assertEquals(1, combined("brevo", false, true, null).size());
        assertEquals(1, combined("brevo", false, true, "short").size());
        assertEquals(List.of(), combined("brevo", false, true, "k".repeat(20)));
    }

    @Test
    void theSenderAddressAndNameMustBeValid() {
        for (String bad : new String[] {"", "nope", "a@b", "a@b.co\r\nBcc: x", "a b@c.de"}) {
            assertEquals(1, setting("mail.sender-address", bad).size(), bad);
        }
        assertEquals(1, setting("mail.sender-address", null).size(), "the address is required");
        assertEquals(1, setting("mail.sender-name", " ").size());
        assertEquals(1, setting("mail.sender-name", "x".repeat(101)).size());
        assertEquals(1, setting("mail.sender-name", "N\nBcc: x").size());
        assertEquals(List.of(), setting("mail.sender-name", "x".repeat(100)));
        assertEquals(1, setting("mail.reply-to", "not-an-address").size());
    }

    @Test
    void messagesNeverShowTheValues() {
        for (String problem : setting("mail.sender-address", "secret-sender")) {
            assertFalse(problem.contains("secret-"));
        }
        for (String problem : setting("mail.reply-to", "secret-reply")) {
            assertFalse(problem.contains("secret-"));
        }
        for (String problem : combined("smtp", false, true, "secret-key")) {
            assertFalse(problem.contains("secret-"));
        }
    }
}
