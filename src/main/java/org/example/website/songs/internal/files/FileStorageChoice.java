package org.example.website.songs.internal.files;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;
import org.example.website.platform.api.PlatformConfig;
import org.example.website.platform.api.PlatformConfig.Storage;

/** Chooses the file storage (ARC-6): Cloud Storage, or memory for tests and development. */
@ApplicationScoped
public class FileStorageChoice {

    @Inject PlatformConfig config;
    @Inject InMemoryFileStorage memory;
    @Inject GcsFileStorage gcs;

    @Produces
    @ApplicationScoped
    FileStorage fileStorage() {
        return config.storage() == Storage.MEMORY ? memory : gcs;
    }
}
