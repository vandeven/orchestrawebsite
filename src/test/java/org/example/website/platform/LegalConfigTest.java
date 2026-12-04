package org.example.website.platform;

import static org.example.website.ConfigCheck.problems;
import static org.example.website.ConfigCheck.with;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.example.website.platform.api.LegalConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The legal settings (LEG-3, LEG-8, HRD-11): valid, boundary and invalid input. */
class LegalConfigTest {

    private static final Map<String, String> VALID =
            Map.of(
                    "legal.foundation-name", "Foundation",
                    "legal.address", "Street 1, City",
                    "legal.registration-number", "12345678",
                    "legal.contact-email", "contact@example.org",
                    "legal.privacy-email", "privacy@example.org",
                    "legal.security-contact", "security@example.org",
                    "legal.security-policy-url", "https://x.example/p");

    private static List<String> check(String key, String value) {
        return problems(LegalConfig.class, with(VALID, key, value));
    }

    @Test
    void goodSettingsHaveNoProblems() {
        assertEquals(List.of(), problems(LegalConfig.class, VALID));
    }

    @ParameterizedTest
    @ValueSource(strings = {"legal.contact-email", "legal.privacy-email", "legal.security-contact"})
    void theAddressesMustBeValid(String key) {
        assertEquals(1, check(key, "not an address").size());
        assertEquals(1, check(key, "a@b").size());
        assertEquals(1, check(key, "a@example.org\nBcc: x").size());
    }

    @Test
    void theTextsAreOneLineWithAMaximum() {
        assertEquals(List.of(), check("legal.address", "a".repeat(300)));
        assertEquals(1, check("legal.address", "a".repeat(301)).size());
        assertEquals(1, check("legal.address", "Line\nbreak").size());
        assertEquals(1, check("legal.address", " ").size());
        assertEquals(1, check("legal.foundation-name", "a".repeat(151)).size());
        assertEquals(1, check("legal.registration-number", "a".repeat(51)).size());
    }

    @Test
    void thePolicyIsAnHttpsAddress() {
        assertEquals(1, check("legal.security-policy-url", "http://x.example").size());
        assertEquals(1, check("legal.security-policy-url", "https://x.example/a b").size());
    }

    @Test
    void theRetentionPeriodsAreAtLeastOneDay() {
        assertEquals(1, check("legal.log-retention-days", "0").size());
        assertEquals(1, check("legal.backup-retention-days", "0").size());
        assertEquals(1, check("legal.deleted-files-days", "0").size());
        assertEquals(List.of(), check("legal.deleted-files-days", "1"));
    }

    @Test
    void everyWrongSettingIsNamedWithoutItsValue() {
        Map<String, String> settings = with(VALID, "legal.privacy-email", "secret address");
        settings = with(settings, "legal.address", "secret\nline");
        List<String> found = problems(LegalConfig.class, settings);
        assertEquals(2, found.size());
        String all = String.join(" ", found);
        assertTrue(all.contains("legal.privacy-email"));
        assertTrue(all.contains("legal.address"));
        assertFalse(all.contains("secret"));
    }
}
