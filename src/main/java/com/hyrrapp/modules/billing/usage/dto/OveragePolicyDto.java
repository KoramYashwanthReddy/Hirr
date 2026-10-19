package com.hyrrapp.modules.billing.usage.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OveragePolicyDto {
    private Long id;
    private String metricKey;
    private Long planId;
    private String planCode;
    private Long billingAccountId;
    private Boolean isOverageEnabled;
    private BigDecimal unitPrice;
    private String currency;
    private String pricingUnit;
    private String roundingMode;
    private BigDecimal minBillableQuantity;
    private BigDecimal maxChargeCap;
    private Boolean requiresAdminApproval;
    private Boolean requiresCustomerAuthorization;
    private Boolean rolloverEnabled;
    private BigDecimal maxRolloverQuantity;
    private Integer rolloverExpiryPeriods;
    private String status;
}
