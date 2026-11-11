package com.hyrrapp.modules.referral.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralQuarantineRecordDto {
    private Long id;
    private String quarantineUuid;
    private String entityType;
    private Long recordId;
    private Long companyId;
    private String defectCategory;
    private String defectDescription;
    private String payloadSnapshot;
    private String remediationStatus;
    private String remediationAction;
    private String remediationNotes;
    private Long resolvedByUserId;
    private LocalDateTime resolvedAt;
    private LocalDateTime quarantinedAt;
}

