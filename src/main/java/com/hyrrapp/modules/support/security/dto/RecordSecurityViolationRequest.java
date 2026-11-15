package com.hyrrapp.modules.support.security.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordSecurityViolationRequest {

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
    private String userAgent;
    private String status;
    private String remediationAction;
    private String detailsJson;
}

