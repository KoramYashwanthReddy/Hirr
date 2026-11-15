package com.hyrrapp.modules.support.security.operations.dto;

import lombok.*;

import java.time.OffsetDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccessReviewItemDto {

    private Long id;
    private String itemId;
    private String campaignId;
    private String subjectType;
    private String subjectIdentifier;
    private String subjectDisplayName;
    private Long companyId;
    private String assignedRole;
    private String effectivePermissions;
    private String assignedReviewer;
    private String decision;
    private String decisionRationale;
    private OffsetDateTime decidedAt;
    private String decidedBy;
    private String remediationStatus;
    private String remediationNotes;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}

