package com.hyrrapp.modules.referral.outcome.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CancelRecruitmentJobRequest {

    @NotNull(message = "jobId is required")
    private Long jobId;

    @Size(max = 2000)
    private String cancellationReason;

    @Builder.Default
    private Integer batchSize = 50;

    @Size(max = 128)
    private String idempotencyKey;
}

