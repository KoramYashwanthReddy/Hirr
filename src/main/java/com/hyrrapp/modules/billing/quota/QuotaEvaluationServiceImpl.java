package com.hyrrapp.modules.billing.quota;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.metering.UsageAggregationService;
import com.hyrrapp.modules.billing.metering.UsageMeteringService;
import com.hyrrapp.modules.billing.metering.UsageMetricEntity;
import com.hyrrapp.modules.billing.metering.UsageMetricRepository;
import com.hyrrapp.modules.billing.metering.dto.RecordUsageRequest;
import com.hyrrapp.modules.billing.quota.dto.*;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class QuotaEvaluationServiceImpl implements QuotaEvaluationService {

    private final QuotaPolicyRepository quotaPolicyRepository;
    private final QuotaReservationRepository quotaReservationRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final UsageMetricRepository usageMetricRepository;
    private final UsageAggregationService usageAggregationService;
    private final UsageMeteringService usageMeteringService;
    private final EntitlementEvaluationService entitlementEvaluationService;
    private final BillingOwnershipGuard billingOwnershipGuard;

    // Dual concurrency protection: JVM account-level synchronization barrier + DB row-level locking
    private final java.util.concurrent.ConcurrentHashMap<Long, Object> accountLocks = new java.util.concurrent.ConcurrentHashMap<>();

    @Override
    @Transactional(readOnly = true)
    public QuotaEvaluationResult evaluateQuota(QuotaEvaluationRequest request, Authentication auth) {
        if (request == null || request.getMetricKey() == null || request.getMetricKey().isBlank()) {
            return QuotaEvaluationResult.builder()
                    .decision(QuotaDecision.DENIED_INVALID_REQUEST)
                    .allowed(false)
                    .explanation("Metric key is mandatory for quota evaluation")
                    .build();
        }

        String normKey = request.getMetricKey().trim().toLowerCase();
        BigDecimal requestedQty = request.getRequestedQuantity() != null && request.getRequestedQuantity().compareTo(BigDecimal.ZERO) > 0
                ? request.getRequestedQuantity()
                : BigDecimal.ONE;

        // 1. Resolve & verify billing account
        Long billingAccountId = resolveAndVerifyBillingAccount(request.getBillingAccountId(), request.getCompanyId(), auth);
        if (billingAccountId == null) {
            return QuotaEvaluationResult.builder()
                    .decision(QuotaDecision.DENIED_ACCOUNT_NOT_AUTHORIZED)
                    .allowed(false)
                    .metricKey(normKey)
                    .explanation("Could not resolve an authorized billing account")
                    .build();
        }

        // 2. Resolve active subscription & lifecycle state
        Optional<SubscriptionEntity> subOpt = resolveActiveSubscription(billingAccountId);
        SubscriptionEntity sub = subOpt.orElse(null);

        if (sub != null) {
            SubscriptionStatus status = sub.getStatus();
            if (status == SubscriptionStatus.CANCELED || status == SubscriptionStatus.EXPIRED || status == SubscriptionStatus.PAST_DUE) {
                return QuotaEvaluationResult.builder()
                        .decision(QuotaDecision.DENIED_SUBSCRIPTION_INACTIVE)
                        .allowed(false)
                        .metricKey(normKey)
                        .explanation("Active subscription required. Current subscription status: " + status)
                        .build();
            }
        }

        // 3. Resolve Quota Policy (Precedence: Account Override -> Plan Policy -> Module 26 Limit -> Default Policy)
        QuotaPolicyEntity policy = resolveEffectivePolicy(billingAccountId, sub != null ? sub.getPlanId() : null, normKey, request.getCompanyId());

        // 4. Feature Entitlement Check (Module 26)
        String featureKey = request.getFeatureKey();
        if (featureKey == null || featureKey.isBlank()) {
            if (policy != null && policy.getFeatureKey() != null) {
                featureKey = policy.getFeatureKey();
            } else {
                featureKey = "FEATURE_" + normKey.toUpperCase();
            }
        }

        boolean entitled = entitlementEvaluationService.hasCapability(billingAccountId, featureKey);
        if (!entitled) {
            // Check if alternative plain entitlementKey is defined
            entitled = entitlementEvaluationService.hasCapability(billingAccountId, normKey.toUpperCase());
        }
        if (!entitled) {
            // If metric definition exists and has is_quota_limited false, allow
            Optional<UsageMetricEntity> metricEntityOpt = usageMetricRepository.findByMetricKey(normKey);
            if (metricEntityOpt.isPresent() && !Boolean.TRUE.equals(metricEntityOpt.get().getIsQuotaLimited())) {
                entitled = true;
            }
        }

        if (!entitled) {
            return QuotaEvaluationResult.builder()
                    .decision(QuotaDecision.DENIED_FEATURE_NOT_ENTITLED)
                    .allowed(false)
                    .metricKey(normKey)
                    .featureKey(featureKey)
                    .explanation("Feature '" + featureKey + "' is not entitled for account under active plan")
                    .build();
        }

        BigDecimal limit = policy != null ? policy.getLimitQuantity() : BigDecimal.valueOf(-1);
        boolean unlimited = policy != null && policy.isUnlimited();
        if (limit.compareTo(BigDecimal.valueOf(-1)) == 0) {
            unlimited = true;
        }

        // 5. Authoritative Usage & Active Reservations
        LocalDateTime now = LocalDateTime.now();
        BigDecimal currentUsage = usageAggregationService.getCurrentPeriodUsage(billingAccountId, normKey);
        BigDecimal activeReservations = quotaReservationRepository.sumActiveReservationsForAccountAndMetric(billingAccountId, normKey, now);
        BigDecimal totalConsumed = currentUsage.add(activeReservations);

        LocalDateTime periodStart = sub != null && sub.getStartDate() != null ? sub.getStartDate() : now.minusDays(30);
        LocalDateTime periodEnd = sub != null ? (sub.getRenewalDate() != null ? sub.getRenewalDate() : sub.getNextBillingDate()) : now.plusDays(1);

        // 6. Limit Evaluation
        if (unlimited) {
            return QuotaEvaluationResult.builder()
                    .decision(QuotaDecision.ALLOWED)
                    .allowed(true)
                    .metricKey(normKey)
                    .featureKey(featureKey)
                    .currentUsage(currentUsage)
                    .activeReservations(activeReservations)
                    .configuredLimit(limit)
                    .unlimited(true)
                    .remainingAllowance(BigDecimal.valueOf(999999))
                    .requestedQuantity(requestedQty)
                    .percentConsumed(0.0)
                    .nearLimitWarning(false)
                    .periodStart(periodStart)
                    .periodEnd(periodEnd)
                    .explanation("Unlimited quota configured for metric " + normKey)
                    .build();
        }

        BigDecimal remaining = limit.subtract(totalConsumed).max(BigDecimal.ZERO);
        double warningThreshold = policy != null && policy.getWarningThresholdPercent() != null
                ? policy.getWarningThresholdPercent().doubleValue()
                : 80.00;

        double percentConsumed = 0.0;
        if (limit.compareTo(BigDecimal.ZERO) > 0) {
            percentConsumed = totalConsumed.divide(limit, 4, RoundingMode.HALF_UP).doubleValue() * 100.0;
        } else if (limit.compareTo(BigDecimal.ZERO) == 0 && totalConsumed.compareTo(BigDecimal.ZERO) > 0) {
            percentConsumed = 100.0;
        }

        boolean nearLimit = percentConsumed >= warningThreshold && percentConsumed < 100.0;
        boolean quotaExceeded = totalConsumed.add(requestedQty).compareTo(limit) > 0;

        if (quotaExceeded) {
            return QuotaEvaluationResult.builder()
                    .decision(QuotaDecision.DENIED_QUOTA_EXCEEDED)
                    .allowed(false)
                    .metricKey(normKey)
                    .featureKey(featureKey)
                    .currentUsage(currentUsage)
                    .activeReservations(activeReservations)
                    .configuredLimit(limit)
                    .unlimited(false)
                    .remainingAllowance(remaining)
                    .requestedQuantity(requestedQty)
                    .percentConsumed(percentConsumed)
                    .nearLimitWarning(nearLimit)
                    .warningThresholdPercent(warningThreshold)
                    .periodStart(periodStart)
                    .periodEnd(periodEnd)
                    .explanation(String.format("Quota limit exceeded for '%s'. Limit: %s, Current: %s, Active Reservations: %s, Requested: %s",
                            normKey, limit, currentUsage, activeReservations, requestedQty))
                    .build();
        }

        // Check if reservation is mandatory
        if (policy != null && policy.getEnforcementMode() == QuotaEnforcementMode.RESERVATION && !request.isDryRun() && request.getReservationKey() == null) {
            return QuotaEvaluationResult.builder()
                    .decision(QuotaDecision.REQUIRES_RESERVATION)
                    .allowed(true)
                    .metricKey(normKey)
                    .featureKey(featureKey)
                    .currentUsage(currentUsage)
                    .activeReservations(activeReservations)
                    .configuredLimit(limit)
                    .unlimited(false)
                    .remainingAllowance(remaining)
                    .requestedQuantity(requestedQty)
                    .percentConsumed(percentConsumed)
                    .nearLimitWarning(nearLimit)
                    .warningThresholdPercent(warningThreshold)
                    .periodStart(periodStart)
                    .periodEnd(periodEnd)
                    .explanation("Operation requires pre-flight reservation before final execution")
                    .build();
        }

        return QuotaEvaluationResult.builder()
                .decision(QuotaDecision.ALLOWED)
                .allowed(true)
                .metricKey(normKey)
                .featureKey(featureKey)
                .currentUsage(currentUsage)
                .activeReservations(activeReservations)
                .configuredLimit(limit)
                .unlimited(false)
                .remainingAllowance(remaining)
                .requestedQuantity(requestedQty)
                .percentConsumed(percentConsumed)
                .nearLimitWarning(nearLimit)
                .warningThresholdPercent(warningThreshold)
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .explanation("Operation allowed within current quota limit")
                .build();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public QuotaReservationDto reserveQuota(QuotaReservationRequest request, Authentication auth) {
        if (request == null || request.getMetricKey() == null || request.getReservationKey() == null) {
            throw new IllegalArgumentException("Metric key and reservation key are required");
        }

        String normKey = request.getMetricKey().trim().toLowerCase();
        String resKey = request.getReservationKey().trim();
        BigDecimal requestedQty = request.getRequestedQuantity() != null && request.getRequestedQuantity().compareTo(BigDecimal.ZERO) > 0
                ? request.getRequestedQuantity()
                : BigDecimal.ONE;

        Long billingAccountId = resolveAndVerifyBillingAccount(request.getBillingAccountId(), request.getCompanyId(), auth);
        if (billingAccountId == null) {
            throw new TenantAccessViolationException("Unauthorized: unable to resolve billing account for reservation");
        }

        // Dual protection: Account lock for local concurrent threads + DB row lock for multi-instance distributed deployments
        Object accountLock = accountLocks.computeIfAbsent(billingAccountId, k -> new Object());
        synchronized (accountLock) {
            // PESSIMISTIC ROW LOCK on the billing account row guarantees atomic serialized reservation checks
            billingAccountRepository.findByIdForUpdate(billingAccountId)
                    .orElseThrow(() -> new ResourceNotFoundException("BillingAccount", "id", billingAccountId));

            // Idempotency check: check if reservation already exists
            Optional<QuotaReservationEntity> existingRes = quotaReservationRepository
                    .findByBillingAccountIdAndMetricKeyAndReservationKey(billingAccountId, normKey, resKey);

            if (existingRes.isPresent()) {
                QuotaReservationEntity res = existingRes.get();
                if (res.getStatus() == QuotaReservationStatus.RESERVED || res.getStatus() == QuotaReservationStatus.COMMITTED) {
                    log.info("Idempotent quota reservation replay for account: {}, key: {}", billingAccountId, resKey);
                    return toReservationDto(res);
                }
                throw new ReservationConflictException(resKey, "Reservation already exists in status " + res.getStatus());
            }

            // Authoritative capacity verification inside locked transaction
            LocalDateTime now = LocalDateTime.now();
            Optional<SubscriptionEntity> subOpt = resolveActiveSubscription(billingAccountId);
            QuotaPolicyEntity policy = resolveEffectivePolicy(billingAccountId, subOpt.map(SubscriptionEntity::getPlanId).orElse(null), normKey, request.getCompanyId());

            BigDecimal limit = policy != null ? policy.getLimitQuantity() : BigDecimal.valueOf(-1);
            boolean unlimited = policy != null && policy.isUnlimited();
            if (limit.compareTo(BigDecimal.valueOf(-1)) == 0) {
                unlimited = true;
            }

            if (!unlimited) {
                BigDecimal currentUsage = usageAggregationService.getCurrentPeriodUsage(billingAccountId, normKey);
                BigDecimal activeReservations = quotaReservationRepository.sumActiveReservationsForAccountAndMetric(billingAccountId, normKey, now);
                BigDecimal totalConsumed = currentUsage.add(activeReservations);

                if (totalConsumed.add(requestedQty).compareTo(limit) > 0) {
                    log.warn("Quota reservation rejected for account: {}, metric: {}. Limit: {}, Consumed: {}, Requested: {}",
                            billingAccountId, normKey, limit, totalConsumed, requestedQty);
                    throw new QuotaExceededException(normKey, totalConsumed, limit, requestedQty);
                }
            }

            long ttl = request.getTtlSeconds() != null && request.getTtlSeconds() > 0 ? request.getTtlSeconds() : 900L;
            QuotaReservationEntity newReservation = QuotaReservationEntity.builder()
                    .billingAccountId(billingAccountId)
                    .companyId(request.getCompanyId())
                    .userId(request.getUserId())
                    .metricKey(normKey)
                    .reservationKey(resKey)
                    .reservedQuantity(requestedQty)
                    .status(QuotaReservationStatus.RESERVED)
                    .expiresAt(now.plusSeconds(ttl))
                    .build();

            QuotaReservationEntity saved = quotaReservationRepository.save(newReservation);
            log.info("Reserved quota: id={}, account={}, metric={}, qty={}, key={}",
                    saved.getId(), billingAccountId, normKey, requestedQty, resKey);

            return toReservationDto(saved);
        }
    }

    @Override
    @Transactional
    public QuotaReservationDto commitReservation(String reservationKey, Long billingAccountId, String metricKey) {
        String normKey = metricKey.trim().toLowerCase();
        String resKey = reservationKey.trim();

        QuotaReservationEntity reservation = quotaReservationRepository
                .findByBillingAccountIdAndMetricKeyAndReservationKey(billingAccountId, normKey, resKey)
                .orElseThrow(() -> new ResourceNotFoundException("QuotaReservation", "key", resKey));

        if (reservation.getStatus() == QuotaReservationStatus.COMMITTED) {
            log.info("Idempotent commit replay for reservation key: {}", resKey);
            return toReservationDto(reservation);
        }

        if (reservation.getStatus() != QuotaReservationStatus.RESERVED) {
            throw new IllegalStateException("Cannot commit reservation in status: " + reservation.getStatus());
        }

        reservation.setStatus(QuotaReservationStatus.COMMITTED);
        reservation.setCommittedAt(LocalDateTime.now());
        quotaReservationRepository.save(reservation);

        // Record authoritative consumption through Module 28
        usageMeteringService.recordUsage(RecordUsageRequest.builder()
                .billingAccountId(billingAccountId)
                .companyId(reservation.getCompanyId())
                .userId(reservation.getUserId())
                .metricKey(normKey)
                .quantity(reservation.getReservedQuantity())
                .idempotencyKey(resKey)
                .sourceType("QUOTA_RESERVATION")
                .sourceEventId(String.valueOf(reservation.getId()))
                .build());

        log.info("Committed reservation id={} for account={}, metric={}", reservation.getId(), billingAccountId, normKey);
        return toReservationDto(reservation);
    }

    @Override
    @Transactional
    public QuotaReservationDto releaseReservation(String reservationKey, Long billingAccountId, String metricKey, String reason) {
        String normKey = metricKey.trim().toLowerCase();
        String resKey = reservationKey.trim();

        QuotaReservationEntity reservation = quotaReservationRepository
                .findByBillingAccountIdAndMetricKeyAndReservationKey(billingAccountId, normKey, resKey)
                .orElseThrow(() -> new ResourceNotFoundException("QuotaReservation", "key", resKey));

        if (reservation.getStatus() == QuotaReservationStatus.RELEASED) {
            return toReservationDto(reservation);
        }

        if (reservation.getStatus() == QuotaReservationStatus.COMMITTED) {
            throw new IllegalStateException("Cannot release already committed reservation: " + resKey);
        }

        reservation.setStatus(QuotaReservationStatus.RELEASED);
        reservation.setReleasedAt(LocalDateTime.now());
        reservation.setReleaseReason(reason != null ? reason : "Explicit operation release");
        quotaReservationRepository.save(reservation);

        log.info("Released quota reservation id={} for account={}, reason={}", reservation.getId(), billingAccountId, reason);
        return toReservationDto(reservation);
    }

    @Override
    @Transactional(readOnly = true)
    public AccountQuotaSummaryDto getAccountQuotaSummary(Long companyId, Authentication auth) {
        Long billingAccountId = resolveAndVerifyBillingAccount(null, companyId, auth);
        if (billingAccountId == null) {
            throw new TenantAccessViolationException("Unauthorized: cannot resolve billing account");
        }

        Optional<SubscriptionEntity> subOpt = resolveActiveSubscription(billingAccountId);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime periodStart = subOpt.map(SubscriptionEntity::getStartDate).orElse(now.minusDays(30));
        LocalDateTime periodEnd = subOpt.map(s -> s.getRenewalDate() != null ? s.getRenewalDate() : s.getNextBillingDate()).orElse(now.plusDays(1));

        List<UsageMetricEntity> metrics = usageMetricRepository.findByStatus(com.hyrrapp.modules.billing.metering.UsageMetricStatus.ACTIVE);
        List<QuotaStatusDto> statuses = new ArrayList<>();

        for (UsageMetricEntity metric : metrics) {
            statuses.add(buildQuotaStatus(billingAccountId, companyId, metric.getMetricKey(), subOpt.orElse(null), metric));
        }

        return AccountQuotaSummaryDto.builder()
                .billingAccountId(billingAccountId)
                .companyId(companyId)
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .quotas(statuses)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public QuotaStatusDto getMetricQuotaStatus(Long companyId, String metricKey, Authentication auth) {
        Long billingAccountId = resolveAndVerifyBillingAccount(null, companyId, auth);
        if (billingAccountId == null) {
            throw new TenantAccessViolationException("Unauthorized");
        }

        String normKey = metricKey.trim().toLowerCase();
        UsageMetricEntity metric = usageMetricRepository.findByMetricKey(normKey)
                .orElseThrow(() -> new ResourceNotFoundException("UsageMetric", "metricKey", normKey));

        Optional<SubscriptionEntity> subOpt = resolveActiveSubscription(billingAccountId);
        return buildQuotaStatus(billingAccountId, companyId, normKey, subOpt.orElse(null), metric);
    }

    @Override
    @Transactional(readOnly = true)
    public List<QuotaStatusDto> getNearLimitWarnings(Long companyId, Authentication auth) {
        AccountQuotaSummaryDto summary = getAccountQuotaSummary(companyId, auth);
        return summary.getQuotas().stream()
                .filter(q -> q.isNearLimitWarning() || q.isQuotaExceeded())
                .toList();
    }

    @Override
    @Transactional
    public QuotaPolicyDto upsertQuotaPolicy(CreateQuotaPolicyRequest request) {
        String normKey = request.getMetricKey().trim().toLowerCase();
        Optional<QuotaPolicyEntity> existing;

        if (request.getBillingAccountId() != null) {
            existing = quotaPolicyRepository.findAccountOverride(request.getBillingAccountId(), normKey);
        } else if (request.getPlanId() != null) {
            existing = quotaPolicyRepository.findPlanPolicy(request.getPlanId(), normKey);
        } else {
            existing = quotaPolicyRepository.findDefaultPolicy(normKey);
        }

        QuotaPolicyEntity policy = existing.orElseGet(QuotaPolicyEntity::new);
        policy.setMetricKey(normKey);
        policy.setFeatureKey(request.getFeatureKey() != null ? request.getFeatureKey() : "FEATURE_" + normKey.toUpperCase());
        policy.setPlanId(request.getPlanId());
        policy.setPlanCode(request.getPlanCode());
        policy.setBillingAccountId(request.getBillingAccountId());
        policy.setLimitType(request.getLimitType());
        policy.setLimitQuantity(request.getLimitQuantity());
        policy.setMeasurementUnit(request.getMeasurementUnit());
        policy.setBillingPeriod(request.getBillingPeriod() != null ? request.getBillingPeriod() : "MONTHLY");
        policy.setEnforcementMode(request.getEnforcementMode());
        policy.setWarningThresholdPercent(request.getWarningThresholdPercent());
        policy.setStatus(request.getStatus());
        policy.setEffectiveStart(request.getEffectiveStart());
        policy.setEffectiveEnd(request.getEffectiveEnd());

        QuotaPolicyEntity saved = quotaPolicyRepository.save(policy);
        log.info("Upserted quota policy: id={}, metric={}, limit={}", saved.getId(), saved.getMetricKey(), saved.getLimitQuantity());
        return toPolicyDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<QuotaPolicyDto> listQuotaPolicies(Pageable pageable) {
        return quotaPolicyRepository.findAll(pageable).map(this::toPolicyDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<QuotaReservationDto> listReservations(Long billingAccountId, Pageable pageable) {
        if (billingAccountId != null) {
            return quotaReservationRepository.findByBillingAccountIdOrderByCreatedAtDesc(billingAccountId, pageable)
                    .map(this::toReservationDto);
        }
        return quotaReservationRepository.findAllByOrderByCreatedAtDesc(pageable).map(this::toReservationDto);
    }

    @Override
    @Transactional
    public int cleanupExpiredReservations() {
        LocalDateTime now = LocalDateTime.now();
        List<QuotaReservationEntity> expired = quotaReservationRepository.findByStatusAndExpiresAtBefore(
                QuotaReservationStatus.RESERVED, now
        );

        for (QuotaReservationEntity res : expired) {
            res.setStatus(QuotaReservationStatus.EXPIRED);
            res.setReleaseReason("Expired by cleanup background job");
        }
        quotaReservationRepository.saveAll(expired);
        log.info("Expired {} stale quota reservations", expired.size());
        return expired.size();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getQuotaOperationalStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalPolicies", quotaPolicyRepository.count());
        stats.put("activeReservations", quotaReservationRepository.countByStatus(QuotaReservationStatus.RESERVED));
        stats.put("committedReservations", quotaReservationRepository.countByStatus(QuotaReservationStatus.COMMITTED));
        stats.put("releasedReservations", quotaReservationRepository.countByStatus(QuotaReservationStatus.RELEASED));
        stats.put("expiredReservations", quotaReservationRepository.countByStatus(QuotaReservationStatus.EXPIRED));
        return stats;
    }

    private QuotaStatusDto buildQuotaStatus(Long billingAccountId, Long companyId, String metricKey, SubscriptionEntity sub, UsageMetricEntity metric) {
        LocalDateTime now = LocalDateTime.now();
        QuotaPolicyEntity policy = resolveEffectivePolicy(billingAccountId, sub != null ? sub.getPlanId() : null, metricKey, companyId);

        BigDecimal limit = policy != null ? policy.getLimitQuantity() : BigDecimal.valueOf(-1);
        boolean unlimited = policy != null && policy.isUnlimited();
        if (limit.compareTo(BigDecimal.valueOf(-1)) == 0) {
            unlimited = true;
        }

        BigDecimal currentUsage = usageAggregationService.getCurrentPeriodUsage(billingAccountId, metricKey);
        BigDecimal activeReservations = quotaReservationRepository.sumActiveReservationsForAccountAndMetric(billingAccountId, metricKey, now);
        BigDecimal totalConsumed = currentUsage.add(activeReservations);
        BigDecimal remaining = unlimited ? BigDecimal.valueOf(999999) : limit.subtract(totalConsumed).max(BigDecimal.ZERO);

        double warningThreshold = policy != null && policy.getWarningThresholdPercent() != null
                ? policy.getWarningThresholdPercent().doubleValue()
                : 80.00;

        double percentConsumed = 0.0;
        if (!unlimited && limit.compareTo(BigDecimal.ZERO) > 0) {
            percentConsumed = totalConsumed.divide(limit, 4, RoundingMode.HALF_UP).doubleValue() * 100.0;
        } else if (!unlimited && limit.compareTo(BigDecimal.ZERO) == 0 && totalConsumed.compareTo(BigDecimal.ZERO) > 0) {
            percentConsumed = 100.0;
        }

        boolean nearLimit = !unlimited && percentConsumed >= warningThreshold && percentConsumed < 100.0;
        boolean quotaExceeded = !unlimited && totalConsumed.compareTo(limit) >= 0;

        return QuotaStatusDto.builder()
                .metricKey(metricKey)
                .displayName(metric != null ? metric.getDisplayName() : metricKey)
                .featureKey(policy != null ? policy.getFeatureKey() : "FEATURE_" + metricKey.toUpperCase())
                .currentUsage(currentUsage)
                .activeReservations(activeReservations)
                .totalConsumed(totalConsumed)
                .configuredLimit(limit)
                .remainingAllowance(remaining)
                .unlimited(unlimited)
                .quotaExceeded(quotaExceeded)
                .nearLimitWarning(nearLimit)
                .percentConsumed(percentConsumed)
                .enforcementMode(policy != null ? policy.getEnforcementMode().name() : QuotaEnforcementMode.HARD_BLOCK.name())
                .measurementUnit(metric != null ? metric.getMeasurementUnit() : (policy != null ? policy.getMeasurementUnit() : "units"))
                .build();
    }

    private QuotaPolicyEntity resolveEffectivePolicy(Long billingAccountId, Long planId, String metricKey, Long companyId) {
        // 1. Account-level override
        if (billingAccountId != null) {
            Optional<QuotaPolicyEntity> accountPolicy = quotaPolicyRepository.findAccountOverride(billingAccountId, metricKey);
            if (accountPolicy.isPresent()) {
                return accountPolicy.get();
            }
        }

        // 2. Plan-level policy
        if (planId != null) {
            Optional<QuotaPolicyEntity> planPolicy = quotaPolicyRepository.findPlanPolicy(planId, metricKey);
            if (planPolicy.isPresent()) {
                return planPolicy.get();
            }
        }

        // 3. Dynamic numeric limit from Module 26 Entitlement Engine
        if (billingAccountId != null) {
            long entitlementLimit = entitlementEvaluationService.getNumericLimit(billingAccountId, "limit." + metricKey);
            if (entitlementLimit == 0) {
                entitlementLimit = entitlementEvaluationService.getNumericLimit(billingAccountId, metricKey.toUpperCase());
            }
            if (entitlementLimit > 0) {
                return QuotaPolicyEntity.builder()
                        .metricKey(metricKey)
                        .featureKey("FEATURE_" + metricKey.toUpperCase())
                        .limitType(QuotaLimitType.COUNT)
                        .limitQuantity(BigDecimal.valueOf(entitlementLimit))
                        .measurementUnit("units")
                        .enforcementMode(QuotaEnforcementMode.HARD_BLOCK)
                        .warningThresholdPercent(BigDecimal.valueOf(80.00))
                        .status(QuotaPolicyStatus.ACTIVE)
                        .build();
            }
        }

        // 4. Default baseline policy
        return quotaPolicyRepository.findDefaultPolicy(metricKey).orElse(null);
    }

    private Long resolveAndVerifyBillingAccount(Long requestedAccountId, Long companyId, Authentication auth) {
        if (requestedAccountId != null) {
            if (auth != null) {
                billingOwnershipGuard.assertCanAccessBillingAccount(auth, requestedAccountId);
            }
            return requestedAccountId;
        }

        if (companyId != null) {
            if (auth != null) {
                billingOwnershipGuard.assertCompanyAccess(auth, companyId);
            }
            return billingAccountRepository.findByCompanyId(companyId)
                    .map(BillingAccountEntity::getId)
                    .orElse(null);
        }

        if (auth != null) {
            var user = billingOwnershipGuard.resolvePrincipal(auth);
            if (user != null && user.getId() != null) {
                return billingAccountRepository.findByUserId(user.getId())
                        .map(BillingAccountEntity::getId)
                        .orElse(null);
            }
        }

        return null;
    }

    private Optional<SubscriptionEntity> resolveActiveSubscription(Long billingAccountId) {
        Optional<SubscriptionEntity> activeSub = subscriptionRepository.findActiveByBillingAccountId(billingAccountId);
        if (activeSub.isPresent()) {
            return activeSub;
        }
        Optional<BillingAccountEntity> accountOpt = billingAccountRepository.findById(billingAccountId);
        if (accountOpt.isPresent()) {
            BillingAccountEntity account = accountOpt.get();
            if (account.getCompanyId() != null) {
                return subscriptionRepository.findByCompanyIdAndStatus(account.getCompanyId(), SubscriptionStatus.ACTIVE);
            }
            if (account.getUserId() != null) {
                return subscriptionRepository.findByUserIdAndStatus(account.getUserId(), SubscriptionStatus.ACTIVE);
            }
        }
        return Optional.empty();
    }

    private QuotaReservationDto toReservationDto(QuotaReservationEntity entity) {
        return QuotaReservationDto.builder()
                .id(entity.getId())
                .billingAccountId(entity.getBillingAccountId())
                .companyId(entity.getCompanyId())
                .userId(entity.getUserId())
                .metricKey(entity.getMetricKey())
                .reservationKey(entity.getReservationKey())
                .reservedQuantity(entity.getReservedQuantity())
                .status(entity.getStatus())
                .expiresAt(entity.getExpiresAt())
                .createdAt(entity.getCreatedAt())
                .committedAt(entity.getCommittedAt())
                .releasedAt(entity.getReleasedAt())
                .releaseReason(entity.getReleaseReason())
                .build();
    }

    private QuotaPolicyDto toPolicyDto(QuotaPolicyEntity entity) {
        return QuotaPolicyDto.builder()
                .id(entity.getId())
                .metricKey(entity.getMetricKey())
                .featureKey(entity.getFeatureKey())
                .planId(entity.getPlanId())
                .planCode(entity.getPlanCode())
                .billingAccountId(entity.getBillingAccountId())
                .limitType(entity.getLimitType())
                .limitQuantity(entity.getLimitQuantity())
                .unlimited(entity.isUnlimited())
                .measurementUnit(entity.getMeasurementUnit())
                .billingPeriod(entity.getBillingPeriod())
                .enforcementMode(entity.getEnforcementMode())
                .warningThresholdPercent(entity.getWarningThresholdPercent())
                .status(entity.getStatus())
                .effectiveStart(entity.getEffectiveStart())
                .effectiveEnd(entity.getEffectiveEnd())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
