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
import java.util.Locale;
import java.util.Optional;
import org.example.website.accounts.api.login.CurrentUser;
import org.example.website.accounts.api.login.LoginService;
import org.example.website.accounts.api.login.SessionCookie;
import org.example.website.accounts.api.rules.AccountsRules;
import org.example.website.accounts.api.rules.PasswordPolicy;
import org.example.website.accounts.api.users.AccountService;
import org.example.website.accounts.api.users.CurrentPasswordIncorrect;
import org.example.website.accounts.api.users.Role;
import org.example.website.accounts.api.users.UserSummary;
import org.example.website.platform.api.access.Access;
import org.example.website.platform.api.access.AccessLevel;
import org.example.website.platform.api.errors.AccessDenied;
import org.example.website.platform.api.errors.InvalidInput;
import org.example.website.platform.api.pages.Pages;
import org.example.website.platform.api.request.ClientAddress;
import org.jboss.resteasy.reactive.RestCookie;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.RestQuery;

/**
 * The My account page: the user's email address and role, and changing their own password (ACC-1 to
 * ACC-9).
 */
@Path("/account")
@Access(AccessLevel.MEMBER)
@Produces(MediaType.TEXT_HTML)
public class AccountResource {

    /** The page (ARC-13): a misspelled or missing value is a build error. */
    @CheckedTemplate(basePath = "accounts")
    record account(
            String currentPath,
            String email,
            String role,
            boolean isMaster,
            boolean changed,
            String currentError,
            String newError,
            String confirmError,
            int min,
            int max)
            implements TemplateInstance {}

    @Inject AccountService account;
    @Inject CurrentUser currentUser;
    @Inject PasswordPolicy policy;
    @Inject ClientAddress clientAddress;

    @GET
    public Response show(@RestQuery String notice) {
        return page(200, "password-changed".equals(notice), null, null, null);
    }

    @POST
    public Response changePassword(
            @RestCookie(SessionCookie.NAME) String sessionToken,
            @RestForm String current,
            @RestForm String password,
            @RestForm String password2) {
        UserSummary user = currentUser.require();
        if (user.role() == Role.MASTER) {
            throw new AccessDenied("The master password is not changed on the website"); // ACC-8
        }
        // Messages next to the fields (ACC-5). The service checks every rule again.
        String currentError =
                current == null || current.isEmpty() ? "Enter your current password" : null;
        Optional<String> rule = policy.problem(password);
        String newError = rule.orElse(null);
        String confirmError = null;
        if (newError == null && currentError == null && password.equals(current)) {
            newError = "The new password must be different from the current one";
        }
        if (newError == null && !password.equals(password2)) {
            confirmError = "The passwords are not the same";
        }
        if (currentError != null || newError != null || confirmError != null) {
            return page(400, false, currentError, newError, confirmError);
        }
        try {
            String newToken =
                    account.changePassword(
                            sessionToken,
                            current,
                            password,
                            clientAddress.current().orElse("unknown"));
            // Too many attempts give HTTP 429 through the error mapper
            return Response.fromResponse(Pages.seeOther("/account", "password-changed"))
                    .cookie(sessionCookie(newToken))
                    .build();
        } catch (CurrentPasswordIncorrect e) {
            // One general message (ACC-4); the passwords are never shown again
            return page(400, false, "The current password is not correct", null, null);
        } catch (InvalidInput e) {
            return page(400, false, null, "That password cannot be used, choose another one", null);
        }
    }

    private Response page(
            int status,
            boolean changed,
            String currentError,
            String newError,
            String confirmError) {
        UserSummary user = currentUser.require();
        return Pages.html(
                new account(
                        "/account",
                        user.email(),
                        user.role().name().charAt(0)
                                + user.role().name().substring(1).toLowerCase(Locale.ROOT),
                        user.role() == Role.MASTER,
                        changed,
                        currentError,
                        newError,
                        confirmError,
                        AccountsRules.NEW_PASSWORD_MIN,
                        AccountsRules.PASSWORD_MAX),
                status);
    }

    /** The new session of this device: the same kind of cookie as at login (LOG-11). */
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
}
