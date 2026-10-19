package com.hyrrapp.modules.billing.metering.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccountUsageSummaryDto {

    private Long billingAccountId;
    private Long companyId;
    private Long subscriptionId;
    private String planName;
    private String planCode;
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;
    @Builder.Default
    private List<MetricUsageSummaryDto> metrics = new ArrayList<>();
    private long totalEventsRecorded;
    private LocalDateTime evaluatedAt;
}
