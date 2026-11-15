package com.hyrrapp.modules.support.billing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequestReverificationRequest {

    @NotBlank(message = "Reverification reason is required")
    private String reverificationReason;

    private String newEvidenceNotes;

    private Long transactionId;

    private Long refundId;

    private Long disputeId;

    private Long subscriptionId;
}
