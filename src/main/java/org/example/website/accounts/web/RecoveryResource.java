package org.example.website.accounts.web;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.NewCookie;
import jakarta.ws.rs.core.Response;
import java.util.Optional;
import org.example.website.accounts.api.recovery.RecoveryLinkInvalid;
import org.example.website.accounts.api.recovery.RecoveryService;
import org.example.website.accounts.api.rules.AccountsRules;
import org.example.website.accounts.api.rules.PasswordPolicy;
import org.example.website.platform.api.access.Access;
import org.example.website.platform.api.access.AccessLevel;
import org.example.website.platform.api.errors.InvalidInput;
import org.example.website.platform.api.pages.NoStore;
import org.example.website.platform.api.pages.Pages;
import org.example.website.platform.api.request.ClientAddress;
import org.jboss.resteasy.reactive.RestCookie;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.RestQuery;

/**
 * Password recovery: asking for an email, opening the link and choosing a password (USR-16 to
 * USR-23, HRD-1, HRD-2).
 *
 * <p>The link in the email carries the token. Opening it puts the token in a short-lived cookie and
 * redirects to a page without the token in the address, so it cannot stay in the history of the
 * browser or leak through the {@code Referer} header. These pages send {@code Referrer-Policy:
 * no-referrer} and are never cached.
 */
@Path("/")
@Access(AccessLevel.PUBLIC)
@NoStore
@Produces(MediaType.TEXT_HTML)
public class RecoveryResource {

    /**
     * Not a login cookie: it only holds the recovery link between the two steps, for 15 minutes.
     */
    static final String COOKIE = "__Host-recovery";

    static final int COOKIE_SECONDS = 15 * 60;

    // The pages (ARC-13): a misspelled or missing value is a build error. The file names have a
    // hyphen, which the record names cannot have, so each record names its template.

    /** Step 1: asking for the email. */
    @CheckedTemplate(basePath = "accounts", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record forgotPassword(
            String currentPath, String email, String emailError, boolean sent, int emailMax)
            implements TemplateInstance {}

    /** Step 3: choosing a password. */
    @CheckedTemplate(basePath = "accounts", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record setPassword(
            String currentPath, String passwordError, String confirmError, int min, int max)
            implements TemplateInstance {}

    /** A link that is unknown, used or expired. */
    @CheckedTemplate(basePath = "accounts", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record recoveryInvalid(String currentPath) implements TemplateInstance {}

    @Inject RecoveryService recovery;
    @Inject PasswordPolicy policy;
    @Inject ClientAddress clientAddress;

    // Step 1: ask for an email (USR-17, USR-18)

    @GET
    @Path("forgot-password")
    public Response showRequest() {
        return forgot(200, "", null, false);
    }

    @POST
    @Path("forgot-password")
    public Response submitRequest(@RestForm String email) {
        String shown = email == null ? "" : email.strip();
        String normalized = AccountsRules.normalizeEmail(email);
        String error = null;
        if (normalized.isEmpty()) {
            error = "Enter your email address";
        } else if (!AccountsRules.validEmail(normalized)) {
            error = "Enter a valid email address";
        }
        if (error != null) {
            return forgot(400, shown, error, false);
        }
        // Too many requests give HTTP 429 through the error mapper. Everything else, with or
        // without an account, gives this one answer (USR-18).
        recovery.request(email, address());
        return forgot(200, "", null, true);
    }

    // Step 2: the link from the email (USR-19, HRD-2)

    @GET
    @Path("reset-password")
    public Response openLink(@RestQuery String token) {
        if (!recovery.isValid(token, address())) {
            return invalid();
        }
        // The page without the token in the address
        return noReferrer(Pages.seeOther("/set-password"), cookie(token, COOKIE_SECONDS));
    }

    // Step 3: choose a password (USR-20, USR-21)

    @GET
    @Path("set-password")
    public Response showSetPassword(@RestCookie(COOKIE) String token) {
        if (!recovery.isValid(token, address())) {
            return invalid();
        }
        return setPassword(200, null, null);
    }

    @POST
    @Path("set-password")
    public Response submitSetPassword(
            @RestCookie(COOKIE) String token,
            @RestForm String password,
            @RestForm String password2) {
        if (!recovery.isValid(token, address())) {
            return invalid();
        }
        // The rules are checked here for messages next to the fields, and again by the service
        Optional<String> problem = policy.problem(password);
        if (problem.isPresent()) {
            return setPassword(400, problem.get(), null);
        }
        if (!password.equals(password2)) {
            return setPassword(400, null, "The passwords are not the same");
        }
        try {
            recovery.complete(token, password, address());
        } catch (RecoveryLinkInvalid e) {
            return invalid();
        } catch (InvalidInput e) {
            return setPassword(400, "That password cannot be used, choose another one", null);
        }
        return noReferrer(Pages.seeOther("/login", "password-set"), cookie("", 0));
    }

    // Helpers

    private String address() {
        return clientAddress.current().orElse("unknown");
    }

    private Response forgot(int status, String email, String error, boolean sent) {
        return noReferrer(
                Pages.html(
                        new forgotPassword(
                                "/forgot-password", email, error, sent, AccountsRules.EMAIL_MAX),
                        status));
    }

    private Response setPassword(int status, String passwordError, String confirmError) {
        return noReferrer(
                Pages.html(
                        new setPassword(
                                "/set-password",
                                passwordError,
                                confirmError,
                                AccountsRules.NEW_PASSWORD_MIN,
                                AccountsRules.PASSWORD_MAX),
                        status));
    }

    private Response invalid() {
        return noReferrer(Pages.html(new recoveryInvalid("/forgot-password"), 400));
    }

    /**
     * The address of these pages is not sent to other sites (HRD-2). They are never cached either
     * ({@link NoStore}).
     */
    private static Response noReferrer(Response response, NewCookie... cookies) {
        return Response.fromResponse(response)
                .header("Referrer-Policy", "no-referrer")
                .cookie(cookies)
                .build();
    }

    private static NewCookie cookie(String token, int seconds) {
        return new NewCookie.Builder(COOKIE)
                .value(token == null ? "" : token)
                .path("/")
                .maxAge(seconds)
                .httpOnly(true)
                .secure(true)
                // Lax, not Strict: the link in the email is a visit from another site, and the
                // cookie must come back on the redirect that follows
                .sameSite(NewCookie.SameSite.LAX)
                .build();
    }
}
