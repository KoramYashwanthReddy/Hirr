package com.hyrrapp.modules.resumeintelligence.duplicate.dto;

import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateCategory;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateConfidenceLevel;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DuplicateDetectionResultDto {

    private boolean duplicateDetected;
    private DuplicateCategory category;
    private DuplicateConfidenceLevel confidenceLevel;
    private Double confidenceScore;
    private String fileChecksum;
    private Long matchedDocumentId;
    private String matchedDocumentFilename;
    private Long matchedCandidateId;
    private boolean sameCandidateAccount;
    private String matchRationale;
    private List<String> evidencePoints;
    private Long caseId;
}

