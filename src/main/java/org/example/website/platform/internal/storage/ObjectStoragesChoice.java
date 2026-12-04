package org.example.website.platform.internal.storage;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;
import org.example.website.platform.api.PlatformConfig;
import org.example.website.platform.api.PlatformConfig.Storage;
import org.example.website.platform.api.storage.ObjectStorages;

/** Chooses the object storage (ARC-6): Cloud Storage, or memory with {@code STORAGE=memory}. */
@ApplicationScoped
public class ObjectStoragesChoice {

    @Inject PlatformConfig config;
    @Inject InMemoryObjectStorages memory;
    @Inject GcsObjectStorages gcs;

    @Produces
    @ApplicationScoped
    ObjectStorages objectStorages() {
        return config.storage() == Storage.MEMORY ? memory : gcs;
    }
}
