package com.hyrrapp.modules.referral.compensation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchCompensationExecutionSummaryDto {

    private String batchExecutionId;

    private int totalDiscovered;

    private int totalEvaluated;

    private int totalCompensated;

    private int totalHeldForReview;

    private int totalNoAction;

    private int totalFailed;

    private LocalDateTime startedAt;

    private LocalDateTime completedAt;
}

