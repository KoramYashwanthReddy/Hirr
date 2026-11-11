package com.hyrrapp.modules.referral.credits.dto;

import lombok.*;

import java.time.LocalDateTime;

/**
 * Parameters for executing credit lifecycle sweeps (maturation or expiration).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditLifecycleSweepRequest {

    @Builder.Default
    private Integer batchSize = 100;

    private Long companyId;
    private Boolean dryRun;
    private LocalDateTime evaluationTimestamp;
    private String idempotencyKey;
    private String triggeredBy;
}

