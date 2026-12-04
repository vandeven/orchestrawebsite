package org.example.website.songs.web;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.example.website.accounts.api.login.CurrentUser;
import org.example.website.platform.api.access.Access;
import org.example.website.platform.api.access.AccessLevel;
import org.example.website.platform.api.errors.InvalidInput;
import org.example.website.platform.api.errors.ResourceNotFound;
import org.example.website.platform.api.pages.Pages;
import org.example.website.platform.api.support.AmsterdamTime;
import org.example.website.songs.api.FileType;
import org.example.website.songs.api.Song;
import org.example.website.songs.api.SongFile;
import org.example.website.songs.api.SongManagement;
import org.example.website.songs.api.SongWithFiles;
import org.example.website.songs.api.UploadTicket;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.RestQuery;

/**
 * The song management pages for admins and the master (MEM-9 to MEM-21): the overview with active
 * and archived songs, one page per song for editing and its files, and the confirmation pages for
 * deleting. Files are uploaded straight to storage by the browser with an address this class asks
 * for (MEM-18). Everything is checked again in {@link SongManagement}.
 */
@Path("/songs/manage")
@Access(AccessLevel.ADMIN)
public class SongManagementResource {

    private static final String HOME = "/songs/manage";

    @Inject SongManagement management;
    @Inject CurrentUser currentUser;

    private static final Map<String, String> NOTICES =
            Map.ofEntries(
                    Map.entry(
                            "added",
                            "The song has been added. It is active, so members see it now."),
                    Map.entry("saved", "The changes have been saved."),
                    Map.entry(
                            "archived",
                            "The song is archived. Members no longer see it. Nothing is deleted."),
                    Map.entry("unarchived", "The song is active again. Members see it now."),
                    Map.entry("deleted", "The song and all its files have been deleted."),
                    Map.entry("file-added", "The file has been added."),
                    Map.entry("file-renamed", "The name has been changed."),
                    Map.entry("file-removed", "The file has been removed."));

    // The pages (ARC-13): a misspelled or missing value is a build error

    /** The overview with the form to add a song. */
    @CheckedTemplate(basePath = "songs")
    record manage(
            String currentPath,
            List<SongRow> active,
            List<SongRow> archived,
            String notice,
            String error,
            String title,
            String notes,
            int titleMax,
            int notesMax)
            implements TemplateInstance {}

    /** One song with its files. */
    @CheckedTemplate(basePath = "songs")
    record song(
            String currentPath,
            SongRow song,
            String notice,
            String error,
            String title,
            String notes,
            int titleMax,
            int notesMax,
            int nameMax,
            List<TypeOption> types)
            implements TemplateInstance {}

    /** The confirmation page for deleting a song or removing a file. */
    @CheckedTemplate(basePath = "songs")
    record confirm(
            String currentPath,
            String heading,
            String text,
            String action,
            String button,
            String cancel)
            implements TemplateInstance {}

    /** A file as the pages show it. */
    public record FileRow(
            String id, String type, String name, String original, String size, String uploaded) {}

    /** A choice in the list of file types. */
    public record TypeOption(String code, String title, String extension) {}

    /** A song as the pages show it. */
    public record SongRow(
            String id,
            String title,
            String notes,
            boolean archived,
            String changed,
            List<FileRow> files) {

        public SongRow {
            files = List.copyOf(files);
        }
    }

    // The JSON of the two upload requests (ARC-10), read by song-upload.js

    /** Asking for an upload address. A missing size counts as no size. */
    public record UploadRequest(String type, String originalName, Long size) {}

    /** The upload address, the headers the browser must send with it and the new file's ID. */
    public record UploadResponse(String fileId, String uploadUrl, Map<String, String> headers) {

        public UploadResponse {
            headers = Map.copyOf(headers);
        }
    }

    /** Reporting a finished upload. */
    public record CompleteRequest(String type, String originalName, String displayName) {}

    /** The file that was added. */
    public record CompleteResponse(String id) {}

    // The overview (MEM-11)

    @GET
    @Produces(MediaType.TEXT_HTML)
    public Response overview(@RestQuery String notice) {
        return overview(notice(notice), null, "", "", 200);
    }

    @POST
    @Produces(MediaType.TEXT_HTML)
    public Response add(@RestForm String title, @RestForm String notes) {
        try {
            Song song = management.add(title, notes, currentUser.require());
            return Pages.seeOther(HOME + "/" + song.id(), "added");
        } catch (InvalidInput e) {
            return overview(
                    null,
                    e.getMessage(),
                    title == null ? "" : title,
                    notes == null ? "" : notes,
                    400);
        }
    }

    // One song (MEM-14, MEM-15, MEM-20)

    @GET
    @Path("{id}")
    @Produces(MediaType.TEXT_HTML)
    public Response song(@PathParam("id") String id, @RestQuery String notice) {
        return songPage(Pages.uuidOrNotFound(id), notice(notice), null, null, null, 200);
    }

    @POST
    @Path("{id}")
    @Produces(MediaType.TEXT_HTML)
    public Response edit(
            @PathParam("id") String id, @RestForm String title, @RestForm String notes) {
        UUID songId = Pages.uuidOrNotFound(id);
        try {
            management.edit(songId, title, notes, currentUser.require());
            return Pages.seeOther(HOME + "/" + songId, "saved");
        } catch (InvalidInput e) {
            return songPage(songId, null, e.getMessage(), title, notes, 400);
        }
    }

    @POST
    @Path("{id}/archive")
    public Response archive(@PathParam("id") String id) {
        management.archive(Pages.uuidOrNotFound(id), currentUser.require());
        return Pages.seeOther(HOME, "archived");
    }

    @POST
    @Path("{id}/unarchive")
    public Response unarchive(@PathParam("id") String id) {
        management.unarchive(Pages.uuidOrNotFound(id), currentUser.require());
        return Pages.seeOther(HOME, "unarchived");
    }

    // Deleting a song (MEM-13)

    @GET
    @Path("{id}/delete")
    @Produces(MediaType.TEXT_HTML)
    public Response confirmDelete(@PathParam("id") String id) {
        SongWithFiles item = management.find(Pages.uuidOrNotFound(id), currentUser.require());
        String songPath = HOME + "/" + item.song().id();
        return Pages.html(
                new confirm(
                        HOME,
                        "Delete the song",
                        "You are about to delete the song “"
                                + item.song().title()
                                + "” with its "
                                + item.files().size()
                                + " file(s). They are removed from the storage. This cannot be undone.",
                        songPath + "/delete",
                        "Delete the song",
                        songPath));
    }

    @POST
    @Path("{id}/delete")
    public Response delete(@PathParam("id") String id) {
        management.delete(Pages.uuidOrNotFound(id), currentUser.require());
        return Pages.seeOther(HOME, "deleted");
    }

    // Uploading files (MEM-15, MEM-17, MEM-18): two requests from the browser

    @POST
    @Path("{id}/files/upload-url")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response uploadUrl(@PathParam("id") String id, UploadRequest request) {
        UploadRequest asked = request == null ? new UploadRequest(null, null, null) : request;
        try {
            UploadTicket ticket =
                    management.requestUpload(
                            Pages.uuidOrNotFound(id),
                            FileType.fromCode(asked.type()).orElse(null),
                            asked.originalName(),
                            asked.size() == null ? -1L : asked.size(),
                            currentUser.require());
            return Pages.json(
                    200,
                    new UploadResponse(
                            ticket.fileId().toString(), ticket.uploadUrl(), ticket.headers()));
        } catch (InvalidInput e) {
            return Pages.jsonError(e.getMessage());
        }
    }

    @POST
    @Path("{id}/files/{fileId}/complete")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response complete(
            @PathParam("id") String id,
            @PathParam("fileId") String fileId,
            CompleteRequest request) {
        CompleteRequest done = request == null ? new CompleteRequest(null, null, null) : request;
        try {
            SongFile file =
                    management.completeUpload(
                            Pages.uuidOrNotFound(id),
                            Pages.uuidOrNotFound(fileId),
                            FileType.fromCode(done.type()).orElse(null),
                            done.originalName(),
                            done.displayName(),
                            currentUser.require());
            return Pages.json(200, new CompleteResponse(file.id().toString()));
        } catch (InvalidInput e) {
            return Pages.jsonError(e.getMessage());
        }
    }

    // Renaming and removing a file (MEM-16, MEM-21)

    @POST
    @Path("files/{fileId}/rename")
    @Produces(MediaType.TEXT_HTML)
    public Response rename(@PathParam("fileId") String fileId, @RestForm String displayName) {
        UUID id = Pages.uuidOrNotFound(fileId);
        UUID songId = songOf(id);
        try {
            management.renameFile(id, displayName, currentUser.require());
            return Pages.seeOther(HOME + "/" + songId, "file-renamed");
        } catch (InvalidInput e) {
            return songPage(songId, null, e.getMessage(), null, null, 400);
        }
    }

    @GET
    @Path("files/{fileId}/remove")
    @Produces(MediaType.TEXT_HTML)
    public Response confirmRemove(@PathParam("fileId") String fileId) {
        UUID id = Pages.uuidOrNotFound(fileId);
        UUID songId = songOf(id);
        SongWithFiles item = management.find(songId, currentUser.require());
        SongFile file =
                item.files().stream().filter(f -> f.id().equals(id)).findFirst().orElseThrow();
        return Pages.html(
                new confirm(
                        HOME,
                        "Remove the file",
                        "You are about to remove the file “"
                                + file.displayName()
                                + "” from the song “"
                                + item.song().title()
                                + "”. It is removed from the storage. This cannot be undone.",
                        HOME + "/files/" + file.id() + "/remove",
                        "Remove the file",
                        HOME + "/" + songId));
    }

    @POST
    @Path("files/{fileId}/remove")
    public Response remove(@PathParam("fileId") String fileId) {
        UUID id = Pages.uuidOrNotFound(fileId);
        UUID songId = songOf(id);
        management.removeFile(id, currentUser.require());
        return Pages.seeOther(HOME + "/" + songId, "file-removed");
    }

    // Helpers

    private static String notice(String key) {
        return key == null ? null : NOTICES.get(key);
    }

    /** The overview, also after a form with an error (then the typed values are kept). */
    private Response overview(String notice, String error, String title, String notes, int status) {
        List<SongRow> active = new ArrayList<>();
        List<SongRow> archived = new ArrayList<>();
        for (SongWithFiles item : management.all(currentUser.require())) {
            (item.song().archived() ? archived : active).add(row(item));
        }
        return Pages.html(
                new manage(
                        HOME,
                        active,
                        archived,
                        notice,
                        error,
                        title,
                        notes,
                        SongManagement.TITLE_MAX,
                        SongManagement.NOTES_MAX),
                status);
    }

    private Response songPage(
            UUID songId,
            String notice,
            String error,
            String typedTitle,
            String typedNotes,
            int status) {
        SongRow row = row(management.find(songId, currentUser.require()));
        return Pages.html(
                new song(
                        HOME,
                        row,
                        notice,
                        error,
                        typedTitle == null ? row.title() : typedTitle,
                        typedNotes == null ? row.notes() : typedNotes,
                        SongManagement.TITLE_MAX,
                        SongManagement.NOTES_MAX,
                        SongManagement.FILE_NAME_MAX,
                        List.of(FileType.values()).stream()
                                .map(t -> new TypeOption(t.code(), t.title(), t.extension()))
                                .toList()),
                status);
    }

    private UUID songOf(UUID fileId) {
        for (SongWithFiles item : management.all(currentUser.require())) {
            for (SongFile file : item.files()) {
                if (file.id().equals(fileId)) {
                    return item.song().id();
                }
            }
        }
        throw new ResourceNotFound("No such file");
    }

    private static SongRow row(SongWithFiles item) {
        Song song = item.song();
        List<FileRow> files =
                item.files().stream()
                        .map(f ->
                                new FileRow(
                                        f.id().toString(),
                                        f.type().title(),
                                        f.displayName(),
                                        f.originalName(),
                                        MemberSongsResource.size(f.sizeBytes()),
                                        AmsterdamTime.date(f.uploadedAt())))
                        .toList();
        return new SongRow(
                song.id().toString(),
                song.title(),
                song.notes(),
                song.archived(),
                AmsterdamTime.date(song.statusChangedAt()),
                files);
    }
}
