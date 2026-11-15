package com.hyrrapp.modules.support.tenant.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TenantBoundaryAuditDto {
    private String auditId;
    private Long actorUserId;
    private String actorEmail;
    private String callerService;
    private String targetTenantId;
    private String attemptedTenantId;
    private String resourceType;
    private String resourceId;
    private String operation;
    private String result;
    private String violationReason;
    private String clientIp;
    private Instant timestamp;
}

