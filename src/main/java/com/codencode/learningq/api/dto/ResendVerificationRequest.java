package com.codencode.learningq.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ResendVerificationRequest(
        @NotBlank @Email @Size(max = 254)
        @Pattern(regexp = "[\\x20-\\x7E]*", message = "Email must use printable ASCII characters.") String email) {

    public ResendVerificationRequest {
        email = email == null ? null : email.trim();
    }

    @Override
    public String toString() {
        return "ResendVerificationRequest[redacted]";
    }
}
