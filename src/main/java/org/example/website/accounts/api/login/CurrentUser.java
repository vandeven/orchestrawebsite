package org.example.website.accounts.api.login;

import java.util.Optional;
import org.example.website.accounts.api.users.UserSummary;
import org.example.website.platform.api.errors.AccessDenied;

/** The user of the request that is being handled, from the session cookie. */
public interface CurrentUser {

    /** The logged-in user, or nothing for an anonymous visitor or an expired or ended session. */
    Optional<UserSummary> current();

    /**
     * The logged-in user, for an endpoint that needs a login: the access filter has already sent
     * everyone else away, so this only fails when the session ended during the request.
     */
    default UserSummary require() {
        return current().orElseThrow(() -> new AccessDenied("Not logged in"));
    }
}
