package com.codencode.learningq.service;

import java.util.Objects;

/** In-memory only: raw tokens must never be serialized to storage or logs. */
public record VerificationEmailRequested(String email, AuthTokenService.IssuedToken token) {
    public VerificationEmailRequested {
        Objects.requireNonNull(email);
        Objects.requireNonNull(token);
    }

    @Override
    public String toString() { return "VerificationEmailRequested[redacted]"; }
}
