package com.hyrrapp.modules.support.security.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SecurityAuditEventDto {

    private String eventId;
    private String eventType;
    private String severity;
    private Long actorId;
    private String actorEmail;
    private String actorRole;
    private String targetResource;
    private String resourceId;
    private String companyScope;
    private String attemptedScope;
    private String clientIp;
    private String status;
    private String remediationAction;
    private String detailsJson;
    private Instant createdAt;
}

