package com.hyrrapp.modules.support.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundApprovalPolicyDto {
    private Long id;
    private String policyCode;
    private String name;
    private String currency;
    private BigDecimal minAmount;
    private BigDecimal maxAmount;
    private Integer requiredApprovalLevels;
    private String requiredRole;
    private Boolean separationOfDutiesEnforced;
    private Boolean active;
}
