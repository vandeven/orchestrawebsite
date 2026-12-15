package org.example.website.site.web;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.example.website.content.api.texts.EditableText;
import org.example.website.content.api.texts.EditableTexts;
import org.example.website.content.api.texts.TextKey;
import org.example.website.platform.api.access.Access;
import org.example.website.platform.api.access.AccessLevel;
import org.example.website.platform.api.pages.Pages;
import org.example.website.platform.api.pages.PublicCache;

/** The Agenda page (AGE-1 to AGE-3): one editable text, or a friendly message when it is empty. */
@Path("/agenda")
@Access(AccessLevel.PUBLIC)
public class AgendaResource {

    /** The page (ARC-13): a misspelled or missing value is a build error. */
    @CheckedTemplate(basePath = "site")
    record agenda(String currentPath, EditableText text) implements TemplateInstance {}

    @Inject EditableTexts texts;

    @GET
    @Produces(MediaType.TEXT_HTML)
    @PublicCache(seconds = AboutResource.PUBLIC_SECONDS)
    public Response show() {
        return Pages.html(new agenda("/agenda", texts.get(TextKey.AGENDA)));
    }
}
