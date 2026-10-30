package com.hyrrapp.modules.recruitment.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OfferNegotiationProposalDto {

    private Long id;
    private Long offerId;
    private Integer roundNumber;
    private BigDecimal counterBaseSalary;
    private String counterCurrency;
    private String counterPayPeriod;
    private BigDecimal counterVariableCompensation;
    private BigDecimal counterSignOnBonus;
    private LocalDateTime counterProposedStartDate;
    private String candidateNotes;
    private String employerResponse;
    private String status;
    private Long submittedByUserId;
    private Long reviewedByUserId;
    private LocalDateTime reviewedAt;
    private Long supersededOfferId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

