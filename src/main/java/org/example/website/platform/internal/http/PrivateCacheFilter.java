package org.example.website.platform.internal.http;

import jakarta.inject.Inject;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ResourceInfo;
import org.example.website.platform.api.access.AccessLevel;
import org.example.website.platform.api.access.VisitorAccess;
import org.example.website.platform.api.pages.NoStore;
import org.example.website.platform.internal.access.AccessFilter;
import org.jboss.resteasy.reactive.server.ServerResponseFilter;

/**
 * Private responses are never stored by a shared cache or kept by the browser (LOG-12, plan: Layout
 * and navigation, SIM-8). That is every response of an endpoint that needs a login, also the
 * redirect to the login page, and every response for a logged-in visitor: the page is the same for
 * everyone but the menu is not, so the cookie also decides which version a cache may hand out. A
 * public page marked {@link NoStore} (login, recovery) gets {@code no-store} for everyone. The web
 * classes never set the header themselves.
 */
public class PrivateCacheFilter {

    @Inject VisitorAccess visitor;

    @ServerResponseFilter
    public void apply(
            ContainerRequestContext request,
            ContainerResponseContext response,
            ResourceInfo resource) {
        if (needsLogin(resource) || visitor.currentLevel() != AccessLevel.PUBLIC) {
            response.getHeaders().putSingle("Cache-Control", "private, no-store");
            response.getHeaders().putSingle("Vary", "Cookie");
        } else if (marked(resource)) {
            response.getHeaders().putSingle("Cache-Control", "no-store");
        }
    }

    private static boolean marked(ResourceInfo resource) {
        return resource != null
                && resource.getResourceMethod() != null
                && (resource.getResourceMethod().isAnnotationPresent(NoStore.class)
                        || resource.getResourceClass().isAnnotationPresent(NoStore.class));
    }

    private static boolean needsLogin(ResourceInfo resource) {
        if (resource == null || resource.getResourceMethod() == null) {
            return false; // no endpoint matched, for example a static file
        }
        AccessLevel level = AccessFilter.declaredLevel(resource);
        return level != null && level != AccessLevel.PUBLIC;
    }
}
