package com.hyrrapp.modules.integration.dto;

import com.hyrrapp.modules.integration.model.AuditCategory;
import com.hyrrapp.modules.integration.model.AuditSeverity;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.model.ReadinessStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationReadinessOverviewDto {
    private String userRole;
    private Long companyId;
    private String companyName;
    private Integer overallReadinessScore; // 0 to 100
    private ReadinessStatus module01Status;
    private LocalDateTime auditTimestamp;
    private Long lastAuditRunId;

    // Counts
    private Map<ReadinessStatus, Long> statusCounts;
    private Map<AuditSeverity, Long> severityCounts;
    private Map<IntegrationScope, Long> scopeCounts;
    private Map<AuditCategory, Integer> categoryReadinessScores;

    // Detailed collections visible to user
    private List<ComponentDiagnosticDto> components;
    private List<IntegrationFindingDto> findings;
    private List<IntegrationRoadmapModuleDto> roadmapModules;
    private List<RoleCapabilityMatrixItemDto> userCapabilities;

    // Summary metadata
    private String tenantIsolationStatus;
    private String credentialSecurityStatus;
    private String webhookReadinessStatus;
    private String observabilityStatus;
    private boolean canTriggerAudit;
}
