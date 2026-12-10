package org.example.website.content.web;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.example.website.accounts.api.login.CurrentUser;
import org.example.website.content.api.images.Image;
import org.example.website.content.api.images.ImageInfo;
import org.example.website.content.api.images.ImageLibrary;
import org.example.website.content.api.images.UploadTicket;
import org.example.website.content.api.texts.TextKey;
import org.example.website.platform.api.access.Access;
import org.example.website.platform.api.access.AccessLevel;
import org.example.website.platform.api.errors.InvalidInput;
import org.example.website.platform.api.errors.ResourceNotFound;
import org.example.website.platform.api.pages.Pages;
import org.example.website.platform.api.support.AmsterdamTime;
import org.jboss.resteasy.reactive.RestPath;
import org.jboss.resteasy.reactive.RestQuery;

/**
 * The image library for admins and the master (EDT-9 to EDT-17): the overview, the two requests the
 * browser makes to upload an image straight to storage, and deleting with a confirmation. The
 * browser resizes the image first (EDT-11); the server checks the file itself (HRD-4).
 */
@Path("/edit/images")
@Access(AccessLevel.ADMIN)
public class ImageResource {

    @Inject ImageLibrary library;
    @Inject CurrentUser currentUser;

    private static final Map<String, String> NOTICES =
            Map.of(
                    "added", "The image has been added to the library.",
                    "deleted", "The image has been deleted for good.");

    /** One image in the overview, with the size in kilobytes and the date in Amsterdam time. */
    public record Row(
            String id,
            String url,
            String alt,
            boolean decorative,
            int width,
            int height,
            String size,
            String uploaded,
            boolean unused,
            String usedIn) {}

    // The pages (ARC-13): a misspelled or missing value is a build error

    /** The library with the form to add an image. */
    @CheckedTemplate(basePath = "content")
    record images(String currentPath, List<Row> rows, String notice, int altMax)
            implements TemplateInstance {}

    /** Deleting asks first and names the texts that still use the image (EDT-16). */
    @CheckedTemplate(basePath = "content", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record imageDelete(String currentPath, Row image, boolean used) implements TemplateInstance {}

    // The JSON of the two upload requests (ARC-10), read by image-upload.js

    /** Asking for an upload address. A missing size counts as no size. */
    public record UploadRequest(String contentType, Long size) {}

    /** The upload address, the headers the browser must send with it and the new image's ID. */
    public record UploadResponse(String id, String uploadUrl, Map<String, String> headers) {

        public UploadResponse {
            headers = Map.copyOf(headers);
        }
    }

    /** Reporting a finished upload, with the description. */
    public record CompleteRequest(String contentType, String alt, Boolean decorative) {}

    /** The image as the editor inserts it. */
    public record CompleteResponse(String id, String url, String alt, int width, int height) {}

    @GET
    @Produces(MediaType.TEXT_HTML)
    public Response overview(@RestQuery String notice) {
        List<Row> rows = new ArrayList<>();
        for (ImageInfo info : library.list()) {
            rows.add(row(info));
        }
        return Pages.html(
                new images(
                        "/edit",
                        rows,
                        notice == null ? null : NOTICES.get(notice),
                        ImageLibrary.ALT_MAX));
    }

    // The two requests of an upload (HOS-14): an address to upload to, and "it is there"

    @POST
    @Path("upload-url")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response uploadUrl(UploadRequest request) {
        UploadRequest asked = request == null ? new UploadRequest(null, null) : request;
        try {
            UploadTicket ticket =
                    library.requestUpload(
                            asked.contentType(),
                            asked.size() == null ? -1L : asked.size(),
                            currentUser.require());
            return Pages.json(
                    200,
                    new UploadResponse(
                            ticket.id().toString(), ticket.uploadUrl(), ticket.headers()));
        } catch (InvalidInput e) {
            // The messages for images are fixed texts for people, never values
            return Pages.jsonError(e.getMessage());
        }
    }

    @POST
    @Path("{id}/complete")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response complete(@RestPath String id, CompleteRequest request) {
        CompleteRequest done = request == null ? new CompleteRequest(null, null, null) : request;
        try {
            Image image =
                    library.complete(
                            Pages.uuidOrNotFound(id),
                            done.contentType(),
                            done.alt(),
                            Boolean.TRUE.equals(done.decorative()),
                            currentUser.require());
            return Pages.json(
                    200,
                    new CompleteResponse(
                            image.id().toString(),
                            image.url(),
                            image.alt(),
                            image.width(),
                            image.height()));
        } catch (InvalidInput e) {
            return Pages.jsonError(e.getMessage());
        }
    }

    // Deleting (EDT-16): a confirmation that names the texts that still use the image

    @GET
    @Path("{id}/delete")
    @Produces(MediaType.TEXT_HTML)
    public Response confirmDelete(@RestPath String id) {
        ImageInfo info =
                library.find(Pages.uuidOrNotFound(id))
                        .orElseThrow(() -> new ResourceNotFound("No such image"));
        return Pages.html(new imageDelete("/edit", row(info), !info.unused()));
    }

    @POST
    @Path("{id}/delete")
    public Response delete(@RestPath String id) {
        library.delete(Pages.uuidOrNotFound(id), currentUser.require());
        return Pages.seeOther("/edit/images", "deleted");
    }

    // Helpers

    static Row row(ImageInfo info) {
        Image image = info.image();
        List<String> names = info.usedIn().stream().map(TextKey::title).toList();
        return new Row(
                image.id().toString(),
                image.url(),
                image.alt(),
                image.alt().isEmpty(),
                image.width(),
                image.height(),
                size(image.sizeBytes()),
                AmsterdamTime.date(image.uploadedAt()),
                info.unused(),
                String.join(", ", names));
    }

    static String size(long bytes) {
        if (bytes < 1024 * 1024) {
            return Math.max(1, Math.round(bytes / 1024.0)) + " KB";
        }
        return String.format(java.util.Locale.ENGLISH, "%.1f MB", bytes / (1024.0 * 1024.0));
    }
}
