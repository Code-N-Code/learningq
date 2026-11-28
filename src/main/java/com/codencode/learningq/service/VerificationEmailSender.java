package com.codencode.learningq.service;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.IdentityHashMap;
import javax.net.ssl.SSLException;

import com.codencode.learningq.config.VerificationMailProperties;
import jakarta.mail.MessagingException;
import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.SendFailedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.util.HtmlUtils;
import org.springframework.web.util.UriComponentsBuilder;

@Component
@EnableConfigurationProperties(VerificationMailProperties.class)
public class VerificationEmailSender {
    private static final Logger log = LoggerFactory.getLogger(VerificationEmailSender.class);
    private final JavaMailSender sender;
    private final VerificationMailProperties properties;

    public VerificationEmailSender(JavaMailSender sender, VerificationMailProperties properties) {
        this.sender = sender;
        this.properties = properties;
    }

    // No fallbackExecution: never send for an event without a successful commit.
    // This is synchronous and bounded by the configured SMTP timeouts, not a
    // durable queue. The listener must never undo/report failure of a saved signup.
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void sendAfterCommit(VerificationEmailRequested event) {
        try {
            String link = UriComponentsBuilder.fromUri(properties.linksBaseUrl())
                    .replacePath("/verify-email")
                    .queryParam("token", event.token().rawToken())
                    .build().encode().toUriString();
            String expiresAt = event.token().expiresAt().toString();
            var message = sender.createMimeMessage();
            var helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(properties.mail().from(), properties.mail().senderName());
            helper.setTo(event.email());
            helper.setSubject("Verify your LearningQ email address");
            helper.setText("""
                    Welcome to LearningQ!

                    Verify your email address using this link:
                    %s

                    This single-use link expires at %s (UTC).
                    If the link does not open, copy it into your browser.
                    If you did not sign up for LearningQ, you can ignore this email.
                    """.formatted(link, expiresAt), """
                    <!doctype html>
                    <html lang="en"><body>
                    <h1>Welcome to LearningQ!</h1>
                    <p>Verify your email address to get started.</p>
                    <p><a href="%s">Verify email address</a></p>
                    <p>This single-use link expires at %s (UTC).</p>
                    <p>If the link does not open, copy this address into your browser:<br>%s</p>
                    <p>If you did not sign up for LearningQ, you can ignore this email.</p>
                    </body></html>
                    """.formatted(HtmlUtils.htmlEscape(link), HtmlUtils.htmlEscape(expiresAt),
                    HtmlUtils.htmlEscape(link)));
            sender.send(message);
        } catch (MessagingException | UnsupportedEncodingException | RuntimeException exception) {
            // SMTP exception messages can include recipients, credentials or mail
            // content. Log only a fixed failure category;
            // never messages, stack traces, events, addresses, tokens or URLs.
            log.warn("Verification email delivery failed [reason={}]; "
                    + "the account remains unverified.", failureReason(exception));
        }
    }

    private static String failureReason(Throwable failure) {
        var pending = new ArrayDeque<Throwable>();
        var seen = Collections.newSetFromMap(new IdentityHashMap<Throwable, Boolean>());
        pending.add(failure);
        String reason = "UNEXPECTED_MAIL_ERROR";
        while (!pending.isEmpty() && seen.size() < 32) {
            Throwable current = pending.removeFirst();
            if (!seen.add(current)) continue;
            if (current instanceof MailAuthenticationException || current instanceof AuthenticationFailedException) {
                return "SMTP_AUTHENTICATION_FAILED";
            }
            if (current instanceof SSLException) return "SMTP_TLS_FAILED";
            if (current instanceof UnknownHostException) return "SMTP_HOST_NOT_FOUND";
            if (current instanceof SocketTimeoutException) return "SMTP_TIMEOUT";
            if (current instanceof ConnectException) return "SMTP_CONNECTION_FAILED";
            if (current instanceof SendFailedException) reason = "SMTP_MESSAGE_REJECTED";
            else if (current instanceof MailPreparationException || current instanceof UnsupportedEncodingException) {
                reason = "MAIL_PREPARATION_FAILED";
            }
            if (current.getCause() != null) pending.addLast(current.getCause());
            if (current instanceof MessagingException mail && mail.getNextException() != null) {
                pending.addLast(mail.getNextException());
            }
            if (current instanceof MailSendException mail) {
                pending.addAll(mail.getFailedMessages().values());
            }
        }
        return reason;
    }
}
