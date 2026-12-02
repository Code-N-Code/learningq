package com.codencode.learningq.api.dto;

public record ResendVerificationResponse(String message) {
    public static ResendVerificationResponse processed() {
        return new ResendVerificationResponse("Your verification email request has been processed.");
    }
}
