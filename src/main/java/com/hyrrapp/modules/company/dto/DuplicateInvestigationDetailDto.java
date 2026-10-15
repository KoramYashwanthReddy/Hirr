package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.DuplicateInvestigationStatus;
import com.hyrrapp.modules.company.entity.DuplicateMatchConfidence;
import com.hyrrapp.modules.company.entity.DuplicateResolutionAction;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DuplicateInvestigationDetailDto {

    private Long id;
    private String investigationNumber;
    private DuplicateMatchConfidence confidence;
    private DuplicateInvestigationStatus status;
    private Double matchScore;
    private String matchedIdentifiers;
    private List<String> matchReasons;

    // Candidate Company (The submission under investigation)
    private Long candidateCompanyId;
    private String candidateCompanyName;
    private String candidateLegalName;
    private String candidateDomain;
    private String candidateWebsite;
    private String candidateRegistrationNo;
    private String candidateTaxId;
    private String candidateCountry;
    private String candidateCity;
    private String candidateAddress;
    private String candidateVerificationStatus;
    private Long candidateCaseId;
    private String candidateCaseNumber;
    private String candidateOwnerEmail;

    // Matched Company (Existing record)
    private Long matchedCompanyId;
    private String matchedCompanyName;
    private String matchedLegalName;
    private String matchedDomain;
    private String matchedWebsite;
    private String matchedRegistrationNo;
    private String matchedTaxId;
    private String matchedCountry;
    private String matchedCity;
    private String matchedAddress;
    private String matchedCompanyStatus;
    private String matchedVerificationStatus;
    private Long matchedCaseId;
    private String matchedCaseNumber;
    private String matchedCaseStatus;

    // Investigation Metadata
    private Long assignedReviewerId;
    private String assignedReviewerEmail;
    private DuplicateResolutionAction resolutionAction;
    private String resolutionNotes;
    private Long resolvedById;
    private String resolvedByEmail;
    private LocalDateTime resolvedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long version;

    private List<DuplicateResolutionAction> permittedActions;
    private List<InvestigationHistoryEventDto> history;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InvestigationHistoryEventDto {
        private String action;
        private String actorEmail;
        private String details;
        private String stage;
        private LocalDateTime timestamp;
    }
}
