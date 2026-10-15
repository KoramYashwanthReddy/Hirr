package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.DuplicateInvestigationStatus;
import com.hyrrapp.modules.company.entity.DuplicateMatchConfidence;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DuplicateInvestigationSummaryDto {

    private Long id;
    private String investigationNumber;
    private Long candidateCompanyId;
    private String candidateCompanyName;
    private Long matchedCompanyId;
    private String matchedCompanyName;
    private Long verificationCaseId;
    private String caseNumber;
    private DuplicateMatchConfidence confidence;
    private DuplicateInvestigationStatus status;
    private Double matchScore;
    private String matchedIdentifiers;
    private String assignedReviewerEmail;
    private LocalDateTime createdAt;
    private LocalDateTime resolvedAt;
}
