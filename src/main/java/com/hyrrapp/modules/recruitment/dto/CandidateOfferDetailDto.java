package com.hyrrapp.modules.recruitment.dto;

import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidateOfferDetailDto {

    private Long id;
    private Long applicationId;
    private Long jobId;
    private String jobTitle;
    private Long companyId;
    private String companyName;
    private Long candidateId;
    private String candidateName;
    private OfferStatus status;
    private BigDecimal baseSalary;
    private String currency;
    private String payPeriod;
    private BigDecimal variableCompensation;
    private String equityGrantDetails;
    private BigDecimal signOnBonus;
    private String benefitsSummary;
    private String specialConditions;
    private LocalDateTime proposedStartDate;
    private String employmentType;
    private Long offerLetterDocumentId;
    private LocalDateTime extendedAt;
    private LocalDateTime expirationDate;
    private boolean isExpired;
    private LocalDateTime candidateViewedAt;
    private Integer candidateViewCount;

    @Builder.Default
    private List<OfferNegotiationProposalDto> negotiations = new ArrayList<>();
}

