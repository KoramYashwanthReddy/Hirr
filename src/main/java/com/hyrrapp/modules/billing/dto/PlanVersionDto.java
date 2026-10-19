package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.PlanVersionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlanVersionDto {
    private Long id;
    private Long planId;
    private String planCode;
    private Integer versionNumber;
    private String name;
    private String description;
    private PlanAudience audience;
    private BillingInterval billingInterval;
    private BigDecimal price;
    private String currency;
    private Integer trialPeriodDays;
    private Object features;
    private Object limits;
    private PlanVersionStatus status;
    private LocalDateTime effectiveStartDate;
    private LocalDateTime effectiveEndDate;
    private String changeSummary;
    private LocalDateTime publishedAt;
    private String publishedBy;
    private String approvedBy;
    private LocalDateTime approvedAt;
    private String approvalNotes;
    private LocalDateTime scheduledPublishAt;
    private String scheduledJobId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private boolean immutable;
}
