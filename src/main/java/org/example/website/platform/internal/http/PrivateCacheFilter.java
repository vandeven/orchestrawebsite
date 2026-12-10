package org.example.website.platform.internal.http;

import jakarta.inject.Inject;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ResourceInfo;
import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import org.example.website.platform.api.access.AccessLevel;
import org.example.website.platform.api.access.VisitorAccess;
import org.example.website.platform.api.pages.NoStore;
import org.example.website.platform.api.pages.PublicCache;
import org.example.website.platform.internal.access.AccessFilter;
import org.jboss.resteasy.reactive.server.ServerResponseFilter;

/**
 * The one place that decides how long a response may be kept (LOG-12, ABO-7, plan: Layout and
 * navigation, SIM-8). The web classes never set {@code Cache-Control}; they only say what kind of
 * page they are.
 *
 * <ol>
 *   <li>An endpoint that needs a login, and every response for a logged-in visitor: {@code private,
 *       no-store}. The page is the same for everyone but the menu is not, so the cookie also
 *       decides which version a cache may hand out ({@code Vary: Cookie}).
 *   <li>A public page marked {@link NoStore} (login, recovery, the sent contact form): {@code
 *       no-store}.
 *   <li>A public page marked {@link PublicCache}, answered with 200: {@code public, max-age=…},
 *       with {@code Vary: Cookie} so a cache never hands it to a logged-in visitor.
 * </ol>
 *
 * Anything else keeps what it has; the error pages already say {@code no-store}.
 */
public class PrivateCacheFilter {

    @Inject VisitorAccess visitor;

    @ServerResponseFilter
    public void apply(
            ContainerRequestContext request,
            ContainerResponseContext response,
            ResourceInfo resource) {
        var headers = response.getHeaders();
        if (needsLogin(resource) || visitor.currentLevel() != AccessLevel.PUBLIC) {
            headers.putSingle("Cache-Control", "private, no-store");
            headers.putSingle("Vary", "Cookie");
            return;
        }
        Annotation kind = pageKind(resource);
        if (kind instanceof NoStore) {
            headers.putSingle("Cache-Control", "no-store");
        } else if (kind instanceof PublicCache cache && response.getStatus() == 200) {
            headers.putSingle("Cache-Control", "public, max-age=" + cache.seconds());
            headers.putSingle("Vary", "Cookie");
        }
    }

    private static boolean needsLogin(ResourceInfo resource) {
        if (!matched(resource)) {
            return false; // no endpoint matched, for example a static file
        }
        AccessLevel level = AccessFilter.declaredLevel(resource);
        return level != null && level != AccessLevel.PUBLIC;
    }

    /** {@link NoStore} or {@link PublicCache}, from the method or else from the class. */
    private static Annotation pageKind(ResourceInfo resource) {
        if (!matched(resource)) {
            return null;
        }
        Method method = resource.getResourceMethod();
        Annotation onMethod =
                kind(method.getAnnotation(NoStore.class), method.getAnnotation(PublicCache.class));
        if (onMethod != null) {
            return onMethod;
        }
        Class<?> type = resource.getResourceClass();
        return kind(type.getAnnotation(NoStore.class), type.getAnnotation(PublicCache.class));
    }

    private static Annotation kind(NoStore noStore, PublicCache publicCache) {
        return noStore != null ? noStore : publicCache;
    }

    private static boolean matched(ResourceInfo resource) {
        return resource != null && resource.getResourceMethod() != null;
    }
}
