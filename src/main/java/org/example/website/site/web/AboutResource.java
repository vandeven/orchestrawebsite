package org.example.website.site.web;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.net.URI;
import org.example.website.content.api.texts.EditableText;
import org.example.website.content.api.texts.EditableTexts;
import org.example.website.content.api.texts.TextKey;
import org.example.website.platform.api.access.Access;
import org.example.website.platform.api.access.AccessLevel;
import org.example.website.platform.api.pages.Pages;
import org.example.website.platform.api.pages.PublicCache;

/**
 * The About page, the home page of the website (ABO-1 to ABO-8): one editable text under a fixed
 * title. The old address {@code /about} sends visitors on for good.
 */
@Path("/")
@Access(AccessLevel.PUBLIC)
public class AboutResource {

    /** Short browser cache for anonymous visitors (ABO-7). Logged-in visitors get no-store. */
    static final int PUBLIC_SECONDS = 60;

    /** The page (ARC-13): a misspelled or missing value is a build error. */
    @CheckedTemplate(basePath = "site")
    record about(String currentPath, EditableText text) implements TemplateInstance {}

    @Inject EditableTexts texts;

    @GET
    @Produces(MediaType.TEXT_HTML)
    @PublicCache(seconds = PUBLIC_SECONDS)
    public Response home() {
        return Pages.html(new about("/", texts.get(TextKey.ABOUT)));
    }

    /** A permanent move, unlike the "see other" of {@link Pages}. */
    @GET
    @Path("about")
    public Response oldAddress() {
        return Response.status(Response.Status.MOVED_PERMANENTLY).location(URI.create("/")).build();
    }
}
