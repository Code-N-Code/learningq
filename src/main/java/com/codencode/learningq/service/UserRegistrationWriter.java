package com.codencode.learningq.service;

import java.time.Clock;

import com.codencode.learningq.entity.User;
import com.codencode.learningq.entity.TokenPurpose;
import com.codencode.learningq.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserRegistrationWriter {
    private final UserRepository users;
    private final Clock clock;
    private final AuthTokenService tokens;
    private final ApplicationEventPublisher events;

    public UserRegistrationWriter(UserRepository users, Clock clock, AuthTokenService tokens,
                                  ApplicationEventPublisher events) {
        this.users = users;
        this.clock = clock;
        this.tokens = tokens;
        this.events = events;
    }

    @Transactional
    public void create(String email, String emailNormalized, String encodedPassword, String displayName) {
        User user = users.saveAndFlush(User.create(email, emailNormalized, encodedPassword, displayName, clock.instant()));
        var token = tokens.issue(user.getId(), TokenPurpose.EMAIL_VERIFICATION);
        events.publishEvent(new VerificationEmailRequested(user.getEmail(), token));
    }
}
