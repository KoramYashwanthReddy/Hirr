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
public class RejectApplicationOutcomeRequest {

    @NotNull(message = "reasonCategory is required")
    private OutcomeReasonCategory reasonCategory;

    @Size(max = 2000)
    private String rejectionReason;

    @Size(max = 2000)
    private String notes;

    @Size(max = 128)
    private String idempotencyKey;
}

