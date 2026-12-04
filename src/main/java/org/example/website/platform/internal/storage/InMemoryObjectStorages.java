package org.example.website.platform.internal.storage;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Typed;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.example.website.platform.api.storage.ObjectStorage;
import org.example.website.platform.api.storage.ObjectStorages;

/**
 * The buckets in memory, for tests and local work (ARC-6). The signed addresses point to {@code
 * https://<bucket>.example.test/}; {@link Bucket#put} stands in for the browser's upload.
 */
@ApplicationScoped
@Typed(InMemoryObjectStorages.class)
public class InMemoryObjectStorages implements ObjectStorages {

    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

    @Override
    public Bucket forBucket(String bucket) {
        return buckets.computeIfAbsent(bucket, Bucket::new);
    }

    /** One bucket in memory, with helpers for tests. */
    public static final class Bucket implements ObjectStorage {

        private final String address;
        private final Map<String, byte[]> objects = new ConcurrentHashMap<>();
        private final Map<String, String> cacheControl = new ConcurrentHashMap<>();

        Bucket(String bucket) {
            this.address = "https://" + bucket + ".example.test/";
        }

        @Override
        public SignedUpload signUpload(
                String objectName, String contentType, long maxBytes, Duration valid) {
            return new SignedUpload(
                    address + "upload/" + objectName + "?valid=" + valid.toMinutes(),
                    Map.of(
                            "Content-Type",
                            contentType,
                            "x-goog-content-length-range",
                            "1," + maxBytes));
        }

        @Override
        public String signDownload(
                String objectName, String contentType, String contentDisposition, Duration valid) {
            return address
                    + "download/"
                    + objectName
                    + "?type="
                    + URLEncoder.encode(contentType, StandardCharsets.UTF_8)
                    + "&disposition="
                    + URLEncoder.encode(contentDisposition, StandardCharsets.UTF_8)
                    + "&valid="
                    + valid.toMinutes();
        }

        @Override
        public Optional<byte[]> read(String objectName, int limit) {
            byte[] data = objects.get(objectName);
            if (data == null) {
                return Optional.empty();
            }
            return Optional.of(data.length > limit ? Arrays.copyOf(data, limit + 1) : data);
        }

        @Override
        public void setCacheControl(String objectName, String value) {
            if (objects.containsKey(objectName)) {
                cacheControl.put(objectName, value);
            }
        }

        @Override
        public void delete(String objectName) {
            objects.remove(objectName);
            cacheControl.remove(objectName);
        }

        /** For tests: what the browser would have uploaded. */
        public void put(String objectName, byte[] data) {
            objects.put(objectName, data);
        }

        /** For tests. */
        public boolean exists(String objectName) {
            return objects.containsKey(objectName);
        }

        /** For tests: the Cache-Control value of the object, if one was set. */
        public Optional<String> cacheControl(String objectName) {
            return Optional.ofNullable(cacheControl.get(objectName));
        }

        /** For tests. */
        public int count() {
            return objects.size();
        }

        /** For tests. */
        public void clear() {
            objects.clear();
            cacheControl.clear();
        }
    }
}
