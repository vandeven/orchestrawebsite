package org.example.website.site.web;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import org.example.website.accounts.api.login.LoginService;
import org.example.website.accounts.api.recovery.RecoveryService;
import org.example.website.platform.api.LegalConfig;
import org.example.website.platform.api.access.Access;
import org.example.website.platform.api.access.AccessLevel;
import org.example.website.platform.api.pages.Pages;
import org.example.website.platform.api.pages.PublicCache;

/**
 * The privacy, cookies and terms of use pages (LEG-1 to LEG-10). The texts are in the templates, in
 * the source code, and change through a reviewed change. The retention periods come from the same
 * values the application uses.
 */
@Path("/")
@Access(AccessLevel.PUBLIC)
@Produces(MediaType.TEXT_HTML)
@PublicCache(seconds = AboutResource.PUBLIC_SECONDS)
public class LegalResource {

    /** The date the texts were last changed. Change it with the text (LEG-2). */
    static final LocalDate UPDATED = LocalDate.of(2026, 11, 23);

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);

    /** The cookies the website sets (LEG-6). A test checks that no other cookie is ever set. */
    public record CookieInfo(String name, String purpose, String lifetime) {}

    /** One line of the retention table (LEG-4). */
    public record Retention(String data, String kept) {}

    // The pages (ARC-13): a misspelled or missing value is a build error

    @CheckedTemplate(basePath = "site")
    record privacy(
            String currentPath, String updated, String privacyEmail, List<Retention> retention)
            implements TemplateInstance {}

    @CheckedTemplate(basePath = "site")
    record cookies(String currentPath, String updated, List<CookieInfo> cookies)
            implements TemplateInstance {}

    @CheckedTemplate(basePath = "site")
    record terms(String currentPath, String updated) implements TemplateInstance {}

    @Inject LegalConfig legal;

    @GET
    @Path("privacy")
    public Response privacy() {
        return Pages.html(
                new privacy("/privacy", UPDATED.format(DATE), legal.privacyEmail(), retention()));
    }

    @GET
    @Path("cookies")
    public Response cookies() {
        return Pages.html(new cookies("/cookies", UPDATED.format(DATE), cookieList()));
    }

    @GET
    @Path("terms")
    public Response terms() {
        return Pages.html(new terms("/terms", UPDATED.format(DATE)));
    }

    /** The cookies, with lifetimes from the values the application really uses. */
    List<CookieInfo> cookieList() {
        return List.of(
                new CookieInfo(
                        "__Host-session",
                        "Keeps you logged in after you log in. Strictly necessary.",
                        "At most " + words(LoginService.SESSION_LIFETIME)),
                new CookieInfo(
                        "__Host-recovery",
                        "Remembers that you opened your password link while you choose a new"
                                + " password. Strictly necessary.",
                        "15 minutes"));
    }

    /** The retention table of the privacy page (LEG-4). */
    List<Retention> retention() {
        return List.of(
                new Retention(
                        "Account (email address, role, password hash, dates)",
                        "Until the person is removed"),
                new Retention("Login session", "At most " + words(LoginService.SESSION_LIFETIME)),
                new Retention("Password recovery link", words(RecoveryService.LINK_LIFETIME)),
                new Retention(
                        "Application logs and the admin audit trail",
                        legal.logRetentionDays() + " days"),
                new Retention("Database backups", legal.backupRetentionDays() + " days"),
                new Retention("Deleted member files and songs", legal.deletedFilesDays() + " days"),
                new Retention("Contact form messages", "Not stored on the website"));
    }

    /** {@code 24 hours} is written as "1 day", {@code 1 hour} as "1 hour". */
    static String words(Duration duration) {
        long hours = duration.toHours();
        if (hours >= 24 && hours % 24 == 0) {
            long days = hours / 24;
            return days + (days == 1 ? " day" : " days");
        }
        return hours + (hours == 1 ? " hour" : " hours");
    }
}
