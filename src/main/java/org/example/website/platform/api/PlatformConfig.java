package org.example.website.platform.api;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Configuration of the platform component (ARC-11). Checked when the application starts. */
@ConfigMapping(prefix = "website")
public interface PlatformConfig {

    /**
     * A bucket address goes into the Content-Security-Policy header, so it must be a plain https
     * address ending in a slash, with nothing that could add to the policy (HRD-6): no spaces, no
     * semicolons, no wildcards and no empty path segments.
     */
    String ORIGIN = "https://(?!.*//)[A-Za-z0-9][A-Za-z0-9._~:/-]*/";

    String ORIGIN_MESSAGE = "must be an https:// address that ends with a slash";

    int ORIGIN_MAX = 200;

    /** The name of the orchestra, 1 to 100 characters (DES-1). */
    @NotBlank
    @Size(max = 100, message = "must be at most 100 characters")
    String name();

    /** The fixed address of the website, used for every link in an email (HRD-1). */
    String publicBaseUrl();

    /** DEBUG, INFO, WARNING or ERROR, not case sensitive (LGG-6). */
    @WithDefault("INFO")
    @Pattern(
            regexp = "(?i)\\s*(DEBUG|INFO|WARNING|ERROR)\\s*",
            message = "must be DEBUG, INFO, WARNING or ERROR")
    String logLevel();

    /**
     * The address of the public images bucket, with a closing slash. Pages may show images from
     * there and the editor may upload there, nothing else leaves the website (HRD-6, HOS-22).
     */
    @Size(max = ORIGIN_MAX, message = "must be at most 200 characters")
    @Pattern(regexp = ORIGIN, message = ORIGIN_MESSAGE)
    String imageOrigin();

    /**
     * The address of the private files bucket, with a closing slash. Pages may play audio from
     * there and the song management page may upload there, nothing else leaves the website (HRD-6,
     * HOS-11). The bucket itself is never public: only signed addresses work.
     */
    @Size(max = ORIGIN_MAX, message = "must be at most 200 characters")
    @Pattern(regexp = ORIGIN, message = ORIGIN_MESSAGE)
    String fileOrigin();

    /** The version of this build: the short commit ID and the build time (HOS-35). */
    @WithDefault("dev")
    String version();

    /**
     * How many proxies in front of the application add an entry to {@code X-Forwarded-For} and are
     * trusted: 0 uses the address of the connection, 1 is Cloud Run. Never more than the real
     * number of proxies, or a visitor could choose their own address.
     */
    @WithDefault("0")
    @Min(0)
    @Max(2)
    int clientIpProxyHops();

    /**
     * Where every component keeps its data (ARC-6): {@code cloud} (Firestore and Cloud Storage, the
     * default) or {@code memory}, which loses everything when the application stops. Memory has to
     * be asked for explicitly: development and tests set it, and the container smoke test, never a
     * real deployment. Environment variable {@code STORAGE}.
     */
    @WithDefault("cloud")
    Storage storage();

    /** The two places data can be kept. */
    enum Storage {
        CLOUD,
        MEMORY
    }
}
