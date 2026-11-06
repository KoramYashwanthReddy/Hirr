package com.hyrrapp.modules.resumeintelligence.duplicate.dto;

import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateCategory;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateConfidenceLevel;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateReviewStatus;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.ReconciliationStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DuplicateCaseSummaryDto {

    private Long id;
    private DuplicateCategory category;
    private DuplicateConfidenceLevel confidenceLevel;
    private Double confidenceScore;
    private Long sourceCandidateId;
    private String sourceCandidateName;
    private String sourceCandidateEmail;
    private Long targetCandidateId;
    private String targetCandidateName;
    private String targetCandidateEmail;
    private Long sourceDocumentId;
    private String sourceDocumentFilename;
    private Long targetDocumentId;
    private String targetDocumentFilename;
    private String matchRationale;
    private DuplicateReviewStatus reviewStatus;
    private ReconciliationStatus reconciliationStatus;
    private LocalDateTime createdAt;
    private LocalDateTime reviewedAt;
}

