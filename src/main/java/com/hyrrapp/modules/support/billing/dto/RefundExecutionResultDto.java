package com.hyrrapp.modules.support.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundExecutionResultDto {
    private Long refundRequestId;
    private String refundRequestReference;
    private Long financialRefundId;
    private String providerRefundId;
    private String status;
    private String executedBy;
    private LocalDateTime executedAt;
    private String message;
}
