package org.example.website.accounts.internal.users;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** USR-14: the master account settings, checked by the master setup itself. */
class MasterRulesTest {

    @Test
    void validSettingsHaveNoProblems() {
        assertEquals(List.of(), MasterRules.problems("master@example.org", "a".repeat(12)));
    }

    @Test
    void theSetupNeedsBothSettings() {
        assertEquals(2, MasterRules.problems(null, null).size());
    }

    @Test
    void masterPasswordLengthBoundary() {
        assertEquals(1, MasterRules.problems("a@b.co", "x".repeat(11)).size());
        assertEquals(List.of(), MasterRules.problems("a@b.co", "x".repeat(12)));
        assertEquals(List.of(), MasterRules.problems("a@b.co", "x".repeat(128)));
        assertEquals(1, MasterRules.problems("a@b.co", "x".repeat(129)).size());
        assertEquals(1, MasterRules.problems("a@b.co", null).size());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"no-at-sign", "a@b", "@b.co", "a@@b.co", "a b@c.co"})
    void masterEmailMustBeValid(String email) {
        assertEquals(1, MasterRules.problems(email, "x".repeat(12)).size());
    }

    @Test
    void surroundingWhitespaceOfTheMasterEmailIsIgnored() {
        // An environment variable often ends with a line break; addresses are stripped (see login)
        assertEquals(List.of(), MasterRules.problems(" a@b.co\n", "x".repeat(12)));
    }

    @Test
    void messagesNeverShowTheValues() {
        var problems = MasterRules.problems("not-an-email-secret", "tiny");
        assertEquals(2, problems.size());
        for (String problem : problems) {
            assertFalse(problem.contains("not-an-email-secret"));
            assertFalse(problem.contains("tiny"));
        }
    }
}
