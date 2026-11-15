package com.hyrrapp.modules.support.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportAdminAuditLogDto {

    private String id;
    private SupportConfigurationDomain domain;
    private String action; // "CREATED", "UPDATED", "VALIDATED", "ACTIVATED", "DEACTIVATED", "ACCESS_DENIED"
    private String configIdentifier;
    private ConfigScopeType scopeType;
    private String scopeId;
    private Long actorId;
    private String actorName;
    private String actorRole;
    private String summary;
    private String diffSummary;
    private Instant recordedAt;
}

