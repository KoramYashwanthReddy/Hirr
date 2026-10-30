package com.hyrrapp.modules.recruitment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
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
public class JobOfferCreateRequest {

    @NotNull(message = "Application ID is required")
    private Long applicationId;

    @NotNull(message = "Base salary is required")
    @Positive(message = "Base salary must be greater than zero")
    private BigDecimal baseSalary;

    @Builder.Default
    private String currency = "USD";

    @Builder.Default
    private String payPeriod = "ANNUAL";

    private BigDecimal variableCompensation;

    private BigDecimal signOnBonus;

    private String equityGrantDetails;

    private String benefitsSummary;

    private String specialConditions;

    private LocalDateTime proposedStartDate;

    @Builder.Default
    private Integer expirationDays = 7;

    @Builder.Default
    private String employmentType = "FULL_TIME";

    @Builder.Default
    private Boolean requiresApproval = true;

    private Long approverId;

    private String compensationExceptionReason;
}

