package com.hyrrapp.modules.support.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportAdminOverviewDto {

    private int totalDomainsCount;
    private int accessibleDomainsCount;
    private List<ConfigurationDomainMetadataDto> domains;
    private String systemStatus; // "HEALTHY", "NEEDS_ATTENTION", "DEGRADED"
    private int pendingValidationsCount;
    private List<SupportAdminAuditLogDto> recentAuditChanges;
    private String userScope;
    private Instant generatedAt;
}

