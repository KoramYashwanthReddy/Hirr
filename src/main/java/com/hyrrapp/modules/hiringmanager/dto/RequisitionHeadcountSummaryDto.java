package com.hyrrapp.modules.hiringmanager.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequisitionHeadcountSummaryDto {

    private Long requisitionId;
    private String requisitionNumber;
    private Long companyId;
    private Long jobPostingId;
    private String title;
    private String department;
    private Integer requestedHeadcount;
    private Integer approvedHeadcount;
    private Integer filledHeadcount;
    private Integer remainingHeadcount;
    private Double fillRatePercentage;
    private BigDecimal allocatedBudget;
    private BigDecimal minSalary;
    private BigDecimal maxSalary;
    private String currency;
    private String status;
    private boolean isFullyFilled;
}

