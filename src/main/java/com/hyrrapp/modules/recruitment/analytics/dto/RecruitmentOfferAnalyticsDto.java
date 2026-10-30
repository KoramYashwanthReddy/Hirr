package com.hyrrapp.modules.recruitment.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruitmentOfferAnalyticsDto {

    private Long companyId;
    private LocalDate startDate;
    private LocalDate endDate;

    private int offersGenerated;
    private int offersApproved;
    private int offersDelivered;
    private int offersAccepted;
    private int offersRejected;
    private int offersExpired;
    private int offersRevisionRequested;
    private int offersPending;

    /**
     * Acceptance Rate = (offersAccepted / (offersAccepted + offersRejected + offersExpired)) * 100
     * Excludes pending offers from denominator to prevent skewing ongoing decisions.
     */
    private Double acceptanceRate;

    /**
     * Decided offers count = accepted + rejected + expired.
     */
    private int decidedOffersCount;

    /**
     * Compensation Data Governance (Module 33):
     * Masked unless caller is COMPANY_ADMIN, COMPANY_OWNER, or SUPER_ADMIN.
     */
    private boolean compensationMetricsVisible;
    private BigDecimal averageAnnualSalary;
    private BigDecimal medianAnnualSalary;
    private String currency;

    private LocalDateTime calculatedAt;
}

