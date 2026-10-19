package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.domain.model.BillingIntervalUnit;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SchedulePreviewDto {
    private Long subscriptionId;
    private BillingIntervalUnit currentIntervalUnit;
    private Integer currentIntervalCount;
    private BillingIntervalUnit proposedIntervalUnit;
    private Integer proposedIntervalCount;
    private Integer anchorDay;
    private LocalDateTime currentPeriodEnd;
    private LocalDateTime proposedNextPeriodStart;
    private LocalDateTime proposedNextPeriodEnd;
    private String billingAnchorPolicy;
}
