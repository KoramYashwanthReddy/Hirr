package com.hyrrapp.modules.billing.lifecycle;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.billing.dto.SubscriptionLifecycleStatusDto;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public interface SubscriptionLifecycleManager {

    // Customer API Operations
    CustomerLifecycleSummaryDto getCustomerLifecycleSummary(Long customerId, boolean isCompany);

    CancellationPreviewDto previewCustomerCancellation(Long customerId, boolean isCompany);

    CancellationResponseDto requestCustomerCancellation(Long customerId, boolean isCompany, CancellationRequestDto request, String actor);

    CancellationReversalResponseDto reverseCustomerCancellation(Long customerId, boolean isCompany, String actor);

    CancellationReversalResponseDto resumeCustomerSubscription(Long customerId, boolean isCompany, String actor);

    List<SubscriptionLifecycleEventDto> getCustomerLifecycleHistory(Long customerId, boolean isCompany);

    // Super Admin API Operations
    LifecycleMetricsDto getMetrics();

    PageResponse<SubscriptionLifecycleStatusDto> filterSubscriptions(String search, SubscriptionStatus status, int page, int size);

    CancellationResponseDto adminCancel(Long subscriptionId, CancellationRequestDto request, String actor);

    CancellationReversalResponseDto adminReverseCancellation(Long subscriptionId, String actor);

    SubscriptionEntity adminExtendGracePeriod(Long subscriptionId, ExtendGracePeriodRequestDto request, String actor);

    SubscriptionEntity adminForceExpire(Long subscriptionId, String reason, String actor);

    // Scheduled & Background Sweep Operations
    Map<String, Object> executeLifecycleSweep();

    int processDueScheduledCancellations(LocalDateTime now);

    int processDueGracePeriodExpirations(LocalDateTime now);

    int processDueNonRenewingExpirations(LocalDateTime now);
}
