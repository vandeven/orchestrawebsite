package org.example.website.platform.api.pages;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A public page that is never stored by a cache or kept by the browser, also for an anonymous
 * visitor: the login page and the recovery pages, which hold an address or a recovery link (LOG-12,
 * HRD-2). Pages that need a login are never stored anyway. The header is set by the platform, never
 * by the web class (SIM-8).
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface NoStore {}
