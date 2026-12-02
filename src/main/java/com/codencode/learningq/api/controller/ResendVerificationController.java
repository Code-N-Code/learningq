package com.codencode.learningq.api.controller;

import com.codencode.learningq.api.dto.ResendVerificationRequest;
import com.codencode.learningq.api.dto.ResendVerificationResponse;
import com.codencode.learningq.service.ResendVerificationService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ResendVerificationController {
    private final ResendVerificationService resend;

    public ResendVerificationController(ResendVerificationService resend) {
        this.resend = resend;
    }

    @PostMapping("/api/v1/auth/resend-verification")
    public ResponseEntity<ResendVerificationResponse> resendVerification(
            @Valid @RequestBody ResendVerificationRequest request) {
        return ResponseEntity.accepted().cacheControl(CacheControl.noStore()).body(resend.resend(request));
    }
}
