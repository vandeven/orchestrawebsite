package org.example.website.site.web;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.Map;
import org.example.website.contact.api.ContactMessages;
import org.example.website.content.api.texts.EditableText;
import org.example.website.content.api.texts.EditableTexts;
import org.example.website.content.api.texts.TextKey;
import org.example.website.platform.api.access.Access;
import org.example.website.platform.api.access.AccessLevel;
import org.example.website.platform.api.errors.InvalidInput;
import org.example.website.platform.api.errors.ServiceUnavailable;
import org.example.website.platform.api.errors.TooManyRequests;
import org.example.website.platform.api.pages.NoStore;
import org.example.website.platform.api.pages.Pages;
import org.example.website.platform.api.pages.PublicCache;
import org.example.website.platform.api.request.ClientAddress;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.RestQuery;

/**
 * The Become a member page (BAM-1 to BAM-17): the page text, the audition section when there is
 * audition text, and the contact form. The form sends its data to this address; the page itself is
 * the same for everyone and is cached for a short time for anonymous visitors. An answer to the
 * form holds what the visitor typed, so it is never cached.
 */
@Path("/become-a-member")
@Access(AccessLevel.PUBLIC)
@Produces(MediaType.TEXT_HTML)
public class BecomeMemberResource {

    /** The page (ARC-13): a misspelled or missing value is a build error. */
    @CheckedTemplate(basePath = "site", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record becomeAMember(
            String currentPath,
            EditableText text,
            EditableText audition,
            String email,
            String subject,
            String message,
            boolean hasProblems,
            String emailError,
            String subjectError,
            String messageError,
            String generalError,
            boolean sent,
            int subjectMax,
            int messageMax)
            implements TemplateInstance {}

    @Inject EditableTexts texts;
    @Inject ContactMessages contact;
    @Inject ClientAddress clientAddress;

    @GET
    @PublicCache(seconds = AboutResource.PUBLIC_SECONDS)
    public Response show(@RestQuery String notice) {
        boolean sent = "sent".equals(notice);
        return render(200, "", "", "", Map.of(), null, sent);
    }

    @POST
    @NoStore
    public Response send(
            @RestForm String email,
            @RestForm String subject,
            @RestForm String message,
            @RestForm String website) {
        String shownEmail = email == null ? "" : email.strip();
        String shownSubject = subject == null ? "" : subject;
        String shownMessage = message == null ? "" : message;
        // The hidden field is for programs only: when it is filled in, the message is dropped and
        // the sender sees the normal confirmation (BAM-16)
        if (website != null && !website.isBlank()) {
            return sentRedirect();
        }
        Map<String, String> problems = contact.problems(email, subject, message);
        if (!problems.isEmpty()) {
            return render(400, shownEmail, shownSubject, shownMessage, problems, null, false);
        }
        try {
            contact.send(email, subject, message, clientAddress.current().orElse(null));
            return sentRedirect();
        } catch (TooManyRequests e) {
            return render(
                    429,
                    shownEmail,
                    shownSubject,
                    shownMessage,
                    Map.of(),
                    "You have sent too many messages. Please try again later.",
                    false);
        } catch (ServiceUnavailable e) {
            return render(
                    503,
                    shownEmail,
                    shownSubject,
                    shownMessage,
                    Map.of(),
                    "Your message could not be sent. Please try again later, or use the email address above.",
                    false);
        } catch (InvalidInput e) {
            return render(
                    400,
                    shownEmail,
                    shownSubject,
                    shownMessage,
                    Map.of(),
                    "Check your message and try again.",
                    false);
        }
    }

    private static Response sentRedirect() {
        return Pages.seeOther("/become-a-member?notice=sent#contact");
    }

    private Response render(
            int status,
            String email,
            String subject,
            String message,
            Map<String, String> problems,
            String generalError,
            boolean sent) {
        var both = texts.getAll(TextKey.BECOME_A_MEMBER, TextKey.AUDITION);
        return Pages.html(
                new becomeAMember(
                        "/become-a-member",
                        both.get(TextKey.BECOME_A_MEMBER),
                        both.get(TextKey.AUDITION),
                        email,
                        subject,
                        message,
                        !problems.isEmpty(),
                        problems.get("email"),
                        problems.get("subject"),
                        problems.get("message"),
                        generalError,
                        sent,
                        ContactMessages.SUBJECT_MAX,
                        ContactMessages.MESSAGE_MAX),
                status);
    }
}
