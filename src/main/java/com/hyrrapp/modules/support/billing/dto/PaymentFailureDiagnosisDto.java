package com.hyrrapp.modules.support.billing.dto;

import lombok.*;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentFailureDiagnosisDto {
    private Long transactionId;
    private String transactionNo;
    private String status;
    private String failureCode;
    private String failureReason;
    private String failureClassification;
    private String processingStage;
    private String sanitizedProviderResponse;
    private String correlationId;
    private boolean retryEligible;
    private List<String> recommendations;
    private LocalDateTime diagnosedAt;
}

