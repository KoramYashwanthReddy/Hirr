package com.hyrrapp.modules.billing.dto.invoice;

import com.hyrrapp.modules.billing.entity.InvoiceDeliveryFailureClassification;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceDeliveryAttemptDto {

    private Long id;
    private Long deliveryId;
    private Integer attemptNumber;
    private LocalDateTime attemptedAt;
    private String status;
    private String errorMessage;
    private InvoiceDeliveryFailureClassification failureClassification;
    private String providerResponseCode;
    private String providerMessageId;
    private Long latencyMs;
}
