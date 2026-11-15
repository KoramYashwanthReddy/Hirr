package com.hyrrapp.common.slo.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SloEvaluationDto {
    private Long id;
    private String evaluationId;
    private String sloId;
    private Integer evaluationWindowMinutes;
    private Long totalEligibleEvents;
    private Long successfulEvents;
    private Long badEvents;
    private BigDecimal observedSliPercentage;
    private BigDecimal targetSloPercentage;
    private Long allowedBadEvents;
    private BigDecimal budgetConsumedPercentage;
    private BigDecimal remainingBudgetPercentage;
    private BigDecimal burnRate;
    private String reliabilityState;
    private String evidenceChecksumSha256;
    private Instant evaluatedAt;
}

