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

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationFindingDto {
    private String findingId;
    private AuditCategory category;
    private String title;
    private String description;
    private AuditSeverity severity;
    private ReadinessStatus status;
    private String evidence;
    private String affectedComponent;
    private String risk;
    private String recommendedRemediation;
    private Integer associatedRoadmapModule;
    private LocalDateTime lastVerifiedAt;
    private List<IntegrationScope> applicableScopes;
    private boolean restrictedDiagnostic;
}
