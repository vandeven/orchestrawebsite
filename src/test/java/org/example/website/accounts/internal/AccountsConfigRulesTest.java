package org.example.website.accounts.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * LOG-19: the accounts configuration of the website, valid, boundary and invalid input. The master
 * settings are not part of it (USR-14); see {@code MasterRulesTest}.
 */
class AccountsConfigRulesTest {

    private static final String PEPPER = "p".repeat(32);

    @Test
    void validConfigurationHasNoProblems() {
        assertEquals(List.of(), AccountsConfigRules.problems(PEPPER, 4));
    }

    @Test
    void pepperLengthBoundary() {
        assertEquals(List.of(), AccountsConfigRules.problems("p".repeat(32), 4));
        assertEquals(1, AccountsConfigRules.problems("p".repeat(31), 4).size());
        assertEquals(1, AccountsConfigRules.problems("", 4).size());
        assertEquals(1, AccountsConfigRules.problems(null, 4).size());
    }

    @Test
    void hashingLimitBoundary() {
        assertEquals(1, AccountsConfigRules.problems(PEPPER, 0).size());
        assertEquals(List.of(), AccountsConfigRules.problems(PEPPER, 1));
        assertEquals(List.of(), AccountsConfigRules.problems(PEPPER, 32));
        assertEquals(1, AccountsConfigRules.problems(PEPPER, 33).size());
    }

    @Test
    void messagesNeverShowTheValues() {
        var problems = AccountsConfigRules.problems("short-secret-pepper", 0);
        assertEquals(2, problems.size());
        for (String problem : problems) {
            assertFalse(problem.contains("short-secret-pepper"));
        }
    }
}
