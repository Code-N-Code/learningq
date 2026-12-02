package com.codencode.learningq.service;

import java.util.Objects;

import com.codencode.learningq.api.dto.ResendVerificationRequest;
import com.codencode.learningq.api.dto.ResendVerificationResponse;
import com.codencode.learningq.entity.TokenPurpose;
import com.codencode.learningq.repository.UserRepository;
import com.codencode.learningq.util.EmailNormalizer;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ResendVerificationService {
    private final UserRepository users;
    private final AuthTokenService tokens;
    private final ApplicationEventPublisher events;
    private final Validator validator;

    public ResendVerificationService(UserRepository users, AuthTokenService tokens,
                                     ApplicationEventPublisher events, Validator validator) {
        this.users = users;
        this.tokens = tokens;
        this.events = events;
        this.validator = validator;
    }

    @Transactional
    public ResendVerificationResponse resend(ResendVerificationRequest request) {
        Objects.requireNonNull(request, "Resend verification request is required");
        var violations = validator.validate(request);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException("Invalid resend verification request", violations);
        }

        // Use the same identifier policy as signup. This locking read checks the
        // current account state after waiting for verification/issuance to finish.
        var account = users.findByEmailNormalizedForUpdate(EmailNormalizer.normalize(request.email()));
        if (account.isPresent()) {
            var user = account.get();
            if (user.getEmailVerifiedAt() == null) {
                // issue() joins this transaction and uses the same user lock;
                // previous unused verification tokens are expired atomically.
                var token = tokens.issue(user.getId(), TokenPurpose.EMAIL_VERIFICATION);
                // Send to the stored delivery address, not caller-supplied input.
                // The existing listener sends only after successful commit.
                events.publishEvent(new VerificationEmailRequested(user.getEmail(), token));
            }
        }
        // Do not disclose account existence, verified status or SMTP delivery.
        return ResendVerificationResponse.processed();
    }
}
