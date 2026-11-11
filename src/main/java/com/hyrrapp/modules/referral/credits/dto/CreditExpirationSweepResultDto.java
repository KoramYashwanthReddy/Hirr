package com.hyrrapp.modules.referral.credits.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Result DTO returned upon executing a credit expiration sweep.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditExpirationSweepResultDto {

    private String sweepId;
    private LocalDateTime executedAt;
    private Long companyId;
    private boolean dryRun;
    private int processedCount;
    private int expiredCount;
    private int skippedCount;
    private int failedCount;

    @Builder.Default
    private BigDecimal totalCreditsExpired = BigDecimal.ZERO;

    @Builder.Default
    private List<String> expiredAwardReferences = new ArrayList<>();

    @Builder.Default
    private List<String> skippedReasons = new ArrayList<>();

    @Builder.Default
    private List<String> failureDetails = new ArrayList<>();

    private long executionDurationMs;
}

