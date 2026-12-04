package org.example.website.platform.api.support;

/**
 * The one email address rule of the website (ARC-9): for the forms, the accounts and the settings.
 * One @, something before and after it, a dot in the domain with something on both sides of it, no
 * spaces and no control characters, at most {@value #MAX} characters.
 */
public final class EmailAddress {

    public static final int MAX = 254;

    private EmailAddress() {}

    /**
     * True when the address has a valid format and is not too long. It is written as one pass over
     * the characters and not as a regular expression, because a pattern with a dot inside a
     * repeated group can take quadratic time on a crafted address (found by CodeQL).
     */
    public static boolean isValid(String email) {
        if (email == null || email.isEmpty() || email.length() > MAX) {
            return false;
        }
        int at = -1;
        for (int i = 0; i < email.length(); i++) {
            char c = email.charAt(i);
            if (c <= ' ' || c == 0x7F) { // space, tab, line breaks and the other control characters
                return false;
            }
            if (c == '@') {
                if (at >= 0) {
                    return false; // a second @
                }
                at = i;
            }
        }
        if (at < 1) {
            return false; // no @, or nothing before it
        }
        // a dot in the domain with at least one character before it (after the @) and one after it
        for (int dot = at + 2; dot <= email.length() - 2; dot++) {
            if (email.charAt(dot) == '.') {
                return true;
            }
        }
        return false;
    }
}
