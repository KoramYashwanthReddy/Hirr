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
import com.hyrrapp.modules.support.billing.dto.*;
import com.hyrrapp.modules.support.billing.entity.SupportPlanChangeRequestEntity;
import com.hyrrapp.modules.support.billing.entity.SupportSubscriptionDiscrepancyEntity;
import com.hyrrapp.modules.support.billing.entity.SupportSubscriptionReconciliationEntity;
import com.hyrrapp.modules.support.billing.repository.SupportPlanChangeRequestRepository;
import com.hyrrapp.modules.support.billing.repository.SupportSubscriptionDiscrepancyRepository;
import com.hyrrapp.modules.support.billing.repository.SupportSubscriptionReconciliationRepository;
import com.hyrrapp.modules.support.billing.service.SupportSubscriptionAuditService;
import com.hyrrapp.modules.support.billing.service.SupportSubscriptionReconciliationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class SupportSubscriptionReconciliationServiceImpl implements SupportSubscriptionReconciliationService {

    private final SupportSubscriptionReconciliationRepository reconciliationRepository;
    private final SupportSubscriptionDiscrepancyRepository discrepancyRepository;
    private final SupportPlanChangeRequestRepository planChangeRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final EntitlementEvaluationService entitlementEvaluationService;
    private final EntitlementProvisioningService entitlementProvisioningService;
    private final SupportSubscriptionAuditService auditService;

    @Override
    @Transactional
    public SubscriptionReconciliationResponse triggerReconciliation(TriggerReconciliationRequest request, UserPrincipal principal) {
        log.info("Triggering reconciliation run: mode={}, subId={}, companyId={}, actor={}",
                request.getReconciliationMode(), request.getSubscriptionId(), request.getCompanyId(), principal.getUsername());

        String reference = "SREC-" + LocalDateTime.now().getYear() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String actorId = principal.getId() != null ? principal.getId().toString() : principal.getUsername();
        String scope = request.getScope() != null ? request.getScope() :
                (request.getSubscriptionId() != null ? "SUBSCRIPTION" : (request.getCompanyId() != null ? "COMPANY" : "GLOBAL"));

        SupportSubscriptionReconciliationEntity recEntity = SupportSubscriptionReconciliationEntity.builder()
                .reconciliationReference(reference)
                .subscriptionId(request.getSubscriptionId())
                .companyId(request.getCompanyId())
                .billingCaseId(request.getBillingCaseId())
                .reconciliationMode(request.getReconciliationMode())
                .scope(scope)
                .status("RUNNING")
                .recordsInspected(0)
                .discrepanciesDetected(0)
                .discrepanciesResolved(0)
                .summary("Reconciliation run initiated in " + request.getReconciliationMode() + " mode.")
                .executedById(actorId)
                .executedByName(principal.getUsername())
                .startedAt(LocalDateTime.now())
                .build();

        SupportSubscriptionReconciliationEntity savedRec = reconciliationRepository.save(recEntity);

        List<SubscriptionEntity> targets = new ArrayList<>();
        if (request.getSubscriptionId() != null) {
            subscriptionRepository.findById(request.getSubscriptionId()).ifPresent(targets::add);
        } else if (request.getCompanyId() != null) {
            targets.addAll(subscriptionRepository.findByCompanyId(request.getCompanyId()));
        } else {
            targets.addAll(subscriptionRepository.findAll());
        }

        int inspected = 0;
        int detected = 0;
        int resolved = 0;

        for (SubscriptionEntity sub : targets) {
            inspected++;
            List<SupportSubscriptionDiscrepancyEntity> detectedList = detectDiscrepanciesForSubscription(sub, savedRec.getId(), request.getBillingCaseId());
            for (SupportSubscriptionDiscrepancyEntity disc : detectedList) {
                detected++;
                SupportSubscriptionDiscrepancyEntity savedDisc = discrepancyRepository.save(disc);

                // If in CONTROLLED_CORRECTION or ENTITLEMENT_REFRESH mode and discrepancy is auto-remediable:
                if (("CONTROLLED_CORRECTION".equalsIgnoreCase(request.getReconciliationMode()) ||
                     "ENTITLEMENT_REFRESH".equalsIgnoreCase(request.getReconciliationMode())) &&
                    ("MISSING_PROVISIONING".equalsIgnoreCase(savedDisc.getCategory()) ||
                     "UNENTITLED_FEATURE_ACCESS".equalsIgnoreCase(savedDisc.getCategory()))) {

                    try {
                        entitlementProvisioningService.reconcileSubscription(sub.getId());
                        savedDisc.setStatus("REMEDIATED");
                        savedDisc.setRemediationAction("FORCE_ENTITLEMENT_REFRESH");
                        savedDisc.setRemediationOutcome("Entitlements refreshed automatically during reconciliation run.");
                        savedDisc.setResolvedBy(principal.getUsername());
                        savedDisc.setResolvedAt(LocalDateTime.now());
                        discrepancyRepository.save(savedDisc);
                        resolved++;
                    } catch (Exception ex) {
                        log.warn("Automatic discrepancy remediation failed for subId={}: {}", sub.getId(), ex.getMessage());
                    }
                }
            }

            if ("ENTITLEMENT_REFRESH".equalsIgnoreCase(request.getReconciliationMode())) {
                try {
                    entitlementProvisioningService.reconcileSubscription(sub.getId());
                } catch (Exception ex) {
                    log.warn("Entitlement refresh failed for subId={}: {}", sub.getId(), ex.getMessage());
                }
            }
        }

        savedRec.setRecordsInspected(inspected);
        savedRec.setDiscrepanciesDetected(detected);
        savedRec.setDiscrepanciesResolved(resolved);
        savedRec.setCompletedAt(LocalDateTime.now());
        savedRec.setStatus(detected > resolved ? "REMEDIATION_REQUIRED" : "COMPLETED");
        savedRec.setSummary(String.format("Reconciliation completed. Inspected %d subscription(s), detected %d discrepancies, resolved %d.",
                inspected, detected, resolved));

        SupportSubscriptionReconciliationEntity finalSaved = reconciliationRepository.save(savedRec);

        auditService.logSubscriptionEvent(
                request.getSubscriptionId(),
                null,
                finalSaved.getId(),
                null,
                "RECONCILIATION_RUN_COMPLETED",
                "RUNNING",
                finalSaved.getStatus(),
                actorId,
                principal.getUsername(),
                finalSaved.getSummary(),
                "{\"detected\":" + detected + ",\"resolved\":" + resolved + "}"
        );

        return mapToResponse(finalSaved);
    }

    private List<SupportSubscriptionDiscrepancyEntity> detectDiscrepanciesForSubscription(
            SubscriptionEntity sub,
            Long reconciliationId,
            Long billingCaseId
    ) {
        List<SupportSubscriptionDiscrepancyEntity> discrepancies = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        // 1. STATUS_PAYMENT_MISMATCH
        if (sub.getStatus() == SubscriptionStatus.ACTIVE &&
                ("FAILED".equalsIgnoreCase(sub.getPaymentStatus()) || "UNPAID".equalsIgnoreCase(sub.getPaymentStatus()))) {
            discrepancies.add(createDiscrepancy(
                    reconciliationId, sub, billingCaseId,
                    "STATUS_PAYMENT_MISMATCH",
                    "HIGH",
                    "PAID status corresponding to ACTIVE subscription",
                    "Subscription status is ACTIVE but paymentStatus is " + sub.getPaymentStatus(),
                    "Review recent transactions, retry payment or transition subscription to IN_GRACE_PERIOD"
            ));
        }

        // 2. EXPIRED_ACTIVE_PERIOD
        if (sub.getStatus() == SubscriptionStatus.ACTIVE &&
                sub.getCurrentPeriodEnd() != null && sub.getCurrentPeriodEnd().isBefore(now)) {
            discrepancies.add(createDiscrepancy(
                    reconciliationId, sub, billingCaseId,
                    "EXPIRED_ACTIVE_PERIOD",
                    "HIGH",
                    "Current billing period end must be >= current timestamp",
                    "Period ended on " + sub.getCurrentPeriodEnd() + " without renewal or status transition",
                    "Execute renewal sweep or cancel subscription"
            ));
        }

        // 3. TRIAL_CONVERSION_FAILURE
        if (sub.getStatus() == SubscriptionStatus.TRIALING &&
                sub.getTrialExpirationDate() != null && sub.getTrialExpirationDate().isBefore(now)) {
            discrepancies.add(createDiscrepancy(
                    reconciliationId, sub, billingCaseId,
                    "TRIAL_CONVERSION_FAILURE",
                    "MEDIUM",
                    "Trial period must convert to ACTIVE or EXPIRED at trialExpirationDate",
                    "Trial expired on " + sub.getTrialExpirationDate() + " but subscription remains in TRIALING",
                    "Trigger trial conversion or mark trial expired"
            ));
        }

        // 4. MISSING_PROVISIONING
        try {
            List<SubscriptionEntitlementDto> entitlements = entitlementEvaluationService.getSubscriptionEntitlements(sub.getId());
            if (entitlements == null || entitlements.isEmpty()) {
                discrepancies.add(createDiscrepancy(
                        reconciliationId, sub, billingCaseId,
                        "MISSING_PROVISIONING",
                        "CRITICAL",
                        "Active entitlements corresponding to plan #" + sub.getPlanId(),
                        "No provisioning records found in entitlement table for subscription",
                        "Execute FORCE_ENTITLEMENT_REFRESH to restore features"
                ));
            }
        } catch (Exception ex) {
            log.warn("Entitlement check error: {}", ex.getMessage());
        }

        // 5. BILLING_INTERVAL_DESYNC
        if (sub.getPlanId() != null) {
            subscriptionPlanRepository.findById(sub.getPlanId()).ifPresent(plan -> {
                if (plan.getBillingInterval() != null && sub.getBillingInterval() != null &&
                    !plan.getBillingInterval().name().equalsIgnoreCase(sub.getBillingInterval().name())) {
                    discrepancies.add(createDiscrepancy(
                            reconciliationId, sub, billingCaseId,
                            "BILLING_INTERVAL_DESYNC",
                            "MEDIUM",
                            "Subscription interval matching plan: " + plan.getBillingInterval(),
                            "Subscription interval is: " + sub.getBillingInterval(),
                            "Align subscription billing interval with plan master configuration"
                    ));
                }
            });
        }

        return discrepancies;
    }

    private SupportSubscriptionDiscrepancyEntity createDiscrepancy(
            Long reconciliationId,
            SubscriptionEntity sub,
            Long billingCaseId,
            String category,
            String severity,
            String expected,
            String observed,
            String recommended
    ) {
        String ref = "SDISC-" + LocalDateTime.now().getYear() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return SupportSubscriptionDiscrepancyEntity.builder()
                .discrepancyReference(ref)
                .reconciliationId(reconciliationId)
                .subscriptionId(sub.getId())
                .companyId(sub.getCompanyId())
                .billingCaseId(billingCaseId)
                .category(category)
                .severity(severity)
                .status("DETECTED")
                .expectedState(expected)
                .observedState(observed)
                .recommendedAction(recommended)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional
    public SubscriptionDiscrepancyResponse remediateDiscrepancy(Long discrepancyId, RemediateDiscrepancyRequest request, UserPrincipal principal) {
        log.info("Remediating discrepancy id={} with action={} by user={}",
                discrepancyId, request.getRemediationAction(), principal.getUsername());

        SupportSubscriptionDiscrepancyEntity entity = discrepancyRepository.findById(discrepancyId)
                .orElseThrow(() -> new IllegalArgumentException("Discrepancy not found: " + discrepancyId));

        if ("REMEDIATED".equalsIgnoreCase(entity.getStatus()) || "RESOLVED".equalsIgnoreCase(entity.getStatus())) {
            throw new IllegalStateException("Discrepancy is already resolved.");
        }

        String action = request.getRemediationAction();
        String outcome;
        String newStatus;

        if ("MARK_IGNORED".equalsIgnoreCase(action)) {
            newStatus = "IGNORED";
            outcome = "Discrepancy acknowledged and marked IGNORED: " + request.getRemediationNotes();
        } else if ("FORCE_ENTITLEMENT_REFRESH".equalsIgnoreCase(action) || "RECALCULATE_LIMITS".equalsIgnoreCase(action)) {
            entitlementProvisioningService.reconcileSubscription(entity.getSubscriptionId());
            newStatus = "REMEDIATED";
            outcome = "Authoritative entitlement recalculation successfully completed.";
        } else if ("SYNC_STATUS_WITH_PAYMENT".equalsIgnoreCase(action)) {
            subscriptionRepository.findById(entity.getSubscriptionId()).ifPresent(sub -> {
                if ("FAILED".equalsIgnoreCase(sub.getPaymentStatus())) {
                    sub.setStatus(SubscriptionStatus.PAST_DUE);
                } else if ("PAID".equalsIgnoreCase(sub.getPaymentStatus())) {
                    sub.setStatus(SubscriptionStatus.ACTIVE);
                }
                subscriptionRepository.save(sub);
            });
            newStatus = "REMEDIATED";
            outcome = "Subscription lifecycle state synchronized with payment records.";
        } else {
            newStatus = "REMEDIATED";
            outcome = "Remediation applied: " + action + (request.getRemediationNotes() != null ? " - " + request.getRemediationNotes() : "");
        }

        String oldStatus = entity.getStatus();
        entity.setStatus(newStatus);
        entity.setRemediationAction(action);
        entity.setRemediationOutcome(outcome);
        entity.setResolvedBy(principal.getUsername());
        entity.setResolvedAt(LocalDateTime.now());
        entity.setUpdatedAt(LocalDateTime.now());

        SupportSubscriptionDiscrepancyEntity saved = discrepancyRepository.save(entity);

        // Update parent reconciliation count if present
        if (entity.getReconciliationId() != null) {
            reconciliationRepository.findById(entity.getReconciliationId()).ifPresent(rec -> {
                rec.setDiscrepanciesResolved(rec.getDiscrepanciesResolved() + 1);
                if (rec.getDiscrepanciesResolved() >= rec.getDiscrepanciesDetected()) {
                    rec.setStatus("COMPLETED");
                }
                reconciliationRepository.save(rec);
            });
        }

        String actorId = principal.getId() != null ? principal.getId().toString() : principal.getUsername();
        auditService.logSubscriptionEvent(
                entity.getSubscriptionId(),
                null,
                entity.getReconciliationId(),
                entity.getId(),
                "DISCREPANCY_REMEDIATED",
                oldStatus,
                saved.getStatus(),
                actorId,
                principal.getUsername(),
                outcome,
                "{\"remediationAction\":\"" + action + "\"}"
        );

        return mapToDiscrepancyResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public SubscriptionReconciliationResponse getReconciliationById(Long reconciliationId) {
        SupportSubscriptionReconciliationEntity entity = reconciliationRepository.findById(reconciliationId)
                .orElseThrow(() -> new IllegalArgumentException("Reconciliation run not found: " + reconciliationId));
        return mapToResponse(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SubscriptionReconciliationResponse> searchReconciliations(
            String mode,
            String status,
            Long subscriptionId,
            Long companyId,
            String query,
            Pageable pageable
    ) {
        return reconciliationRepository.searchReconciliations(mode, status, subscriptionId, companyId, query, pageable)
                .map(this::mapToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public SubscriptionDiscrepancyResponse getDiscrepancyById(Long discrepancyId) {
        SupportSubscriptionDiscrepancyEntity entity = discrepancyRepository.findById(discrepancyId)
                .orElseThrow(() -> new IllegalArgumentException("Discrepancy not found: " + discrepancyId));
        return mapToDiscrepancyResponse(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SubscriptionDiscrepancyResponse> searchDiscrepancies(
            String category,
            String status,
            String severity,
            Long subscriptionId,
            String query,
            Pageable pageable
    ) {
        return discrepancyRepository.searchDiscrepancies(category, status, severity, subscriptionId, query, pageable)
                .map(this::mapToDiscrepancyResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public SubscriptionReconciliationStatsResponse getStats() {
        long totalPlanChanges = planChangeRepository.count();
        long pendingPlanChanges = planChangeRepository.countByStatus("AWAITING_APPROVAL") + planChangeRepository.countByStatus("REQUESTED");
        long appliedPlanChanges = planChangeRepository.countByStatus("APPLIED");

        long totalRecs = reconciliationRepository.count();
        long completedRecs = reconciliationRepository.countByStatus("COMPLETED");

        long totalDiscs = discrepancyRepository.count();
        long activeDiscs = discrepancyRepository.countByStatus("DETECTED") + discrepancyRepository.countByStatus("UNDER_INVESTIGATION");
        long resolvedDiscs = discrepancyRepository.countByStatus("REMEDIATED") + discrepancyRepository.countByStatus("RESOLVED");

        return SubscriptionReconciliationStatsResponse.builder()
                .totalPlanChangeRequests(totalPlanChanges)
                .pendingPlanChanges(pendingPlanChanges)
                .appliedPlanChanges(appliedPlanChanges)
                .totalReconciliations(totalRecs)
                .completedReconciliations(completedRecs)
                .totalDiscrepancies(totalDiscs)
                .activeDiscrepancies(activeDiscs)
                .resolvedDiscrepancies(resolvedDiscs)
                .build();
    }

    private SubscriptionReconciliationResponse mapToResponse(SupportSubscriptionReconciliationEntity e) {
        return SubscriptionReconciliationResponse.builder()
                .id(e.getId())
                .reconciliationReference(e.getReconciliationReference())
                .subscriptionId(e.getSubscriptionId())
                .companyId(e.getCompanyId())
                .userId(e.getUserId())
                .billingCaseId(e.getBillingCaseId())
                .reconciliationMode(e.getReconciliationMode())
                .scope(e.getScope())
                .status(e.getStatus())
                .recordsInspected(e.getRecordsInspected())
                .discrepanciesDetected(e.getDiscrepanciesDetected())
                .discrepanciesResolved(e.getDiscrepanciesResolved())
                .summary(e.getSummary())
                .executedById(e.getExecutedById())
                .executedByName(e.getExecutedByName())
                .startedAt(e.getStartedAt())
                .completedAt(e.getCompletedAt())
                .createdAt(e.getCreatedAt())
                .build();
    }

    private SubscriptionDiscrepancyResponse mapToDiscrepancyResponse(SupportSubscriptionDiscrepancyEntity e) {
        return SubscriptionDiscrepancyResponse.builder()
                .id(e.getId())
                .discrepancyReference(e.getDiscrepancyReference())
                .reconciliationId(e.getReconciliationId())
                .subscriptionId(e.getSubscriptionId())
                .companyId(e.getCompanyId())
                .transactionId(e.getTransactionId())
                .billingCaseId(e.getBillingCaseId())
                .category(e.getCategory())
                .severity(e.getSeverity())
                .status(e.getStatus())
                .expectedState(e.getExpectedState())
                .observedState(e.getObservedState())
                .recommendedAction(e.getRecommendedAction())
                .remediationAction(e.getRemediationAction())
                .remediationOutcome(e.getRemediationOutcome())
                .resolvedBy(e.getResolvedBy())
                .resolvedAt(e.getResolvedAt())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}
