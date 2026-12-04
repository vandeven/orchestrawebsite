package org.example.website.platform.internal.storage;

import com.google.cloud.storage.Blob;
import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.HttpMethod;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageOptions;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Typed;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import org.example.website.platform.api.errors.ServiceUnavailable;
import org.example.website.platform.api.storage.ObjectStorage;
import org.example.website.platform.api.storage.ObjectStorages;
import org.jboss.logging.Logger;

/**
 * The buckets in Cloud Storage (HOS-11 to HOS-15, HOS-22), the only class that uses the Cloud
 * Storage library. Addresses are signed without a key: the application's service account signs
 * through the IAM Credentials API (HOS-15). One client serves every bucket; it is made when it is
 * first used, so the application starts without it. A failure is logged with only its kind and
 * becomes {@link ServiceUnavailable}.
 */
@ApplicationScoped
@Typed(GcsObjectStorages.class)
public class GcsObjectStorages implements ObjectStorages {

    private static final Logger LOG = Logger.getLogger(GcsObjectStorages.class);

    private volatile Storage storage;

    private Storage storage() {
        Storage client = storage;
        if (client == null) {
            synchronized (this) {
                client = storage;
                if (client == null) {
                    client = StorageOptions.getDefaultInstance().getService();
                    storage = client;
                }
            }
        }
        return client;
    }

    @Override
    public ObjectStorage forBucket(String bucket) {
        return new Bucket(bucket);
    }

    private static ServiceUnavailable unavailable(String what, RuntimeException e) {
        LOG.errorf("%s (%s)", what, e.getClass().getName());
        return new ServiceUnavailable("The file storage is not available");
    }

    private final class Bucket implements ObjectStorage {

        private final String bucket;

        Bucket(String bucket) {
            this.bucket = bucket;
        }

        @Override
        public SignedUpload signUpload(
                String objectName, String contentType, long maxBytes, Duration valid) {
            try {
                BlobInfo blob =
                        BlobInfo.newBuilder(BlobId.of(bucket, objectName))
                                .setContentType(contentType)
                                .build();
                String range = "1," + maxBytes;
                String url =
                        storage()
                                .signUrl(
                                        blob,
                                        valid.toSeconds(),
                                        TimeUnit.SECONDS,
                                        Storage.SignUrlOption.httpMethod(HttpMethod.PUT),
                                        Storage.SignUrlOption.withContentType(),
                                        Storage.SignUrlOption.withExtHeaders(
                                                Map.of("x-goog-content-length-range", range)),
                                        Storage.SignUrlOption.withV4Signature())
                                .toString();
                return new SignedUpload(
                        url,
                        Map.of("Content-Type", contentType, "x-goog-content-length-range", range));
            } catch (RuntimeException e) {
                throw unavailable("An upload address could not be signed", e);
            }
        }

        @Override
        public String signDownload(
                String objectName, String contentType, String contentDisposition, Duration valid) {
            try {
                BlobInfo blob = BlobInfo.newBuilder(BlobId.of(bucket, objectName)).build();
                Map<String, String> query =
                        Map.of(
                                "response-content-type", contentType,
                                "response-content-disposition", contentDisposition);
                return storage()
                        .signUrl(
                                blob,
                                valid.toSeconds(),
                                TimeUnit.SECONDS,
                                Storage.SignUrlOption.httpMethod(HttpMethod.GET),
                                Storage.SignUrlOption.withQueryParams(query),
                                Storage.SignUrlOption.withV4Signature())
                        .toString();
            } catch (RuntimeException e) {
                throw unavailable("A download address could not be signed", e);
            }
        }

        @Override
        public Optional<byte[]> read(String objectName, int limit) {
            try {
                Blob blob = storage().get(BlobId.of(bucket, objectName));
                if (blob == null || !blob.exists()) {
                    return Optional.empty();
                }
                if (blob.getSize() != null && blob.getSize() > limit) {
                    return Optional.of(new byte[limit + 1]); // too large: the content is not needed
                }
                return Optional.of(blob.getContent());
            } catch (RuntimeException e) {
                throw unavailable("An object could not be read", e);
            }
        }

        @Override
        public void setCacheControl(String objectName, String value) {
            try {
                Blob blob = storage().get(BlobId.of(bucket, objectName));
                if (blob != null) {
                    blob.toBuilder().setCacheControl(value).build().update();
                }
            } catch (RuntimeException e) {
                throw unavailable("The cache setting of an object could not be changed", e);
            }
        }

        @Override
        public void delete(String objectName) {
            try {
                storage().delete(BlobId.of(bucket, objectName));
            } catch (RuntimeException e) {
                throw unavailable("An object could not be deleted", e);
            }
        }
    }
}
