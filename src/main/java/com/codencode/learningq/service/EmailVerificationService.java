package com.codencode.learningq.service;

import java.time.Clock;

import com.codencode.learningq.entity.TokenPurpose;
import com.codencode.learningq.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmailVerificationService {
    private final AuthTokenService tokens;
    private final UserRepository users;
    private final Clock clock;

    public EmailVerificationService(AuthTokenService tokens, UserRepository users, Clock clock) {
        this.tokens = tokens;
        this.users = users;
        this.clock = clock;
    }

    @Transactional
    public void verify(String rawToken) {
        // consume() joins this transaction and holds the user's write lock until
        // commit. A failed account update rolls back used_at as well.
        var userId = tokens.consume(rawToken, TokenPurpose.EMAIL_VERIFICATION);
        var user = users.findById(userId).orElseThrow(InvalidAuthTokenException::new);
        if (user.getEmailVerifiedAt() != null) {
            throw new InvalidAuthTokenException();
        }
        user.verifyEmail(clock.instant());
        users.flush();
        // Verification does not establish authentication or create a login session.
    }
}
