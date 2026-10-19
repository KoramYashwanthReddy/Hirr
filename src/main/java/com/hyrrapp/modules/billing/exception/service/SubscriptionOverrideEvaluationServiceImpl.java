package com.hyrrapp.modules.billing.exception.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.exception.domain.SubscriptionExceptionType;
import com.hyrrapp.modules.billing.exception.dto.EffectiveSubscriptionAccessDto;
import com.hyrrapp.modules.billing.exception.dto.SubscriptionExceptionDto;
import com.hyrrapp.modules.billing.exception.entity.SubscriptionExceptionEntity;
import com.hyrrapp.modules.billing.exception.repository.SubscriptionExceptionRepository;
import com.hyrrapp.modules.billing.permission.BillingPermission;
import com.hyrrapp.modules.billing.permission.BillingPermissionService;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.seat.repository.CompanySeatPolicyRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SubscriptionOverrideEvaluationServiceImpl implements SubscriptionOverrideEvaluationService {

    private final SubscriptionExceptionRepository exceptionRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final CompanySeatPolicyRepository seatPolicyRepository;
    private final BillingOwnershipGuard billingOwnershipGuard;
    private final BillingPermissionService permissionService;

    @Override
    @Transactional(readOnly = true)
    public EffectiveSubscriptionAccessDto getEffectiveAccess(Long companyId, Long subscriptionId, Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        boolean isPlatformAdmin = billingOwnershipGuard.isPlatformAdmin(actor);

        if (!isPlatformAdmin) {
            billingOwnershipGuard.assertCompanyAccess(auth, companyId);
            permissionService.assertPermission(companyId, actor.getId(), BillingPermission.EXCEPTION_VIEW);
        }

        LocalDateTime now = LocalDateTime.now();
        List<SubscriptionExceptionEntity> activeExceptions = exceptionRepository.findActiveEffectiveExceptions(companyId, now);

        SubscriptionEntity subscription = null;
        if (subscriptionId != null) {
            subscription = subscriptionRepository.findById(subscriptionId).orElse(null);
        } else {
            // Find first active or primary subscription for company
            subscription = subscriptionRepository.findByCompanyId(companyId).stream().findFirst().orElse(null);
        }

        String standardStatus = (subscription != null) ? subscription.getStatus().name() : "NONE";
        String effectiveStatus = standardStatus;
        LocalDateTime standardGracePeriodEnd = (subscription != null) ? subscription.getGracePeriodEndDate() : null;
        LocalDateTime effectiveGracePeriodEnd = standardGracePeriodEnd;

        Integer standardSeats = seatPolicyRepository.findByCompanyId(companyId)
                .map(p -> p.getCustomSeatLimit() != null ? p.getCustomSeatLimit() : 5)
                .orElse(5);
        Integer effectiveSeats = standardSeats;

        boolean suspensionExempt = false;
        boolean accessGranted = (subscription != null && "ACTIVE".equalsIgnoreCase(subscription.getStatus().name()));
        List<String> explanations = new ArrayList<>();

        for (SubscriptionExceptionEntity ex : activeExceptions) {
            if (ex.getExceptionType() == SubscriptionExceptionType.ACCESS_EXTENSION) {
                accessGranted = true;
                effectiveStatus = "ACCESS_EXTENDED";
                explanations.add("Access extension granted via " + ex.getExceptionNumber() + " until " + ex.getEffectiveTo());
            } else if (ex.getExceptionType() == SubscriptionExceptionType.GRACE_PERIOD_EXTENSION) {
                accessGranted = true;
                effectiveStatus = "GRACE_PERIOD_EXTENDED";
                LocalDateTime targetDate = ex.getRequestedDateValue() != null ? ex.getRequestedDateValue() : ex.getEffectiveTo();
                if (targetDate != null && (effectiveGracePeriodEnd == null || targetDate.isAfter(effectiveGracePeriodEnd))) {
                    effectiveGracePeriodEnd = targetDate;
                }
                explanations.add("Grace period extended via " + ex.getExceptionNumber() + " until " + effectiveGracePeriodEnd);
            } else if (ex.getExceptionType() == SubscriptionExceptionType.SUSPENSION_EXEMPTION) {
                suspensionExempt = true;
                explanations.add("Suspension exemption active via " + ex.getExceptionNumber());
            } else if (ex.getExceptionType() == SubscriptionExceptionType.SEAT_LIMIT_EXCEPTION) {
                if (ex.getRequestedSeatLimit() != null && ex.getRequestedSeatLimit() > effectiveSeats) {
                    effectiveSeats = ex.getRequestedSeatLimit();
                    explanations.add("Seat limit overridden to " + effectiveSeats + " via " + ex.getExceptionNumber());
                }
            }
        }

        List<SubscriptionExceptionDto> dtoList = activeExceptions.stream()
                .map(e -> SubscriptionExceptionDto.builder()
                        .id(e.getId())
                        .exceptionNumber(e.getExceptionNumber())
                        .companyId(e.getCompanyId())
                        .category(e.getCategory())
                        .exceptionType(e.getExceptionType())
                        .status(e.getStatus())
                        .title(e.getTitle())
                        .justification(e.getJustification())
                        .effectiveFrom(e.getEffectiveFrom())
                        .effectiveTo(e.getEffectiveTo())
                        .currentlyEffective(true)
                        .targetFeatureCode(e.getTargetFeatureCode())
                        .targetMetricKey(e.getTargetMetricKey())
                        .requestedSeatLimit(e.getRequestedSeatLimit())
                        .requestedQuotaLimit(e.getRequestedQuotaLimit())
                        .requestedDateValue(e.getRequestedDateValue())
                        .build())
                .collect(Collectors.toList());

        String explanationSummary = explanations.isEmpty()
                ? "Standard subscription terms apply."
                : String.join("; ", explanations);

        return EffectiveSubscriptionAccessDto.builder()
                .companyId(companyId)
                .subscriptionId(subscription != null ? subscription.getId() : subscriptionId)
                .standardStatus(standardStatus)
                .effectiveStatus(effectiveStatus)
                .standardGracePeriodEndDate(standardGracePeriodEnd)
                .effectiveGracePeriodEndDate(effectiveGracePeriodEnd)
                .standardSeatLimit(standardSeats)
                .effectiveSeatLimit(effectiveSeats)
                .suspensionExempt(suspensionExempt)
                .accessGranted(accessGranted)
                .activeExceptionCount(activeExceptions.size())
                .activeExceptions(dtoList)
                .explanation(explanationSummary)
                .financialIntegrityProtected(true)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isFeatureGrantedByException(Long companyId, String featureCode) {
        LocalDateTime now = LocalDateTime.now();
        List<SubscriptionExceptionEntity> grants = exceptionRepository.findActiveFeatureGrants(companyId, featureCode, now);
        return !grants.isEmpty();
    }

    @Override
    @Transactional(readOnly = true)
    public Integer getEffectiveSeatLimit(Long companyId, Integer standardSeatLimit) {
        LocalDateTime now = LocalDateTime.now();
        List<SubscriptionExceptionEntity> seatExceptions = exceptionRepository.findActiveEffectiveByType(
                companyId, SubscriptionExceptionType.SEAT_LIMIT_EXCEPTION, now);

        Integer effective = (standardSeatLimit != null) ? standardSeatLimit : 0;
        for (SubscriptionExceptionEntity ex : seatExceptions) {
            if (ex.getRequestedSeatLimit() != null && ex.getRequestedSeatLimit() > effective) {
                effective = ex.getRequestedSeatLimit();
            }
        }
        return effective;
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal getEffectiveQuotaLimit(Long companyId, String metricKey, BigDecimal standardQuotaLimit) {
        LocalDateTime now = LocalDateTime.now();
        List<SubscriptionExceptionEntity> quotaExceptions = exceptionRepository.findActiveQuotaExceptions(
                companyId, metricKey, now);

        BigDecimal effective = (standardQuotaLimit != null) ? standardQuotaLimit : BigDecimal.ZERO;
        for (SubscriptionExceptionEntity ex : quotaExceptions) {
            if (ex.getRequestedQuotaLimit() != null && ex.getRequestedQuotaLimit().compareTo(effective) > 0) {
                effective = ex.getRequestedQuotaLimit();
            }
        }
        return effective;
    }

    @Override
    @Transactional(readOnly = true)
    public LocalDateTime getEffectiveGracePeriodEndDate(Long companyId, Long subscriptionId, LocalDateTime standardGracePeriodEndDate) {
        LocalDateTime now = LocalDateTime.now();
        List<SubscriptionExceptionEntity> list = exceptionRepository.findActiveEffectiveByType(
                companyId, SubscriptionExceptionType.GRACE_PERIOD_EXTENSION, now);

        LocalDateTime effective = standardGracePeriodEndDate;
        for (SubscriptionExceptionEntity ex : list) {
            LocalDateTime date = ex.getRequestedDateValue() != null ? ex.getRequestedDateValue() : ex.getEffectiveTo();
            if (date != null && (effective == null || date.isAfter(effective))) {
                effective = date;
            }
        }
        return effective;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isSuspensionExempt(Long companyId, Long subscriptionId) {
        LocalDateTime now = LocalDateTime.now();
        List<SubscriptionExceptionEntity> exemptions = exceptionRepository.findActiveEffectiveByType(
                companyId, SubscriptionExceptionType.SUSPENSION_EXEMPTION, now);
        return !exemptions.isEmpty();
    }
}
