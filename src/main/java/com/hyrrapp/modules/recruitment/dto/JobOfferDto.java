package com.hyrrapp.modules.recruitment.dto;

import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobOfferDto {

    private Long id;
    private Long applicationId;
    private Long jobId;
    private String jobTitle;
    private Long companyId;
    private String companyName;
    private Long candidateId;
    private String candidateName;
    private String candidateEmail;
    private Long decisionId;

    private OfferStatus status;
    private BigDecimal baseSalary;
    private String currency;
    private String payPeriod;
    private BigDecimal variableCompensation;
    private BigDecimal signOnBonus;
    private BigDecimal totalTargetCash;
    private String equityGrantDetails;
    private String benefitsSummary;
    private String specialConditions;
    private LocalDateTime proposedStartDate;
    private String employmentType;

    private Long offerLetterDocumentId;
    private String offerLetterDocumentName;

    private LocalDateTime extendedAt;
    private LocalDateTime expirationDate;
    private LocalDateTime decisionDate;

    private LocalDateTime candidateViewedAt;
    private Integer candidateViewCount;
    private LocalDateTime acceptedAt;
    private String declineReason;
    private LocalDateTime withdrawnAt;
    private String withdrawnReason;
    private String extensionReason;

    private Boolean requiresApproval;
    private Long approverId;
    private String approverName;
    private String approvalNotes;
    private LocalDateTime approvedAt;

    private Boolean requiresCompensationException;
    private String compensationExceptionReason;
    private Boolean isCompensationExceptionApproved;

    private Boolean isSuperseded;
    private Long supersededById;
    private Long supersededOfferId;

    private Long createdByUserId;
    private String createdByUserName;
    private LocalDateTime submittedAt;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public boolean isExpired() {
        return expirationDate != null && LocalDateTime.now().isAfter(expirationDate);
    }
}

