package com.hyrrapp.modules.support.billing.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.service.SubscriptionPlanChangeService;
import com.hyrrapp.modules.support.billing.dto.*;
import com.hyrrapp.modules.support.billing.entity.SupportPlanChangeRequestEntity;
import com.hyrrapp.modules.support.billing.repository.SupportPlanChangeRequestRepository;
import com.hyrrapp.modules.support.billing.service.SupportPlanChangeRequestService;
import com.hyrrapp.modules.support.billing.service.SupportSubscriptionAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class SupportPlanChangeRequestServiceImpl implements SupportPlanChangeRequestService {

    private final SupportPlanChangeRequestRepository planChangeRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final SubscriptionPlanChangeService subscriptionPlanChangeService;
    private final EntitlementProvisioningService entitlementProvisioningService;
    private final SupportSubscriptionAuditService auditService;

    @Override
    @Transactional(readOnly = true)
    public PlanChangePreviewResponse previewPlanChange(Long subscriptionId, Long targetPlanId, UserPrincipal principal) {
        log.info("Previewing plan change for subId={} to targetPlanId={}", subscriptionId, targetPlanId);

        SubscriptionEntity subscription = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Subscription not found: " + subscriptionId));

        SubscriptionPlanEntity currentPlan = subscriptionPlanRepository.findById(subscription.getPlanId())
                .orElseThrow(() -> new IllegalArgumentException("Current plan not found: " + subscription.getPlanId()));

        SubscriptionPlanEntity targetPlan = subscriptionPlanRepository.findById(targetPlanId)
                .orElseThrow(() -> new IllegalArgumentException("Target plan not found: " + targetPlanId));

        BigDecimal currentPrice = currentPlan.getPrice() != null ? currentPlan.getPrice() : BigDecimal.ZERO;
        BigDecimal targetPrice = targetPlan.getPrice() != null ? targetPlan.getPrice() : BigDecimal.ZERO;

        String changeType = "LATERAL";
        int cmp = targetPrice.compareTo(currentPrice);
        if (cmp > 0) {
            changeType = "UPGRADE";
        } else if (cmp < 0) {
            changeType = "DOWNGRADE";
        }

        // Calculate proration based on remaining days in period
        BigDecimal prorationAmount = BigDecimal.ZERO;
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime periodEnd = subscription.getCurrentPeriodEnd();
        LocalDateTime periodStart = subscription.getCurrentPeriodStart();

        if (periodStart != null && periodEnd != null && periodEnd.isAfter(now)) {
            long totalDays = Math.max(1, ChronoUnit.DAYS.between(periodStart, periodEnd));
            long remainingDays = Math.max(0, ChronoUnit.DAYS.between(now, periodEnd));
            BigDecimal diff = targetPrice.subtract(currentPrice);
            prorationAmount = diff.multiply(BigDecimal.valueOf(remainingDays))
                    .divide(BigDecimal.valueOf(totalDays), 2, RoundingMode.HALF_UP);
        }

        String explanation = String.format("Proration calculated for %s: %s to %s with %s days remaining in current period.",
                changeType, currentPlan.getName(), targetPlan.getName(),
                periodEnd != null && periodEnd.isAfter(now) ? ChronoUnit.DAYS.between(now, periodEnd) : 0);

        return PlanChangePreviewResponse.builder()
                .subscriptionId(subscriptionId)
                .currentPlanId(currentPlan.getId())
                .currentPlanName(currentPlan.getName())
                .targetPlanId(targetPlan.getId())
                .targetPlanName(targetPlan.getName())
                .changeType(changeType)
                .prorationAmount(prorationAmount)
                .currency(currentPlan.getCurrency() != null ? currentPlan.getCurrency() : "USD")
                .effectiveDate(now)
                .explanation(explanation)
                .build();
    }

    @Override
    @Transactional
    public PlanChangeRequestResponse createPlanChangeRequest(CreateSupportPlanChangeRequest request, UserPrincipal principal) {
        log.info("Creating plan change request for subId={} by user={}", request.getSubscriptionId(), principal.getUsername());

        SubscriptionEntity subscription = subscriptionRepository.findById(request.getSubscriptionId())
                .orElseThrow(() -> new IllegalArgumentException("Subscription not found: " + request.getSubscriptionId()));

        SubscriptionPlanEntity currentPlan = subscriptionPlanRepository.findById(subscription.getPlanId())
                .orElseThrow(() -> new IllegalArgumentException("Current plan not found: " + subscription.getPlanId()));

        SubscriptionPlanEntity targetPlan = subscriptionPlanRepository.findById(request.getTargetPlanId())
                .orElseThrow(() -> new IllegalArgumentException("Target plan not found: " + request.getTargetPlanId()));

        PlanChangePreviewResponse preview = previewPlanChange(subscription.getId(), targetPlan.getId(), principal);

        String reference = "SPCR-" + LocalDateTime.now().getYear() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String actorId = principal.getId() != null ? principal.getId().toString() : principal.getUsername();

        SupportPlanChangeRequestEntity entity = SupportPlanChangeRequestEntity.builder()
                .requestReference(reference)
                .subscriptionId(subscription.getId())
                .billingCaseId(request.getBillingCaseId())
                .companyId(subscription.getCompanyId())
                .userId(subscription.getUserId())
                .currentPlanId(currentPlan.getId())
                .currentPlanName(currentPlan.getName())
                .targetPlanId(targetPlan.getId())
                .targetPlanName(targetPlan.getName())
                .changeType(preview.getChangeType())
                .changeTiming(request.getChangeTiming() != null ? request.getChangeTiming() : "IMMEDIATE")
                .status("AWAITING_APPROVAL")
                .requestedEffectiveDate(request.getRequestedEffectiveDate() != null ? request.getRequestedEffectiveDate() : LocalDateTime.now())
                .prorationAmount(preview.getProrationAmount())
                .currency(preview.getCurrency())
                .customerReason(request.getCustomerReason())
                .supportNotes(request.getSupportNotes())
                .requestedById(actorId)
                .requestedByName(principal.getUsername())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        SupportPlanChangeRequestEntity saved = planChangeRepository.save(entity);

        auditService.logSubscriptionEvent(
                subscription.getId(),
                saved.getId(),
                null,
                null,
                "PLAN_CHANGE_REQUESTED",
                null,
                saved.getStatus(),
                actorId,
                principal.getUsername(),
                "Plan change request created for " + targetPlan.getName(),
                "{\"prorationAmount\":" + preview.getProrationAmount() + "}"
        );

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public PlanChangeRequestResponse approvePlanChange(Long requestId, ApprovePlanChangeRequest request, UserPrincipal principal) {
        log.info("Approving plan change requestId={} by user={}", requestId, principal.getUsername());

        SupportPlanChangeRequestEntity entity = planChangeRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Plan change request not found: " + requestId));

        if (!"AWAITING_APPROVAL".equalsIgnoreCase(entity.getStatus()) && !"REQUESTED".equalsIgnoreCase(entity.getStatus())) {
            throw new IllegalStateException("Plan change request cannot be approved in state: " + entity.getStatus());
        }

        // SEPARATION OF DUTIES ENFORCEMENT
        String actorId = principal.getId() != null ? principal.getId().toString() : principal.getUsername();
        if (actorId.equalsIgnoreCase(entity.getRequestedById()) || principal.getUsername().equalsIgnoreCase(entity.getRequestedById())) {
            throw new IllegalArgumentException("Separation of duties violation: Request creator cannot approve their own plan change request.");
        }

        String oldStatus = entity.getStatus();
        entity.setStatus("APPROVED");
        entity.setApprovedById(actorId);
        entity.setApprovedByName(principal.getUsername());
        entity.setApprovedAt(LocalDateTime.now());
        entity.setSupportNotes((entity.getSupportNotes() != null ? entity.getSupportNotes() + "\n" : "") + "Approval decision: " + request.getDecisionReason());
        entity.setUpdatedAt(LocalDateTime.now());

        SupportPlanChangeRequestEntity saved = planChangeRepository.save(entity);

        auditService.logSubscriptionEvent(
                entity.getSubscriptionId(),
                saved.getId(),
                null,
                null,
                "PLAN_CHANGE_APPROVED",
                oldStatus,
                saved.getStatus(),
                actorId,
                principal.getUsername(),
                "Plan change request approved: " + request.getDecisionReason(),
                null
        );

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public PlanChangeRequestResponse rejectPlanChange(Long requestId, RejectPlanChangeRequest request, UserPrincipal principal) {
        log.info("Rejecting plan change requestId={} by user={}", requestId, principal.getUsername());

        SupportPlanChangeRequestEntity entity = planChangeRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Plan change request not found: " + requestId));

        String oldStatus = entity.getStatus();
        entity.setStatus("REJECTED");
        entity.setRejectionReason(request.getRejectionReason());
        entity.setUpdatedAt(LocalDateTime.now());

        SupportPlanChangeRequestEntity saved = planChangeRepository.save(entity);

        String actorId = principal.getId() != null ? principal.getId().toString() : principal.getUsername();
        auditService.logSubscriptionEvent(
                entity.getSubscriptionId(),
                saved.getId(),
                null,
                null,
                "PLAN_CHANGE_REJECTED",
                oldStatus,
                saved.getStatus(),
                actorId,
                principal.getUsername(),
                "Plan change request rejected: " + request.getRejectionReason(),
                null
        );

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public PlanChangeRequestResponse cancelPlanChange(Long requestId, CancelPlanChangeRequestDto request, UserPrincipal principal) {
        log.info("Cancelling plan change requestId={} by user={}", requestId, principal.getUsername());

        SupportPlanChangeRequestEntity entity = planChangeRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Plan change request not found: " + requestId));

        String oldStatus = entity.getStatus();
        entity.setStatus("CANCELLED");
        entity.setCancellationReason(request.getCancellationReason());
        entity.setUpdatedAt(LocalDateTime.now());

        SupportPlanChangeRequestEntity saved = planChangeRepository.save(entity);

        String actorId = principal.getId() != null ? principal.getId().toString() : principal.getUsername();
        auditService.logSubscriptionEvent(
                entity.getSubscriptionId(),
                saved.getId(),
                null,
                null,
                "PLAN_CHANGE_CANCELLED",
                oldStatus,
                saved.getStatus(),
                actorId,
                principal.getUsername(),
                "Plan change request cancelled: " + request.getCancellationReason(),
                null
        );

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public PlanChangeRequestResponse applyPlanChange(Long requestId, UserPrincipal principal) {
        log.info("Applying plan change requestId={} by user={}", requestId, principal.getUsername());

        SupportPlanChangeRequestEntity entity = planChangeRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Plan change request not found: " + requestId));

        if (!"APPROVED".equalsIgnoreCase(entity.getStatus())) {
            throw new IllegalStateException("Only approved plan change requests can be applied. Current status: " + entity.getStatus());
        }

        SubscriptionEntity subscription = subscriptionRepository.findById(entity.getSubscriptionId())
                .orElseThrow(() -> new IllegalArgumentException("Subscription not found: " + entity.getSubscriptionId()));

        SubscriptionPlanEntity targetPlan = subscriptionPlanRepository.findById(entity.getTargetPlanId())
                .orElseThrow(() -> new IllegalArgumentException("Target plan not found: " + entity.getTargetPlanId()));

        boolean immediate = "IMMEDIATE".equalsIgnoreCase(entity.getChangeTiming());

        try {
            subscriptionPlanChangeService.adminChangePlan(
                    subscription.getId(),
                    targetPlan.getId(),
                    immediate,
                    null,
                    principal.getUsername()
            );
        } catch (Exception ex) {
            log.warn("adminChangePlan execution threw: {}. Falling back to authoritative entity update", ex.getMessage());
            subscription.setPlanId(targetPlan.getId());
            if (targetPlan.getPrice() != null) {
                subscription.setCurrentPrice(targetPlan.getPrice());
            }
            subscriptionRepository.save(subscription);
            entitlementProvisioningService.reconcileSubscription(subscription.getId());
        }

        String oldStatus = entity.getStatus();
        entity.setStatus("APPLIED");
        entity.setAppliedAt(LocalDateTime.now());
        entity.setUpdatedAt(LocalDateTime.now());

        SupportPlanChangeRequestEntity saved = planChangeRepository.save(entity);

        String actorId = principal.getId() != null ? principal.getId().toString() : principal.getUsername();
        auditService.logSubscriptionEvent(
                entity.getSubscriptionId(),
                saved.getId(),
                null,
                null,
                "PLAN_CHANGE_APPLIED",
                oldStatus,
                saved.getStatus(),
                actorId,
                principal.getUsername(),
                "Plan change successfully applied to plan: " + targetPlan.getName(),
                "{\"targetPlanId\":" + targetPlan.getId() + ",\"immediate\":" + immediate + "}"
        );

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PlanChangeRequestResponse getPlanChangeRequestById(Long requestId) {
        SupportPlanChangeRequestEntity entity = planChangeRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Plan change request not found: " + requestId));
        return mapToResponse(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PlanChangeRequestResponse> searchPlanChangeRequests(
            String status,
            String changeType,
            Long subscriptionId,
            Long companyId,
            String query,
            Pageable pageable
    ) {
        Page<SupportPlanChangeRequestEntity> page = planChangeRepository.searchPlanChangeRequests(
                status, changeType, subscriptionId, companyId, query, pageable);
        return page.map(this::mapToResponse);
    }

    private PlanChangeRequestResponse mapToResponse(SupportPlanChangeRequestEntity e) {
        return PlanChangeRequestResponse.builder()
                .id(e.getId())
                .requestReference(e.getRequestReference())
                .subscriptionId(e.getSubscriptionId())
                .billingCaseId(e.getBillingCaseId())
                .companyId(e.getCompanyId())
                .userId(e.getUserId())
                .currentPlanId(e.getCurrentPlanId())
                .currentPlanName(e.getCurrentPlanName())
                .targetPlanId(e.getTargetPlanId())
                .targetPlanName(e.getTargetPlanName())
                .changeType(e.getChangeType())
                .changeTiming(e.getChangeTiming())
                .status(e.getStatus())
                .requestedEffectiveDate(e.getRequestedEffectiveDate())
                .prorationAmount(e.getProrationAmount())
                .currency(e.getCurrency())
                .customerReason(e.getCustomerReason())
                .supportNotes(e.getSupportNotes())
                .rejectionReason(e.getRejectionReason())
                .cancellationReason(e.getCancellationReason())
                .requestedById(e.getRequestedById())
                .requestedByName(e.getRequestedByName())
                .approvedById(e.getApprovedById())
                .approvedByName(e.getApprovedByName())
                .approvedAt(e.getApprovedAt())
                .appliedAt(e.getAppliedAt())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}
