package com.hyrrapp.common.audit.dto;

import com.hyrrapp.common.audit.entity.AuditRetentionPolicyEntity;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RetentionPolicyDto {
    private String policyId;
    private String policyName;
    private String recordCategory;
    private Integer retentionDurationDays;
    private Instant effectiveDate;
    private Integer version;
    private String approvalStatus; // PROPOSED, APPROVED, DEPRECATED
    private String policyOwner;
    private Long companyId;
    private String companyScope;
    private String legalBasis;
    private String postRetentionAction;
    private boolean active;
    private Instant createdAt;
    private Instant updatedAt;

    public static RetentionPolicyDto fromEntity(AuditRetentionPolicyEntity entity) {
        if (entity == null) return null;
        return RetentionPolicyDto.builder()
                .policyId(entity.getPolicyId())
                .policyName(entity.getPolicyName())
                .recordCategory(entity.getRecordCategory())
                .retentionDurationDays(entity.getRetentionDurationDays())
                .effectiveDate(entity.getEffectiveDate())
                .version(entity.getVersion())
                .approvalStatus(entity.getApprovalStatus())
                .policyOwner(entity.getPolicyOwner())
                .companyId(entity.getCompanyId())
                .companyScope(entity.getCompanyScope())
                .legalBasis(entity.getLegalBasis())
                .postRetentionAction(entity.getPostRetentionAction())
                .active(entity.isActive())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

