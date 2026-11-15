package com.hyrrapp.modules.support.trustsafety.recruitment.dto;

import com.hyrrapp.modules.support.trustsafety.dto.TrustSafetyInvestigationResponse;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentInvestigationResponse {

    private Long id;
    private Long investigationId;
    private String investigationReference;
    private String investigationSubType;
    private Long targetJobId;
    private Long targetCompanyId;
    private Long targetRecruiterUserId;
    private Long sourceReportId;
    private String sourceReportType;

    // Snapshot fields
    private String jobSnapshotTitle;
    private String jobSnapshotCompanyName;
    private String jobSnapshotLocation;
    private String jobSnapshotCompensation;
    private String jobSnapshotStatus;
    private String companySnapshotDomain;
    private String companySnapshotVerificationStatus;

    // Finding
    private String finalFinding;
    private String findingRationale;
    private Boolean followUpRequired;
    private String followUpNotes;

    // Base Investigation Fields
    private TrustSafetyInvestigationResponse baseInvestigation;

    // Aggregates
    private long allegationCount;
    private long activeRiskIndicatorCount;
    private long pendingRecommendationCount;
    private long relatedLinksCount;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

