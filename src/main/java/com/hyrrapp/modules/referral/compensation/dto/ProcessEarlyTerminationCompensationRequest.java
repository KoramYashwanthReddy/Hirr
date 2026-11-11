package com.hyrrapp.modules.referral.compensation.dto;

import com.hyrrapp.modules.referral.compensation.enums.CompensationTriggerType;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProcessEarlyTerminationCompensationRequest {

    private Long earlyTerminationId;

    private Long referralSubmissionId;

    private Long payableId;

    private Long allocationId;

    @Builder.Default
    private CompensationTriggerType triggerType = CompensationTriggerType.EARLY_TERMINATION;

    @Size(max = 500, message = "Reason cannot exceed 500 characters")
    private String reason;

    @Size(max = 128, message = "Idempotency key cannot exceed 128 characters")
    private String idempotencyKey;

    @Size(max = 128, message = "Correlation ID cannot exceed 128 characters")
    private String correlationId;
}

