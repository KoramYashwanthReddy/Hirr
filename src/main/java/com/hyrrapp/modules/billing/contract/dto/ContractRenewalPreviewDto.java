package com.hyrrapp.modules.billing.contract.dto;

import com.hyrrapp.modules.billing.contract.domain.ContractRenewalPolicy;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ContractRenewalPreviewDto {

    private Long contractId;
    private String contractNumber;
    private Long companyId;
    private String companyName;
    private LocalDateTime currentStartDate;
    private LocalDateTime currentEndDate;
    private LocalDateTime projectedRenewalStartDate;
    private LocalDateTime projectedRenewalEndDate;
    private ContractRenewalPolicy renewalPolicy;
    private BillingInterval billingInterval;
    private String currency;
    private BigDecimal currentPrice;
    private BigDecimal renewalPrice;
    private Integer committedSeats;
    private BigDecimal additionalSeatPrice;
    private boolean eligibleForAutoRenewal;
    private String termsSummary;
}
