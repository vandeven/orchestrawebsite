package org.example.website.platform.internal.access;

import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Reserve;
import org.example.website.platform.api.access.AccessLevel;
import org.example.website.platform.api.access.VisitorAccess;

/**
 * Used until the accounts component provides a real implementation: nobody is logged in. A reserve
 * bean (CDI 5); without {@code @Priority} it would be switched off.
 */
@ApplicationScoped
@Reserve
@Priority(1)
class AnonymousVisitorAccess implements VisitorAccess {

    @Override
    public AccessLevel currentLevel() {
        return AccessLevel.PUBLIC;
    }
}
