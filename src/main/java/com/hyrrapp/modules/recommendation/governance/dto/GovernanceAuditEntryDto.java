package com.hyrrapp.modules.recommendation.governance.dto;

import com.hyrrapp.modules.recommendation.governance.entity.RecommendationGovernanceAuditEntity;
import com.hyrrapp.modules.recommendation.governance.enums.GovernanceAuditAction;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GovernanceAuditEntryDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private GovernanceAuditAction action;
    private String entityType;
    private String entityId;
    private String performedBy;
    private Long tenantId;
    private String details;
    private LocalDateTime timestamp;

    public static GovernanceAuditEntryDto fromEntity(RecommendationGovernanceAuditEntity entity) {
        if (entity == null) return null;
        return GovernanceAuditEntryDto.builder()
                .id(entity.getId())
                .action(entity.getAction())
                .entityType(entity.getEntityType())
                .entityId(entity.getEntityId())
                .performedBy(entity.getPerformedBy())
                .tenantId(entity.getTenantId())
                .details(entity.getDetails())
                .timestamp(entity.getTimestamp())
                .build();
    }
}

