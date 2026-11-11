package com.hyrrapp.modules.referral.outcome.dto;

import com.hyrrapp.modules.referral.outcome.model.OutcomeReasonCategory;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CancelInterviewOutcomeRequest {

    @NotNull(message = "interviewId is required")
    private Long interviewId;

    private OutcomeReasonCategory reasonCategory;

    @Size(max = 2000)
    private String cancellationReason;

    @Size(max = 128)
    private String idempotencyKey;
}

