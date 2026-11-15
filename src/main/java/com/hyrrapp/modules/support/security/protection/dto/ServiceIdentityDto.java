package com.hyrrapp.modules.support.security.protection.dto;

import lombok.*;

import java.time.OffsetDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ServiceIdentityDto {

    private Long id;

    private String serviceCode;

    private String serviceName;

    private Long companyId;

    private String apiKeyPrefix;

    private String allowedScopes;

    private Integer rateLimitRpm;

    private String status;

    private OffsetDateTime createdAt;

    private OffsetDateTime updatedAt;

    private OffsetDateTime lastAuthenticatedAt;

    private OffsetDateTime expiresAt;

    private OffsetDateTime revokedAt;

    private String revocationReason;
}

