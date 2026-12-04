package org.example.website.platform.api.storage;

/**
 * Gives the storage of one bucket. A component asks only for the bucket in its own configuration
 * (ARC-5): {@code songs} for the private files bucket, {@code content} for the public images bucket
 * (HOS-11, HOS-22).
 */
public interface ObjectStorages {

    ObjectStorage forBucket(String bucket);
}
