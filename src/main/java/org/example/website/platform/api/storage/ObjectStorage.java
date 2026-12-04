package org.example.website.platform.api.storage;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/**
 * One bucket of the object storage (ARC-6): Cloud Storage, or memory for tests and local work.
 * Browsers upload and download straight from storage with short-lived signed addresses; the
 * application never handles a file's content except to check it once after an upload (HOS-13,
 * HOS-14). Each component keeps to its own bucket (ARC-5): see {@link ObjectStorages}.
 */
public interface ObjectStorage {

    /** A signed address and the headers the upload must send exactly as given. */
    record SignedUpload(String url, Map<String, String> headers) {

        public SignedUpload {
            headers = Map.copyOf(headers);
        }
    }

    /**
     * A short-lived address to PUT one object to. The signature fixes the content type and a size
     * from 1 byte to {@code maxBytes}, so the limits cannot be bypassed from the browser.
     */
    SignedUpload signUpload(String objectName, String contentType, long maxBytes, Duration valid);

    /**
     * A short-lived address to GET one object from. The browser is told to treat it as {@code
     * contentType} and with the given {@code Content-Disposition}.
     */
    String signDownload(
            String objectName, String contentType, String contentDisposition, Duration valid);

    /**
     * The object, or nothing when it does not exist. At most {@code limit} bytes are read; when the
     * object is larger the result has {@code limit} plus one bytes.
     */
    Optional<byte[]> read(String objectName, int limit);

    /** Sets the {@code Cache-Control} header the storage sends with the object. */
    void setCacheControl(String objectName, String value);

    /** Removes the object. Not an error when it does not exist. */
    void delete(String objectName);
}
