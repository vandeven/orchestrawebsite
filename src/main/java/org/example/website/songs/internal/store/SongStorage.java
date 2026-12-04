package org.example.website.songs.internal.store;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;
import org.example.website.platform.api.PlatformConfig;
import org.example.website.platform.api.PlatformConfig.Storage;
import org.example.website.songs.internal.store.firestore.FirestoreSongs;
import org.example.website.songs.internal.store.memory.InMemorySongs;

/**
 * Chooses where songs are kept (ARC-6): Firestore, or memory when {@code STORAGE=memory} (tests,
 * development, the container smoke test).
 */
@ApplicationScoped
public class SongStorage {

    @Inject PlatformConfig config;
    @Inject InMemorySongs memory;
    @Inject FirestoreSongs firestore;

    @Produces
    @ApplicationScoped
    SongRepository songs() {
        return config.storage() == Storage.MEMORY ? memory : firestore;
    }

    @Produces
    @ApplicationScoped
    SongFileRepository files() {
        return config.storage() == Storage.MEMORY ? memory : firestore;
    }
}
