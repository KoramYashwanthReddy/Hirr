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
public class VerificationChallengeDto {
    private String challengeId;
    private Long requesterUserId;
    private String requesterEmail;
    private Long subjectUserId;
    private String subjectEmail;
    private String targetResourceType;
    private String targetResourceId;
    private String operationId;
    private String scopeType;
    private String scopeId;
    private String verificationMethod;
    private String status; // PENDING, VERIFIED, CONSUMED, EXPIRED, FAILED, REVOKED
    private int attemptCount;
    private int maxAttempts;
    private Instant expiresAt;
    private Instant verifiedAt;
    private Instant consumedAt;
    private Instant revokedAt;
    private Instant createdAt;
}

