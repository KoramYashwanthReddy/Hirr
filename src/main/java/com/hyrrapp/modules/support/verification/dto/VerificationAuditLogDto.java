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
public class VerificationAuditLogDto {
    private String auditId;
    private String challengeId;
    private Long actorUserId;
    private String actorEmail;
    private Long subjectUserId;
    private String operationId;
    private String targetResource;
    private String action;
    private String result;
    private String failureReason;
    private String clientIp;
    private Instant timestamp;
}

