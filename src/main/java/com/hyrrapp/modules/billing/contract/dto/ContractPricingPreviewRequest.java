package com.hyrrapp.modules.billing.contract.dto;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ContractPricingPreviewRequest {
    private Long planId;
    private Integer seatCount;
    private String currency;
    private BillingInterval billingInterval;
    private LocalDateTime evaluationTime;
}
