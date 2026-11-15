package com.hyrrapp.common.tenant.isolation.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;
import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class TenantCrossCompanyAuthDto {
    private String authId;
    private Long sourceCompanyId;
    private Long targetCompanyId;
    private Long grantedUserId;
    private String grantedUserEmail;
    private String operationScope;
    private String purpose;
    private Instant expiresAt;
    private String status; // ACTIVE, EXPIRED, REVOKED
    private String authorizedBy;
    private Instant authorizedAt;
    private String revokedBy;
    private Instant revokedAt;
}

