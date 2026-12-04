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
import org.example.website.accounts.api.login.CurrentUser;
import org.example.website.accounts.api.login.LoginResult;
import org.example.website.accounts.api.login.LoginService;
import org.example.website.accounts.api.login.SessionCookie;
import org.example.website.accounts.api.rules.AccountsRules;
import org.example.website.platform.api.access.Access;
import org.example.website.platform.api.access.AccessLevel;
import org.example.website.platform.api.pages.NoStore;
import org.example.website.platform.api.pages.Pages;
import org.example.website.platform.api.request.ClientAddress;
import org.example.website.platform.api.request.ReturnPath;
import org.jboss.resteasy.reactive.RestCookie;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.RestQuery;

/** The login page and logging out (LOG-1 to LOG-12). Never cached (LOG-12). */
@Path("/")
@Access(AccessLevel.PUBLIC)
@NoStore
@Produces(MediaType.TEXT_HTML)
public class LoginResource {

    /** Where a user lands after logging in when no page was asked for (LOG-4). */
    static final String DEFAULT_PAGE = "/members";

    static final String GENERAL_ERROR = "Email address or password is incorrect";
    static final String TOO_MANY_ATTEMPTS = "Too many attempts, try again in a moment";

    /** The login page (ARC-13): a misspelled or missing value is a build error. */
    @CheckedTemplate(basePath = "accounts")
    record login(
            String currentPath,
            String notice,
            String email,
            String emailError,
            String passwordError,
            String generalError,
            String returnTo,
            int emailMax,
            int passwordMax)
            implements TemplateInstance {}

    @Inject LoginService loginService;
    @Inject CurrentUser currentUser;
    @Inject ClientAddress clientAddress;

    @GET
    @Path("login")
    public Response show(@RestQuery("return") String returnTo, @RestQuery String notice) {
        if (currentUser.current().isPresent()) {
            return Pages.seeOther(DEFAULT_PAGE); // LOG-7
        }
        return page(200, noticeText(notice), "", null, null, null, returnTo);
    }

    @POST
    @Path("login")
    public Response submit(
            @RestForm String email,
            @RestForm String password,
            @RestForm("return") String returnTo,
            @RestCookie(SessionCookie.NAME) String oldSessionToken) {
        String shownEmail = email == null ? "" : email.strip();
        String normalized = AccountsRules.normalizeEmail(email);

        // Format errors are shown next to the field. They do not depend on any account (LOG-5).
        String emailError = null;
        if (normalized.isEmpty()) {
            emailError = "Enter your email address";
        } else if (!AccountsRules.validEmail(normalized)) {
            emailError = "Enter a valid email address";
        }
        String passwordError =
                password == null || password.isEmpty() ? "Enter your password" : null;
        if (emailError != null || passwordError != null) {
            return page(400, null, shownEmail, emailError, passwordError, null, returnTo);
        }

        LoginResult result =
                loginService.login(email, password, clientAddress.current().orElse("unknown"));
        if (result instanceof LoginResult.Throttled throttled) {
            // HTTP 429 with the wait (LOG-13). The address stays; the password is not shown again.
            long seconds = Math.max(1, (throttled.retryAfter().toMillis() + 999) / 1000);
            return Response.fromResponse(
                            page(429, null, shownEmail, null, null, TOO_MANY_ATTEMPTS, returnTo))
                    .header("Retry-After", seconds)
                    .build();
        }
        if (result instanceof LoginResult.LoggedIn loggedIn) {
            // A session from before the login is ended, so it cannot be used afterwards
            if (oldSessionToken != null) {
                loginService.logout(oldSessionToken);
            }
            String target = ReturnPath.sanitize(returnTo).orElse(DEFAULT_PAGE);
            return Response.fromResponse(Pages.seeOther(target))
                    .cookie(sessionCookie(loggedIn.sessionToken()))
                    .build();
        }
        // One message for every kind of failure (LOG-5): the address stays, the password is emptied
        return page(200, null, shownEmail, null, null, GENERAL_ERROR, returnTo);
    }

    /**
     * Logging out is allowed for everyone, so a second click or an expired session does no harm.
     */
    @POST
    @Path("logout")
    public Response logout(@RestCookie(SessionCookie.NAME) String sessionToken) {
        if (sessionToken != null) {
            loginService.logout(sessionToken);
        }
        return Response.fromResponse(Pages.seeOther("/"))
                .cookie(expiredSessionCookie())
                .header("Clear-Site-Data", "\"cookies\"") // HRD-8
                .build();
    }

    /** Only a notice from this list is shown: the page never repeats text from the address. */
    private static String noticeText(String key) {
        return "password-set".equals(key) ? "Your password is set. You can log in now." : null;
    }

    private static Response page(
            int status,
            String notice,
            String email,
            String emailError,
            String passwordError,
            String generalError,
            String returnTo) {
        return Pages.html(
                new login(
                        "/login",
                        notice,
                        email,
                        emailError,
                        passwordError,
                        generalError,
                        ReturnPath.sanitize(returnTo).orElse(null),
                        AccountsRules.EMAIL_MAX,
                        AccountsRules.PASSWORD_MAX),
                status);
    }

    private static NewCookie sessionCookie(String token) {
        return new NewCookie.Builder(SessionCookie.NAME)
                .value(token)
                .path("/")
                .maxAge((int) LoginService.SESSION_LIFETIME.toSeconds())
                .httpOnly(true)
                .secure(true)
                .sameSite(NewCookie.SameSite.LAX)
                .build();
    }

    private static NewCookie expiredSessionCookie() {
        return new NewCookie.Builder(SessionCookie.NAME)
                .value("")
                .path("/")
                .maxAge(0)
                .httpOnly(true)
                .secure(true)
                .sameSite(NewCookie.SameSite.LAX)
                .build();
    }
}
