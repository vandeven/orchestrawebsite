package org.example.website.content.internal.images;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;
import org.example.website.platform.api.PlatformConfig;
import org.example.website.platform.api.PlatformConfig.Storage;

/** Chooses the image storage (ARC-6): Cloud Storage, or memory for tests and development. */
@ApplicationScoped
public class ImageStorageChoice {

    @Inject PlatformConfig config;
    @Inject InMemoryImageStorage memory;
    @Inject GcsImageStorage gcs;

    @Produces
    @ApplicationScoped
    ImageStorage imageStorage() {
        return config.storage() == Storage.MEMORY ? memory : gcs;
    }
}
