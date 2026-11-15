package com.hyrrapp.modules.support.billing.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface SupportSubscriptionReconciliationService {

    SubscriptionReconciliationResponse triggerReconciliation(TriggerReconciliationRequest request, UserPrincipal principal);

    SubscriptionReconciliationResponse getReconciliationById(Long reconciliationId);

    Page<SubscriptionReconciliationResponse> searchReconciliations(
            String mode,
            String status,
            Long subscriptionId,
            Long companyId,
            String query,
            Pageable pageable
    );

    SubscriptionDiscrepancyResponse remediateDiscrepancy(Long discrepancyId, RemediateDiscrepancyRequest request, UserPrincipal principal);

    SubscriptionDiscrepancyResponse getDiscrepancyById(Long discrepancyId);

    Page<SubscriptionDiscrepancyResponse> searchDiscrepancies(
            String category,
            String status,
            String severity,
            Long subscriptionId,
            String query,
            Pageable pageable
    );

    SubscriptionReconciliationStatsResponse getStats();
}
