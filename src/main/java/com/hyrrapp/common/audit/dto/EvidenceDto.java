package com.hyrrapp.common.audit.dto;

import com.hyrrapp.common.audit.entity.AuditEvidenceEntity;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvidenceDto {
    private String evidenceId;
    private String evidenceType;
    private String title;
    private String description;
    private Long companyId;
    private String companyScope;
    private String originatingSystem;
    private String creatorEmail;
    private String contentHash;
    private String evidenceFormat;
    private String contentPayload;
    private String lifecycleStatus;
    private String retentionPolicyId;
    private boolean hasLegalHold;
    private String verificationStatus;
    private Instant verifiedAt;
    private Instant expiresAt;
    private Instant createdAt;

    public static EvidenceDto fromEntity(AuditEvidenceEntity entity) {
        if (entity == null) return null;
        return EvidenceDto.builder()
                .evidenceId(entity.getEvidenceId())
                .evidenceType(entity.getEvidenceType())
                .title(entity.getTitle())
                .description(entity.getDescription())
                .companyId(entity.getCompanyId())
                .companyScope(entity.getCompanyScope())
                .originatingSystem(entity.getOriginatingSystem())
                .creatorEmail(entity.getCreatorEmail())
                .contentHash(entity.getContentHash())
                .evidenceFormat(entity.getEvidenceFormat())
                .contentPayload(entity.getContentPayload())
                .lifecycleStatus(entity.getLifecycleStatus())
                .retentionPolicyId(entity.getRetentionPolicyId())
                .hasLegalHold(entity.isHasLegalHold())
                .verificationStatus(entity.getVerificationStatus())
                .verifiedAt(entity.getVerifiedAt())
                .expiresAt(entity.getExpiresAt())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

