package org.example.website.accounts.internal.config;

import static org.example.website.ConfigCheck.problems;
import static org.example.website.ConfigCheck.with;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * LOG-19: the accounts settings of the website, valid, boundary and invalid input. The master
 * settings are not part of it (USR-14); see {@code MasterRulesTest}.
 */
class AccountsConfigTest {

    private static final Map<String, String> VALID =
            Map.of("accounts.password-pepper", "p".repeat(32));

    private static List<String> check(String key, String value) {
        return problems(AccountsConfig.class, with(VALID, key, value));
    }

    @Test
    void validSettingsHaveNoProblems() {
        assertEquals(List.of(), problems(AccountsConfig.class, VALID));
    }

    @Test
    void pepperLengthBoundary() {
        assertEquals(List.of(), check("accounts.password-pepper", "p".repeat(32)));
        assertEquals(1, check("accounts.password-pepper", "p".repeat(31)).size());
        assertEquals(1, check("accounts.password-pepper", null).size(), "the pepper is required");
    }

    @Test
    void hashingLimitBoundary() {
        assertEquals(1, check("accounts.max-concurrent-hashes", "0").size());
        assertEquals(List.of(), check("accounts.max-concurrent-hashes", "1"));
        assertEquals(List.of(), check("accounts.max-concurrent-hashes", "32"));
        assertEquals(1, check("accounts.max-concurrent-hashes", "33").size());
    }

    @Test
    void messagesNameTheSettingButNeverShowTheValue() {
        List<String> found = check("accounts.password-pepper", "short-secret-pepper");
        assertEquals(1, found.size());
        assertEquals("accounts.password-pepper must be at least 32 characters", found.get(0));
        assertFalse(found.get(0).contains("short-secret-pepper"));
    }
}
