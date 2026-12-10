package org.example.website.platform;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.example.website.platform.api.access.Access;
import org.example.website.platform.api.access.AccessLevel;
import org.example.website.platform.api.errors.AccessDenied;
import org.example.website.platform.api.errors.Conflict;
import org.example.website.platform.api.errors.InvalidInput;
import org.example.website.platform.api.errors.ResourceNotFound;
import org.example.website.platform.api.errors.ServiceUnavailable;
import org.example.website.platform.api.pages.PublicCache;

/** Test only: endpoints that fail in every way the website must handle. */
@Path("/test-only/errors")
@Access(AccessLevel.PUBLIC)
public class ErrorProbeResource {

    public static final String SECRET = "internal-detail-4711";

    @GET
    @Path("denied")
    @Produces({MediaType.TEXT_HTML, MediaType.APPLICATION_JSON})
    public String denied() {
        throw new AccessDenied(SECRET);
    }

    @GET
    @Path("missing")
    @Produces({MediaType.TEXT_HTML, MediaType.APPLICATION_JSON})
    public String missing() {
        throw new ResourceNotFound(SECRET);
    }

    @GET
    @Path("invalid")
    @Produces({MediaType.TEXT_HTML, MediaType.APPLICATION_JSON})
    public String invalid() {
        throw new InvalidInput(SECRET);
    }

    @GET
    @Path("conflict")
    @Produces({MediaType.TEXT_HTML, MediaType.APPLICATION_JSON})
    public String conflict() {
        throw new Conflict(SECRET);
    }

    /** A page that may be cached when it works, but fails. */
    @GET
    @Path("cacheable-but-failing")
    @PublicCache(seconds = 60)
    @Produces({MediaType.TEXT_HTML, MediaType.APPLICATION_JSON})
    public String cacheableButFailing() {
        throw new ServiceUnavailable(SECRET);
    }

    @GET
    @Path("unavailable")
    @Produces({MediaType.TEXT_HTML, MediaType.APPLICATION_JSON})
    public String unavailable() {
        throw new ServiceUnavailable(SECRET);
    }

    @GET
    @Path("crash")
    @Produces({MediaType.TEXT_HTML, MediaType.APPLICATION_JSON})
    public String crash() {
        throw new IllegalStateException(SECRET);
    }

    @POST
    @Path("post-only")
    public String postOnly() {
        return "ok";
    }
}
