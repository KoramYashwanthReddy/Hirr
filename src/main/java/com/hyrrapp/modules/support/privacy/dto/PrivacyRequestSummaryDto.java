package com.hyrrapp.modules.support.privacy.dto;

import lombok.*;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrivacyRequestSummaryDto {

    private String requestId;
    private String requesterId;
    private String requesterEmail;
    private String subjectIdentifier;
    private String category;
    private String status;
    private String companyScope;
    private Boolean isIdentityVerified;
    private Instant verifiedAt;
    private String reviewNotes;
    private String reviewerId;
    private String approvedBy;
    private Instant approvedAt;
    private String rejectionReason;
    private Integer discoveredRecordsCount;
    private Integer processedRecordsCount;
    private Integer failedRecordsCount;
    private String failureDetails;
    private Instant createdAt;
    private Instant completedAt;
}

