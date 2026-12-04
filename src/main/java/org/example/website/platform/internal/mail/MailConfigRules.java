package org.example.website.platform.internal.mail;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The email settings rules that involve several settings or the launch mode. The rules for single
 * settings are annotations on {@link MailConfig}. Messages never contain the values.
 */
final class MailConfigRules {

    private MailConfigRules() {}

    static List<String> problems(
            String provider,
            boolean allowOutbox,
            boolean production,
            Optional<String> brevoApiKey,
            String brevoUrl) {
        List<String> problems = new ArrayList<>();
        boolean brevo = "brevo".equals(provider);
        if ("outbox".equals(provider) && production && !allowOutbox) {
            problems.add("MAIL_PROVIDER=outbox sends nothing and is not allowed in production");
        }
        if (brevo && brevoApiKey.filter(key -> key.length() >= 20).isEmpty()) {
            problems.add("BREVO_API_KEY is required for MAIL_PROVIDER=brevo");
        }
        if (brevo && (brevoUrl == null || !brevoUrl.startsWith("https://")) && production) {
            problems.add("mail.brevo-url must be an https:// address");
        }
        return problems;
    }
}
