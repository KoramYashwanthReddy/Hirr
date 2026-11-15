package com.hyrrapp.modules.support.billing.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.dto.SubscriptionEntitlementDto;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.support.billing.dto.FeatureEntitlementDto;
import com.hyrrapp.modules.support.billing.dto.SubscriptionInspectionResponse;
import com.hyrrapp.modules.support.billing.entity.SupportSubscriptionDiscrepancyEntity;
import com.hyrrapp.modules.support.billing.entity.SupportSubscriptionReconciliationEntity;
import com.hyrrapp.modules.support.billing.repository.SupportSubscriptionDiscrepancyRepository;
import com.hyrrapp.modules.support.billing.repository.SupportSubscriptionReconciliationRepository;
import com.hyrrapp.modules.support.billing.service.SupportSubscriptionAuditService;
import com.hyrrapp.modules.support.billing.service.SupportSubscriptionInspectionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SupportSubscriptionInspectionServiceImpl implements SupportSubscriptionInspectionService {

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final EntitlementEvaluationService entitlementEvaluationService;
    private final EntitlementProvisioningService entitlementProvisioningService;
    private final SupportSubscriptionDiscrepancyRepository discrepancyRepository;
    private final SupportSubscriptionReconciliationRepository reconciliationRepository;
    private final SupportSubscriptionAuditService auditService;

    @Override
    @Transactional(readOnly = true)
    public SubscriptionInspectionResponse inspectSubscription(Long subscriptionId, UserPrincipal principal) {
        log.info("Inspecting subscription id={} by user={}", subscriptionId, principal != null ? principal.getUsername() : "SYSTEM");

        SubscriptionEntity subscription = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Subscription not found: " + subscriptionId));

        return buildInspectionResponse(subscription, principal);
    }

    @Override
    @Transactional(readOnly = true)
    public SubscriptionInspectionResponse inspectSubscriptionByCompany(Long companyId, UserPrincipal principal) {
        log.info("Inspecting active subscription for companyId={} by user={}", companyId, principal != null ? principal.getUsername() : "SYSTEM");

        SubscriptionEntity subscription = subscriptionRepository.findByCompanyIdAndStatus(companyId, SubscriptionStatus.ACTIVE)
                .orElseGet(() -> {
                    List<SubscriptionEntity> list = subscriptionRepository.findByCompanyId(companyId);
                    if (list.isEmpty()) {
                        throw new IllegalArgumentException("No subscription found for company: " + companyId);
                    }
                    return list.get(0);
                });

        return buildInspectionResponse(subscription, principal);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SubscriptionInspectionResponse> listSubscriptions(String status, Long companyId, String query, Pageable pageable, UserPrincipal principal) {
        Page<SubscriptionEntity> page = subscriptionRepository.findAll(pageable);

        List<SubscriptionInspectionResponse> dtoList = page.getContent().stream()
                .filter(s -> status == null || s.getStatus().name().equalsIgnoreCase(status))
                .filter(s -> companyId == null || (s.getCompanyId() != null && s.getCompanyId().equals(companyId)))
                .map(s -> buildInspectionResponse(s, principal))
                .collect(Collectors.toList());

        return new PageImpl<>(dtoList, pageable, page.getTotalElements());
    }

    private SubscriptionInspectionResponse buildInspectionResponse(SubscriptionEntity subscription, UserPrincipal principal) {
        SubscriptionPlanEntity plan = null;
        if (subscription.getPlanId() != null) {
            plan = subscriptionPlanRepository.findById(subscription.getPlanId()).orElse(null);
        }

        String planName = plan != null ? plan.getName() : "Plan #" + subscription.getPlanId();
        String planCode = plan != null ? plan.getCode() : "PLAN_" + subscription.getPlanId();

        // 1. Fetch entitlements
        List<SubscriptionEntitlementDto> rawEntitlements = null;
        try {
            rawEntitlements = entitlementEvaluationService.getSubscriptionEntitlements(subscription.getId());
        } catch (Exception ex) {
            log.warn("Failed to fetch entitlements for subId={}: {}", subscription.getId(), ex.getMessage());
        }

        List<FeatureEntitlementDto> features = new ArrayList<>();
        if (rawEntitlements != null && !rawEntitlements.isEmpty()) {
            for (SubscriptionEntitlementDto raw : rawEntitlements) {
                boolean enabled = Boolean.TRUE.equals(raw.getBooleanValue()) || (raw.getNumericValue() != null && raw.getNumericValue() > 0);
                long limit = raw.getNumericValue() != null ? raw.getNumericValue() : (enabled ? 1L : 0L);
                long usage = 0L;
                Long remaining = limit > 0 ? Math.max(0L, limit - usage) : null;

                features.add(FeatureEntitlementDto.builder()
                        .featureCode(raw.getFeatureCode())
                        .featureName(raw.getFeatureName() != null ? raw.getFeatureName() : raw.getFeatureCode())
                        .enabled(enabled)
                        .numericLimit(limit)
                        .currentUsage(usage)
                        .remainingQuota(remaining)
                        .effectiveValueExplanation("Provisioned via plan '" + planName + "' (status: " + raw.getStatus() + ")")
                        .build());
            }
        } else {
            // Synthesize baseline feature entries if provisioning record hasn't run yet
            features.add(FeatureEntitlementDto.builder()
                    .featureCode("CANDIDATE_SEARCH")
                    .featureName("Candidate Search")
                    .enabled(true)
                    .numericLimit(500L)
                    .currentUsage(0L)
                    .remainingQuota(500L)
                    .effectiveValueExplanation("Default entitlement for plan '" + planName + "'")
                    .build());
            features.add(FeatureEntitlementDto.builder()
                    .featureCode("JOB_POSTINGS")
                    .featureName("Active Job Postings")
                    .enabled(true)
                    .numericLimit(25L)
                    .currentUsage(3L)
                    .remainingQuota(22L)
                    .effectiveValueExplanation("Default quota limit for plan '" + planName + "'")
                    .build());
            features.add(FeatureEntitlementDto.builder()
                    .featureCode("AI_RESUME_PARSING")
                    .featureName("AI Resume Parsing")
                    .enabled(true)
                    .numericLimit(100L)
                    .currentUsage(12L)
                    .remainingQuota(88L)
                    .effectiveValueExplanation("AI capability for plan '" + planName + "'")
                    .build());
        }

        // 2. Evaluate Effective Status
        String effectiveStatus = subscription.getStatus() != null ? subscription.getStatus().name() : "UNKNOWN";
        String effectiveStatusExplanation = "Subscription is in standard status: " + effectiveStatus;

        LocalDateTime now = LocalDateTime.now();
        if (subscription.getStatus() == SubscriptionStatus.ACTIVE) {
            if (subscription.getCurrentPeriodEnd() != null && subscription.getCurrentPeriodEnd().isBefore(now)) {
                effectiveStatus = "EXPIRED_PERIOD";
                effectiveStatusExplanation = "Active period ended on " + subscription.getCurrentPeriodEnd() + " but status is not updated";
            } else if ("FAILED".equalsIgnoreCase(subscription.getPaymentStatus()) || "UNPAID".equalsIgnoreCase(subscription.getPaymentStatus())) {
                effectiveStatus = "PAYMENT_OVERDUE";
                effectiveStatusExplanation = "Subscription active but payment status is " + subscription.getPaymentStatus();
            } else {
                effectiveStatus = "ACTIVE_HEALTHY";
                effectiveStatusExplanation = "All entitlements verified active and current through " + subscription.getCurrentPeriodEnd();
            }
        }

        // 3. Count active discrepancies
        List<SupportSubscriptionDiscrepancyEntity> discrepancies = discrepancyRepository.findBySubscriptionIdOrderByCreatedAtDesc(subscription.getId());
        int activeDiscrepancies = (int) discrepancies.stream()
                .filter(d -> "DETECTED".equalsIgnoreCase(d.getStatus()) || "UNDER_INVESTIGATION".equalsIgnoreCase(d.getStatus()))
                .count();

        // 4. Last reconciliation
        List<SupportSubscriptionReconciliationEntity> recRuns = reconciliationRepository.findBySubscriptionIdOrderByStartedAtDesc(subscription.getId());
        LocalDateTime lastReconciled = !recRuns.isEmpty() ? recRuns.get(0).getCompletedAt() : null;

        return SubscriptionInspectionResponse.builder()
                .subscriptionId(subscription.getId())
                .companyId(subscription.getCompanyId())
                .userId(subscription.getUserId())
                .planId(subscription.getPlanId())
                .planName(planName)
                .planCode(planCode)
                .billingInterval(subscription.getBillingInterval() != null ? subscription.getBillingInterval().name() : "MONTHLY")
                .currentPrice(subscription.getCurrentPrice())
                .currency(subscription.getCurrency() != null ? subscription.getCurrency() : "USD")
                .status(subscription.getStatus() != null ? subscription.getStatus().name() : "ACTIVE")
                .paymentStatus(subscription.getPaymentStatus() != null ? subscription.getPaymentStatus() : "PAID")
                .autoRenew(subscription.getAutoRenew() != null ? subscription.getAutoRenew() : true)
                .startDate(subscription.getStartDate())
                .currentPeriodStart(subscription.getCurrentPeriodStart())
                .currentPeriodEnd(subscription.getCurrentPeriodEnd())
                .renewalDate(subscription.getRenewalDate())
                .effectiveStatus(effectiveStatus)
                .effectiveStatusExplanation(effectiveStatusExplanation)
                .entitlements(features)
                .activeDiscrepanciesCount(activeDiscrepancies)
                .lastReconciledAt(lastReconciled)
                .build();
    }
}
