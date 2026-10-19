package com.hyrrapp.modules.billing.lifecycle;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LifecycleMetricsDto {
    private long activeSubscriptions;
    private long cancelScheduledSubscriptions;
    private long inGracePeriodSubscriptions;
    private long pastDueSubscriptions;
    private long expiredSubscriptions;
    private long canceledSubscriptions;
    private long totalCancellationsRecorded;
    private long revokedCancellationsCount;
}
