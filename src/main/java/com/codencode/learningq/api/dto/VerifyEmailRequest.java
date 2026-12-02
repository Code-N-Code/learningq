package com.codencode.learningq.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record VerifyEmailRequest(
        @NotBlank @Size(min = 43, max = 43)
        @Pattern(regexp = "[A-Za-z0-9_-]{43}") String token) {

    // Preserve the token exactly as submitted; never trim or normalize it.
    @Override
    public String toString() {
        return "VerifyEmailRequest[redacted]";
    }
}
