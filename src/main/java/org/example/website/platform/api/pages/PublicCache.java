package org.example.website.platform.api.pages;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A public page that browsers and shared caches may keep for a short time, because it is the same
 * for every anonymous visitor (ABO-7, plan: Search engines and sharing). Only a successful answer
 * (200) to an anonymous visitor is cacheable: a logged-in visitor always gets {@code private,
 * no-store}, and an error is never cached. On a method it wins over the class, as {@link NoStore}
 * does. The header is set by the platform, never by the web class (SIM-8).
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface PublicCache {

    /** How long it may be kept, in seconds. */
    int seconds();
}
