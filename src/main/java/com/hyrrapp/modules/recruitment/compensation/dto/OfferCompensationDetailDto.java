package com.hyrrapp.modules.recruitment.compensation.dto;

import com.hyrrapp.modules.recruitment.compensation.enums.DataCompletenessLevel;
import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OfferCompensationDetailDto {

    private Long offerId;
    private Long applicationId;
    private Long jobId;
    private String jobTitle;
    private Long companyId;
    private String companyName;
    private Long candidateId;
    private OfferStatus status;
    private String currency;
    private String payPeriod;
    private BigDecimal baseSalary;
    private BigDecimal variableCompensation;
    private BigDecimal signOnBonus;
    private String equityGrantDetails;
    private String benefitsSummary;
    private String specialConditions;
    private String employmentType;
    private LocalDateTime proposedStartDate;
    private LocalDateTime expirationDate;
    private boolean isExpired;
    private DataCompletenessLevel completeness;

    @Builder.Default
    private List<CompensationComponentDto> components = new ArrayList<>();

    private NormalizedCompensationDto normalized;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

