package com.hyrrapp.modules.support.billing.dto;

import lombok.*;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionStatusVerificationDto {
    private Long transactionId;
    private String transactionNo;
    private String internalStatus;
    private String providerStatus;
    private String providerOrderId;
    private String providerPaymentId;
    private boolean statusMatched;
    private String discrepancyType;
    private String discrepancyDetails;
    private LocalDateTime lastCheckedAt;
    private LocalDateTime verifiedAt;
    private String verifiedBy;
    private String recommendedAction;
}

