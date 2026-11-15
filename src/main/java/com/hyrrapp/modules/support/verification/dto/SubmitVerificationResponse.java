package com.hyrrapp.modules.support.verification.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitVerificationResponse {
    private boolean verified;
    private String challengeId;
    private String status;
    private int remainingAttempts;
    private String message;
    private String verificationToken;
    private Instant verifiedAt;
    private Instant expiresAt;
}

