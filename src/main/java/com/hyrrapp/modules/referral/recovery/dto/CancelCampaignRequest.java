package com.hyrrapp.modules.referral.recovery.dto;

import com.hyrrapp.modules.referral.recovery.enums.CancellationReasonCode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CancelCampaignRequest {

    private CancellationReasonCode reasonCode;

    @NotBlank(message = "Cancellation reason is mandatory")
    @Size(min = 5, max = 1000, message = "Cancellation reason must be between 5 and 1000 characters")
    private String reason;

    @Builder.Default
    private Boolean releaseUncommittedReservations = true;

    private String idempotencyKey;

    private String notes;
}

