package org.example.website.platform.internal.mail;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Optional;
import org.example.website.platform.api.support.ValidEmail;

/** Configuration of the email service (ARC-11, HOS-21). Checked when the application starts. */
@ConfigMapping(prefix = "mail")
// Public because Quarkus' generated validator of the annotations must reach it (SIM-2)
public interface MailConfig {

    /**
     * {@code brevo} sends real email; {@code outbox} only keeps it in memory (tests and local
     * work).
     */
    @Pattern(regexp = "brevo|outbox", message = "must be brevo or outbox")
    String provider();

    /** Allow the outbox in production. Only the container smoke test switches this on. */
    @WithDefault("false")
    boolean allowOutbox();

    /** The address mail is sent from: on the orchestra's own domain (SPF, DKIM, DMARC). */
    @ValidEmail
    String senderAddress();

    @NotBlank
    @Size(max = 100, message = "must be at most 100 characters")
    @Pattern(regexp = "\\P{Cntrl}*", message = "must be on one line")
    String senderName();

    Optional<@ValidEmail String> replyTo();

    /** The Brevo API key. Never logged. Required when the provider is {@code brevo}. */
    Optional<String> brevoApiKey();

    @WithDefault("https://api.brevo.com/v3/smtp/email")
    String brevoUrl();
}
