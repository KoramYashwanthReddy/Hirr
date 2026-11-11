package com.hyrrapp.modules.referral.maturation.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BatchMaturationExecutionSummaryDto {

    private String batchExecutionId;
    private LocalDateTime executedAt;
    private int totalDiscovered;
    private int totalEvaluated;
    private int totalMatured;
    private int totalHeldOrDeferred;
    private int totalDisqualified;
    private int totalFailed;
    private long durationMs;

    @Builder.Default
    private List<RewardMaturationEvaluationResultDto> results = new ArrayList<>();
}

