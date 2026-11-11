package com.hyrrapp.modules.referral.credits.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Result DTO returned upon executing a sweep across timed-out credit reservations.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReservationExpirationSweepResultDto {

    private String sweepId;
    private LocalDateTime executedAt;
    private int processedCount;
    private int releasedCount;
    private int failedCount;

    @Builder.Default
    private BigDecimal totalCreditsReleased = BigDecimal.ZERO;

    @Builder.Default
    private List<String> releasedReservationReferences = new ArrayList<>();

    @Builder.Default
    private List<String> failureDetails = new ArrayList<>();

    private long executionDurationMs;
}

