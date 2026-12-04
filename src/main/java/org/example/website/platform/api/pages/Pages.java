package org.example.website.platform.api.pages;

import io.quarkus.qute.TemplateInstance;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.UUID;
import org.example.website.platform.api.errors.ResourceNotFound;

/**
 * The responses that every web class builds (ARC-3, SIM-8): a page, a redirect after a form, a JSON
 * answer and an ID from the address. A helper, not a base class. The {@code Cache-Control} header
 * is not set here: {@code PrivateCacheFilter} sets it for every page that needs a login and for
 * every logged-in visitor.
 */
public final class Pages {

    /** The body of a JSON error: {@code {"error": "…"}}, which the upload scripts show. */
    public record JsonError(String error) {}

    private Pages() {}

    /** A rendered page with status 200. */
    public static Response html(TemplateInstance page) {
        return html(page, 200);
    }

    /** A rendered page, for example with status 400 when a form has an error. */
    public static Response html(TemplateInstance page, int status) {
        return Response.status(status).type(MediaType.TEXT_HTML_TYPE).entity(page.render()).build();
    }

    /** "See other" (303) to an address, for example after a form or to a signed file address. */
    public static Response seeOther(String location) {
        return Response.status(Response.Status.SEE_OTHER).header("Location", location).build();
    }

    /** "See other" (303) to a page of this site with a notice that the page shows. */
    public static Response seeOther(String path, String noticeKey) {
        return seeOther(path + "?notice=" + noticeKey);
    }

    /** A JSON answer; the body is a record. */
    public static Response json(int status, Object body) {
        return Response.status(status).type(MediaType.APPLICATION_JSON_TYPE).entity(body).build();
    }

    /** A 400 with {@code {"error": message}}. */
    public static Response jsonError(String message) {
        return json(400, new JsonError(message));
    }

    /**
     * The ID in an address. Anything that is not a UUID in its usual form is a 404 before anything
     * is looked up (HRD-3).
     */
    public static UUID uuidOrNotFound(String id) {
        try {
            if (id == null || id.length() != 36) {
                throw new IllegalArgumentException();
            }
            return UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            throw new ResourceNotFound("Not an ID");
        }
    }
}
