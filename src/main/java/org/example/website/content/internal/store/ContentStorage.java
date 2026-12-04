package org.example.website.content.internal.store;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;
import org.example.website.content.internal.store.firestore.FirestoreImages;
import org.example.website.content.internal.store.firestore.FirestoreTexts;
import org.example.website.content.internal.store.memory.InMemoryImages;
import org.example.website.content.internal.store.memory.InMemoryTexts;
import org.example.website.platform.api.PlatformConfig;
import org.example.website.platform.api.PlatformConfig.Storage;

/**
 * Chooses where the texts are kept (ARC-6): Firestore, or memory when {@code STORAGE=memory}
 * (tests, development, the container smoke test).
 */
@ApplicationScoped
public class ContentStorage {

    @Inject PlatformConfig config;
    @Inject InMemoryTexts memory;
    @Inject FirestoreTexts firestore;
    @Inject InMemoryImages memoryImages;
    @Inject FirestoreImages firestoreImages;

    @Produces
    @ApplicationScoped
    TextRepository texts() {
        return config.storage() == Storage.MEMORY ? memory : firestore;
    }

    @Produces
    @ApplicationScoped
    ImageRepository images() {
        return config.storage() == Storage.MEMORY ? memoryImages : firestoreImages;
    }
}
