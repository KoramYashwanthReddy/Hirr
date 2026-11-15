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
public class InitiateVerificationResponse {
    private String challengeId;
    private String operationId;
    private String maskedTargetDestination;
    private String verificationMethod;
    private Instant expiresAt;
    private int challengeTtlSeconds;
    private int maxAttempts;
    private String message;
}

