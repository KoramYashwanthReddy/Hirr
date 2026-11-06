package com.hyrrapp.modules.resumeintelligence.duplicate.dto;

import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateCategory;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateConfidenceLevel;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateReviewStatus;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.ReconciliationStatus;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DuplicateCaseDetailDto {

    private Long id;
    private DuplicateCategory category;
    private DuplicateConfidenceLevel confidenceLevel;
    private Double confidenceScore;

    private Long sourceCandidateId;
    private String sourceCandidateName;
    private String sourceCandidateEmail;
    private String sourceCandidatePhone;

    private Long targetCandidateId;
    private String targetCandidateName;
    private String targetCandidateEmail;
    private String targetCandidatePhone;

    private Long sourceDocumentId;
    private String sourceDocumentFilename;
    private String sourceDocumentChecksum;

    private Long targetDocumentId;
    private String targetDocumentFilename;
    private String targetDocumentChecksum;

    private String matchRationale;
    private List<String> evidenceList;

    private DuplicateReviewStatus reviewStatus;
    private Long reviewedByUserId;
    private String reviewedByName;
    private LocalDateTime reviewedAt;
    private String reviewNotes;

    private ReconciliationStatus reconciliationStatus;
    private Long reconciledByUserId;
    private String reconciledByName;
    private LocalDateTime reconciledAt;
    private String reconciliationNotes;

    private CandidateComparisonViewDto comparison;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

