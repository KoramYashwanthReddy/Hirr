package com.hyrrapp.modules.billing.exception.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionExceptionDashboardSummaryDto {

    private long totalExceptions;
    private long draftCount;
    private long pendingReviewCount;
    private long pendingApprovalCount;
    private long scheduledCount;
    private long activeCount;
    private long rejectedCount;
    private long expiredCount;
    private long revokedCount;
    private long cancelledCount;
    private long failedCount;
}
