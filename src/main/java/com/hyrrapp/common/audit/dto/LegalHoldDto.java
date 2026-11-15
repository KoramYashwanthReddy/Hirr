package com.hyrrapp.common.audit.dto;

import com.hyrrapp.common.audit.entity.AuditLegalHoldEntity;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LegalHoldDto {
    private String holdId;
    private String holdName;
    private String targetScopeType;
    private String targetScopeId;
    private Long companyId;
    private String companyScope;
    private String reason;
    private String initiatorEmail;
    private String status; // ACTIVE, RELEASED
    private Instant releasedAt;
    private String releasedBy;
    private Instant createdAt;
    private Instant updatedAt;

    public static LegalHoldDto fromEntity(AuditLegalHoldEntity entity) {
        if (entity == null) return null;
        return LegalHoldDto.builder()
                .holdId(entity.getHoldId())
                .holdName(entity.getHoldName())
                .targetScopeType(entity.getTargetScopeType())
                .targetScopeId(entity.getTargetScopeId())
                .companyId(entity.getCompanyId())
                .companyScope(entity.getCompanyScope())
                .reason(entity.getReason())
                .initiatorEmail(entity.getInitiatorEmail())
                .status(entity.getStatus())
                .releasedAt(entity.getReleasedAt())
                .releasedBy(entity.getReleasedBy())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

