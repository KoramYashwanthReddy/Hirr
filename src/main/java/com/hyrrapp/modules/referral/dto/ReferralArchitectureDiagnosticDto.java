package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralArchitectureDiagnosticDto {
    private LocalDateTime timestamp;
    private String databaseConnectionStatus;
    private String springSecurityStatus;
    private String redisCacheStatus;
    private String virtualThreadsStatus;
    private String multiTenantContextStatus;
    private String modularMonolithIntegrity;
    private Map<String, Object> subsystemHealth;
}

