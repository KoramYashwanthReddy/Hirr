package com.hyrrapp.common.tenant.isolation.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;
import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class TenantSecurityAuditLedgerDto {
    private String auditId;
    private String eventType;
    private Long actorId;
    private String actorEmail;
    private Long sourceTenantId;
    private Long targetTenantId;
    private String resourceType;
    private String resourceId;
    private String outcome;
    private String details;
    private String eventDigestSha256;
    private Instant createdAt;
}

