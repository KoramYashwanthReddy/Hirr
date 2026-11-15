package com.hyrrapp.modules.support.incident.impact.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImpactAssessmentResponse {

    private Long id;
    private String assessmentReference;
    private Long incidentId;
    private String incidentReference;
    private String status;
    private String confidenceLevel;
    private Long confirmedUserCount;
    private Long estimatedUserCount;
    private String countEstimationMethod;
    private Boolean isUserCountUnknown;
    private String assessmentSummary;
    private String limitationsNotes;
    private String reassessmentReason;
    private String assessorId;
    private String assessorName;
    private String assessorEmail;
    private String assessorRole;
    private String verifiedById;
    private String verifiedByName;
    private LocalDateTime verifiedAt;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private List<ImpactDimensionResponse> dimensions;
    private List<AffectedCompanyResponse> affectedCompanies;
    private List<ImpactEvidenceResponse> evidenceReferences;
}

