package org.example.website.accounts.internal;

import java.util.ArrayList;
import java.util.List;
import org.example.website.accounts.internal.passwords.Argon2PasswordHasher;

/**
 * The validation rules for the accounts configuration of the website. The master settings are not
 * part of it: only the master setup needs them and checks them itself (USR-14, {@code
 * MasterRules}). Messages never contain the values.
 */
final class AccountsConfigRules {

    private AccountsConfigRules() {}

    static List<String> problems(String pepper, int maxConcurrentHashes) {
        List<String> problems = new ArrayList<>();
        if (pepper == null || pepper.length() < Argon2PasswordHasher.PEPPER_MIN_LENGTH) {
            problems.add(
                    "PASSWORD_PEPPER must be at least "
                            + Argon2PasswordHasher.PEPPER_MIN_LENGTH
                            + " characters");
        }
        if (maxConcurrentHashes < 1 || maxConcurrentHashes > 32) {
            problems.add("accounts.max-concurrent-hashes must be from 1 to 32");
        }
        return problems;
    }
}
