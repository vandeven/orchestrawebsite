/**
 * Checking access: the filter that refuses every endpoint without @Access, the visitor of an
 * anonymous request and the origin check against cross-site requests (which also protects
 * destructive actions, ARC-17).
 */
package org.example.website.platform.internal.access;
