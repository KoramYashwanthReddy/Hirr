package com.hyrrapp.modules.support.billing.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DuplicateTransactionCandidateDto {
    private Long transactionId;
    private String transactionNo;
    private BigDecimal amount;
    private String currency;
    private String status;
    private String providerPaymentId;
    private String providerOrderId;
    private LocalDateTime createdAt;
    private String similarityReason;
}

