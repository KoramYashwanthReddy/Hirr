package com.hyrrapp.modules.referral.consent.dto;

import com.hyrrapp.modules.referral.consent.entity.ReferralEvidenceAccessAuditEntity;
import com.hyrrapp.modules.referral.consent.model.EvidenceAccessType;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EvidenceAccessAuditDto {

    private Long id;
    private Long evidenceId;
    private Long actorUserId;
    private String actorRole;
    private Long companyId;
    private EvidenceAccessType accessType;
    private String accessReason;
    private String ipAddress;
    private String userAgent;
    private LocalDateTime accessedAt;

    public static EvidenceAccessAuditDto fromEntity(ReferralEvidenceAccessAuditEntity entity) {
        if (entity == null) return null;
        return EvidenceAccessAuditDto.builder()
                .id(entity.getId())
                .evidenceId(entity.getEvidenceId())
                .actorUserId(entity.getActorUserId())
                .actorRole(entity.getActorRole())
                .companyId(entity.getCompanyId())
                .accessType(entity.getAccessType())
                .accessReason(entity.getAccessReason())
                .ipAddress(entity.getIpAddress())
                .userAgent(entity.getUserAgent())
                .accessedAt(entity.getAccessedAt())
                .build();
    }
}
