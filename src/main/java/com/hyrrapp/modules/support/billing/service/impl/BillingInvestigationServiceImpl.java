package com.hyrrapp.modules.support.billing.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.entitlement.EntitlementStatus;
import com.hyrrapp.modules.billing.entitlement.SubscriptionEntitlementEntity;
import com.hyrrapp.modules.billing.entitlement.SubscriptionEntitlementRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.support.billing.dto.BillingInvestigationResponse;
import com.hyrrapp.modules.support.billing.dto.CreateBillingInvestigationRequest;
import com.hyrrapp.modules.support.billing.dto.SubscriptionDiagnosticSummaryDto;
import com.hyrrapp.modules.support.billing.entity.SupportBillingCaseEntity;
import com.hyrrapp.modules.support.billing.entity.SupportBillingCaseEventEntity;
import com.hyrrapp.modules.support.billing.entity.SupportBillingInvestigationEntity;
import com.hyrrapp.modules.support.billing.repository.SupportBillingCaseEventRepository;
import com.hyrrapp.modules.support.billing.repository.SupportBillingCaseRepository;
import com.hyrrapp.modules.support.billing.repository.SupportBillingInvestigationRepository;
import com.hyrrapp.modules.support.billing.sanitizer.BillingSecretSanitizer;
import com.hyrrapp.modules.support.billing.service.BillingInvestigationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class BillingInvestigationServiceImpl implements BillingInvestigationService {

    private final SupportBillingInvestigationRepository investigationRepository;
    private final SupportBillingCaseRepository caseRepository;
    private final SupportBillingCaseEventRepository eventRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final SubscriptionEntitlementRepository entitlementRepository;
    private final BillingSecretSanitizer sanitizer;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public BillingInvestigationResponse recordInvestigation(Long caseId, CreateBillingInvestigationRequest request, UserPrincipal principal) {
        checkAuditorMutation(principal);

        SupportBillingCaseEntity caseEntity = caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Billing case not found with id: " + caseId));

        int currentYear = Year.now().getValue();
        long count = investigationRepository.count() + 1;
        String invRef = String.format("BINV-%d-%04d", currentYear, count);

        String sanitizedFindings = sanitizer.sanitize(request.getDiagnosticFindings());
        String sanitizedDetails = sanitizer.sanitize(request.getDiscrepancyDetails());
        String sanitizedSummary = sanitizer.sanitize(request.getActionResultSummary());

        SupportBillingInvestigationEntity entity = SupportBillingInvestigationEntity.builder()
                .investigationReference(invRef)
                .caseId(caseId)
                .investigationType(request.getInvestigationType().toUpperCase())
                .diagnosticFindings(sanitizedFindings)
                .discrepancyDetails(sanitizedDetails)
                .recommendedAction(request.getRecommendedAction())
                .correctiveActionExecuted(Boolean.TRUE.equals(request.getCorrectiveActionExecuted()))
                .actionResultSummary(sanitizedSummary)
                .investigatorId(principal != null ? String.valueOf(principal.getId()) : "SYSTEM")
                .investigatorName(principal != null ? principal.getUsername() : "System")
                .build();

        SupportBillingInvestigationEntity saved = investigationRepository.save(entity);

        // Update case status to INVESTIGATING if OPEN or ASSIGNED
        if ("OPEN".equals(caseEntity.getStatus()) || "ASSIGNED".equals(caseEntity.getStatus())) {
            caseEntity.setStatus("INVESTIGATING");
            caseEntity.setLastActivityAt(LocalDateTime.now());
            caseRepository.save(caseEntity);
        }

        recordEvent(caseId, "INVESTIGATION_LOGGED", "Diagnostic investigation recorded: " + saved.getInvestigationType(),
                principal, Map.of("reference", invRef, "type", saved.getInvestigationType()));

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BillingInvestigationResponse> getInvestigationsByCase(Long caseId) {
        return investigationRepository.findByCaseIdOrderByCreatedAtDesc(caseId).stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public SubscriptionDiagnosticSummaryDto diagnoseSubscription(Long subscriptionId) {
        SubscriptionEntity sub = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found with id: " + subscriptionId));

        Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(sub.getPlanId());
        String planName = planOpt.map(SubscriptionPlanEntity::getName).orElse("Unknown Plan");
        String planCode = planOpt.map(SubscriptionPlanEntity::getCode).orElse("PLAN-" + sub.getPlanId());

        List<SubscriptionEntitlementEntity> entitlements = entitlementRepository.findBySubscriptionId(subscriptionId);
        List<String> effectiveList = entitlements.stream()
                .filter(e -> e.getStatus() == EntitlementStatus.ACTIVE)
                .map(SubscriptionEntitlementEntity::getFeatureCode)
                .toList();

        List<String> observations = new ArrayList<>();
        boolean mismatch = false;
        String mismatchReason = null;

        // Rule 1: Active status with 0 active entitlements
        if (sub.getStatus() == SubscriptionStatus.ACTIVE && effectiveList.isEmpty()) {
            mismatch = true;
            mismatchReason = "Active subscription has zero active entitlements provisioned.";
            observations.add("FLAG: Active subscription has zero active entitlements.");
        }

        // Rule 2: Canceled status with future renewal date
        if (sub.getStatus() == SubscriptionStatus.CANCELED && sub.getRenewalDate() != null && sub.getRenewalDate().isAfter(LocalDateTime.now())) {
            observations.add("INFO: Subscription canceled but grace period active until " + sub.getRenewalDate());
        }

        // Rule 3: Past due or suspended status
        if (sub.getStatus() == SubscriptionStatus.PAST_DUE || sub.getStatus() == SubscriptionStatus.SUSPENDED || sub.getStatus() == SubscriptionStatus.INCOMPLETE) {
            observations.add("WARN: Subscription is in payment collection / past-due state.");
        }

        if (observations.isEmpty()) {
            observations.add("OK: Subscription state is consistent with plan entitlements and billing anchor.");
        }

        return SubscriptionDiagnosticSummaryDto.builder()
                .subscriptionId(sub.getId())
                .status(sub.getStatus() != null ? sub.getStatus().name() : "UNKNOWN")
                .planId(sub.getPlanId())
                .planName(planName)
                .planCode(planCode)
                .userId(sub.getUserId())
                .companyId(sub.getCompanyId())
                .billingAccountId(sub.getBillingAccountId())
                .billingInterval(sub.getBillingInterval() != null ? sub.getBillingInterval().name() : "MONTHLY")
                .startDate(sub.getStartDate())
                .currentPeriodStart(sub.getEffectiveCurrentPeriodStart())
                .currentPeriodEnd(sub.getEffectiveCurrentPeriodEnd())
                .renewalDate(sub.getRenewalDate())
                .canceledAt(sub.getCanceledAt())
                .autoRenew(Boolean.TRUE.equals(sub.getAutoRenew()))
                .hasEntitlementMismatch(mismatch)
                .mismatchReason(mismatchReason)
                .effectiveEntitlements(effectiveList)
                .diagnosticObservations(observations)
                .build();
    }

    private void checkAuditorMutation(UserPrincipal principal) {
        if (principal != null && principal.getAuthorities() != null) {
            boolean hasAuditor = principal.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_SUPPORT_AUDITOR") ||
                                   a.getAuthority().equals("ROLE_SUPPORT_QUALITY_AUDITOR"));
            boolean hasPrivileged = principal.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_SUPPORT_ADMIN") ||
                                   a.getAuthority().equals("ROLE_ADMIN") ||
                                   a.getAuthority().equals("ROLE_SUPER_ADMIN") ||
                                   a.getAuthority().equals("ROLE_SUPPORT_MANAGER"));
            if (hasAuditor && !hasPrivileged) {
                log.warn("Auditor Zero-Mutation Guard: Auditor attempted mutation in BillingInvestigationService");
                throw new AccessDeniedException("Auditor Zero-Mutation Guard: Read-only access enforced for auditor roles");
            }
        }
    }

    private void recordEvent(Long caseId, String eventType, String description, UserPrincipal principal, Map<String, Object> meta) {
        String metaJson = null;
        if (meta != null) {
            try {
                metaJson = objectMapper.writeValueAsString(meta);
            } catch (Exception ignored) {}
        }

        SupportBillingCaseEventEntity event = SupportBillingCaseEventEntity.builder()
                .caseId(caseId)
                .eventType(eventType)
                .description(description)
                .actorId(principal != null ? String.valueOf(principal.getId()) : "SYSTEM")
                .actorName(principal != null ? principal.getUsername() : "System")
                .metadataJson(metaJson)
                .build();

        eventRepository.save(event);
    }

    private BillingInvestigationResponse mapToResponse(SupportBillingInvestigationEntity entity) {
        return BillingInvestigationResponse.builder()
                .id(entity.getId())
                .investigationReference(entity.getInvestigationReference())
                .caseId(entity.getCaseId())
                .investigationType(entity.getInvestigationType())
                .diagnosticFindings(entity.getDiagnosticFindings())
                .discrepancyDetails(entity.getDiscrepancyDetails())
                .recommendedAction(entity.getRecommendedAction())
                .correctiveActionExecuted(entity.getCorrectiveActionExecuted())
                .actionResultSummary(entity.getActionResultSummary())
                .investigatorId(entity.getInvestigatorId())
                .investigatorName(entity.getInvestigatorName())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
