package com.hyrrapp.modules.support.billing.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IssuePaymentReceiptRequest {

    @NotNull(message = "transactionId is required")
    private Long transactionId;

    private String notes;
}

