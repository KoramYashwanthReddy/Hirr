package com.hyrrapp.modules.support.privacy.dto;

import lombok.*;
import java.time.Instant;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RetentionExecutionResultDto {

    private String policyId;
    private String executionId;
    private String resourceCategory;
    private String postRetentionAction;
    private Integer totalEvaluated;
    private Integer successfullyPurged;
    private Integer blockedByHold;
    private Integer failedCount;
    private List<String> purgedResourceIds;
    private List<String> heldResourceIds;
    private List<String> failureDetails;
    private String status; // COMPLETED, PARTIALLY_FAILED, BLOCKED
    private Instant executedAt;
}

