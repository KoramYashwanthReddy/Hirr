package com.hyrrapp.modules.referral.credits.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Result DTO returned upon executing a credit maturation sweep.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditMaturationSweepResultDto {

    private String sweepId;
    private LocalDateTime executedAt;
    private Long companyId;
    private boolean dryRun;
    private int processedCount;
    private int maturedCount;
    private int skippedCount;
    private int failedCount;

    @Builder.Default
    private BigDecimal totalCreditsMatured = BigDecimal.ZERO;

    @Builder.Default
    private List<String> maturedAwardReferences = new ArrayList<>();

    @Builder.Default
    private List<String> skippedReasons = new ArrayList<>();

    @Builder.Default
    private List<String> failureDetails = new ArrayList<>();

    private long executionDurationMs;
}

