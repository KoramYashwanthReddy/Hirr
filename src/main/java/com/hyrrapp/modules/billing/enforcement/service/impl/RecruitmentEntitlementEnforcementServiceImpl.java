package com.hyrrapp.modules.billing.enforcement.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.billing.dto.contract.FeatureEntitlementDetailDto;
import com.hyrrapp.modules.billing.dto.contract.RecruitmentEntitlementEvaluationContractDto;
import com.hyrrapp.modules.billing.enforcement.dto.*;
import com.hyrrapp.modules.billing.enforcement.entity.*;
import com.hyrrapp.modules.billing.enforcement.exception.IdempotencyConflictException;
import com.hyrrapp.modules.billing.enforcement.exception.RecruitmentEntitlementDeniedException;
import com.hyrrapp.modules.billing.enforcement.exception.RecruitmentQuotaExceededException;
import com.hyrrapp.modules.billing.enforcement.repository.*;
import com.hyrrapp.modules.billing.enforcement.service.RecruitmentEntitlementEnforcementService;
import com.hyrrapp.modules.billing.service.RecruitmentEntitlementEvaluationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecruitmentEntitlementEnforcementServiceImpl implements RecruitmentEntitlementEnforcementService {

    private final RecruitmentEntitlementEvaluationService entitlementEvaluationService;
    private final RecruitmentUsagePeriodRepository usagePeriodRepository;
    private final RecruitmentQuotaReservationRepository quotaReservationRepository;
    private final RecruitmentUsageLedgerRepository usageLedgerRepository;
    private final RecruitmentIdempotencyRecordRepository idempotencyRecordRepository;
    private final RecruitmentEnforcementAuditRepository auditRepository;
    private final ObjectMapper objectMapper;

    @Autowired(required = false)
    private StringRedisTemplate redisTemplate;

    private static final String REDIS_COUNTER_PREFIX = "recruitment:quota:counter:";
    private static final Duration DEFAULT_CACHE_TTL = Duration.ofMinutes(15);
    private static final long DEFAULT_RESERVATION_TTL_SECONDS = 900L;
    private static final long MAX_RESERVATION_TTL_SECONDS = 3600L;

    @jakarta.annotation.PostConstruct
    public void init() {
        if (objectMapper != null) {
            objectMapper.findAndRegisterModules();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public EnforcementDecisionDto checkEntitlement(Long companyId, String featureKey, Long requestedUnits, String correlationId) {
        if (companyId == null) {
            throw new IllegalArgumentException("Company ID must not be null");
        }
        if (featureKey == null || featureKey.isBlank()) {
            throw new IllegalArgumentException("Feature key must not be blank");
        }
        long units = (requestedUnits != null && requestedUnits > 0) ? requestedUnits : 1L;
        String corrId = (correlationId != null && !correlationId.isBlank()) ? correlationId : UUID.randomUUID().toString();

        // 1. Evaluate feature catalog contract from canonical entitlement evaluation service
        RecruitmentEntitlementEvaluationContractDto evaluation = entitlementEvaluationService.evaluateCompanyEntitlements(companyId);

        if (evaluation == null) {
            recordAudit(companyId, featureKey, "DENIED", "SUBSCRIPTION_INACTIVE", units, 0L, corrId);
            return EnforcementDecisionDto.builder()
                    .allowed(false)
                    .tenantId(companyId)
                    .featureKey(featureKey)
                    .reasonCode("SUBSCRIPTION_INACTIVE")
                    .reasonMessage("Active recruitment subscription required to access this feature")
                    .unitsRequested(units)
                    .unitsRemaining(0L)
                    .correlationId(corrId)
                    .build();
        }

        FeatureEntitlementDetailDto featureDetail = evaluation.getEntitlements() != null
                ? evaluation.getEntitlements().get(featureKey)
                : null;

        // Baseline capabilities (e.g. APPLICATION_PIPELINE) are included in all tiers including FREE
        if (featureDetail == null || !featureDetail.isEnabled()) {
            boolean isPaidSubInactive = !evaluation.isEntitled() &&
                    ("EXPIRED".equalsIgnoreCase(evaluation.getSubscriptionStatus())
                            || "CANCELED".equalsIgnoreCase(evaluation.getSubscriptionStatus())
                            || "PAST_DUE".equalsIgnoreCase(evaluation.getSubscriptionStatus()));
            String reasonCode = isPaidSubInactive ? "SUBSCRIPTION_INACTIVE" : "FEATURE_NOT_ENTITLED";
            String reasonMessage = isPaidSubInactive
                    ? "Active recruitment subscription required to access this feature (status: " + evaluation.getSubscriptionStatus() + ")"
                    : "Feature '" + featureKey + "' is not included in current company plan (" + evaluation.getPlanId() + ")";

            recordAudit(companyId, featureKey, "DENIED", reasonCode, units, 0L, corrId);
            return EnforcementDecisionDto.builder()
                    .allowed(false)
                    .tenantId(companyId)
                    .featureKey(featureKey)
                    .reasonCode(reasonCode)
                    .reasonMessage(reasonMessage)
                    .unitsRequested(units)
                    .unitsRemaining(0L)
                    .correlationId(corrId)
                    .build();
        }

        // 2. Check quota if metered or numeric limit feature
        boolean isQuotaTracked = ("METERED".equalsIgnoreCase(featureDetail.getType()) || "NUMERIC_LIMIT".equalsIgnoreCase(featureDetail.getType()))
                && !Boolean.TRUE.equals(featureDetail.getIsUnlimited());
        if (isQuotaTracked) {
            Instant now = Instant.now();
            RecruitmentUsagePeriodEntity period = getOrCreateActivePeriod(companyId, featureKey, featureDetail, now);

            long remaining = period.getRemainingUnits();
            boolean hasCapacity = period.canReserve(units);

            if (!hasCapacity) {
                recordAudit(companyId, featureKey, "DENIED", "QUOTA_EXCEEDED", units, remaining, corrId);
                return EnforcementDecisionDto.builder()
                        .allowed(false)
                        .tenantId(companyId)
                        .featureKey(featureKey)
                        .reasonCode("QUOTA_EXCEEDED")
                        .reasonMessage("Recruitment usage quota exceeded for current billing cycle")
                        .unitsRequested(units)
                        .unitsRemaining(remaining)
                        .resetAt(period.getPeriodEnd())
                        .correlationId(corrId)
                        .build();
            }

            recordAudit(companyId, featureKey, "ALLOWED", "PERMITTED", units, remaining, corrId);
            return EnforcementDecisionDto.builder()
                    .allowed(true)
                    .tenantId(companyId)
                    .featureKey(featureKey)
                    .reasonCode("PERMITTED")
                    .reasonMessage("Access permitted with metered quota")
                    .unitsRequested(units)
                    .unitsRemaining(remaining)
                    .resetAt(period.getPeriodEnd())
                    .correlationId(corrId)
                    .build();
        }

        // Boolean or unlimited feature
        recordAudit(companyId, featureKey, "ALLOWED", "PERMITTED", units, null, corrId);
        return EnforcementDecisionDto.builder()
                .allowed(true)
                .tenantId(companyId)
                .featureKey(featureKey)
                .reasonCode("PERMITTED")
                .reasonMessage("Access permitted")
                .unitsRequested(units)
                .unitsRemaining(null)
                .correlationId(corrId)
                .build();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public QuotaReservationResult reserveQuota(QuotaReservationRequest request) {
        if (request == null || request.getCompanyId() == null || request.getCompanyId() <= 0
                || request.getFeatureKey() == null || request.getFeatureKey().isBlank()
                || request.getQuantity() == null || request.getQuantity() <= 0
                || request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new IllegalArgumentException("A valid company, feature, positive quantity, and idempotency key are required");
        }
        Long companyId = request.getCompanyId();
        String featureKey = request.getFeatureKey();
        long quantity = request.getQuantity();
        String idempotencyKey = request.getIdempotencyKey();
        long requestedTtl = request.getTtlSeconds() != null ? request.getTtlSeconds() : DEFAULT_RESERVATION_TTL_SECONDS;
        if (requestedTtl <= 0) {
            throw new IllegalArgumentException("Quota reservation TTL must be positive");
        }
        long ttlSeconds = Math.min(requestedTtl, MAX_RESERVATION_TTL_SECONDS);

        String requestHash = computeHash(companyId + ":" + featureKey + ":" + quantity);

        // 1. Idempotency Check
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<RecruitmentIdempotencyRecordEntity> existingRecord =
                    idempotencyRecordRepository.findByCompanyIdAndIdempotencyKeyAndOperation(companyId, idempotencyKey, "RESERVE");
            if (existingRecord.isPresent()) {
                RecruitmentIdempotencyRecordEntity record = existingRecord.get();
                if (!requestHash.equals(record.getRequestHash())) {
                    throw new IdempotencyConflictException(idempotencyKey, "RESERVE",
                            "Idempotency key was previously used with different parameters");
                }
                try {
                    return objectMapper.readValue(record.getResponseBody(), QuotaReservationResult.class);
                } catch (Exception e) {
                    log.error("Failed to deserialize idempotent reservation response for key {}", idempotencyKey, e);
                }
            }
        }

        // 2. Validate Entitlement from canonical evaluation service
        RecruitmentEntitlementEvaluationContractDto evaluation = entitlementEvaluationService.evaluateCompanyEntitlements(companyId);
        FeatureEntitlementDetailDto detail = evaluation != null && evaluation.getEntitlements() != null
                ? evaluation.getEntitlements().get(featureKey)
                : null;

        if (detail == null || !detail.isEnabled()) {
            boolean isPaidSubInactive = evaluation != null && !evaluation.isEntitled() &&
                    ("EXPIRED".equalsIgnoreCase(evaluation.getSubscriptionStatus())
                            || "CANCELED".equalsIgnoreCase(evaluation.getSubscriptionStatus())
                            || "PAST_DUE".equalsIgnoreCase(evaluation.getSubscriptionStatus()));
            String reasonCode = isPaidSubInactive ? "SUBSCRIPTION_INACTIVE" : "FEATURE_NOT_ENTITLED";
            String reasonMsg = isPaidSubInactive
                    ? "Active recruitment subscription required to reserve quota (status: " + evaluation.getSubscriptionStatus() + ")"
                    : "Feature '" + featureKey + "' is not included in current plan (" + (evaluation != null ? evaluation.getPlanId() : "FREE") + ")";
            throw new RecruitmentEntitlementDeniedException(companyId, featureKey, reasonCode, reasonMsg);
        }

        Instant now = Instant.now();

        // 3. Concurrency-Safe Pessimistic Write Lock on Current Period
        RecruitmentUsagePeriodEntity period = getOrCreateActivePeriodForUpdate(companyId, featureKey, detail, now);

        if (!period.canReserve(quantity)) {
            recordAudit(companyId, featureKey, "DENIED", "QUOTA_EXCEEDED", quantity, period.getRemainingUnits(), UUID.randomUUID().toString());
            throw new RecruitmentQuotaExceededException(
                    companyId,
                    featureKey,
                    period.getQuotaLimit(),
                    period.getRemainingUnits(),
                    quantity,
                    "Quota limit exceeded. Requested: " + quantity + ", Remaining: " + period.getRemainingUnits()
            );
        }

        // 4. Reserve Capacity
        period.setActiveReservedUsage(period.getActiveReservedUsage() + quantity);
        usagePeriodRepository.save(period);

        String reservationId = UUID.randomUUID().toString();
        Instant expiresAt = now.plus(ttlSeconds, ChronoUnit.SECONDS);

        RecruitmentQuotaReservationEntity reservation = RecruitmentQuotaReservationEntity.builder()
                .reservationId(reservationId)
                .companyId(companyId)
                .featureKey(featureKey)
                .idempotencyKey(idempotencyKey)
                .quantity(quantity)
                .status(RecruitmentReservationStatus.RESERVED)
                .periodId(period.getId())
                .expiresAt(expiresAt)
                .metadataJson(request.getMetadataJson())
                .build();
        quotaReservationRepository.save(reservation);

        // 5. Update Redis fast-path counters if available
        syncRedisCounters(companyId, featureKey, period);

        QuotaReservationResult result = QuotaReservationResult.builder()
                .reservationId(reservationId)
                .companyId(companyId)
                .featureKey(featureKey)
                .status(RecruitmentReservationStatus.RESERVED)
                .quantity(quantity)
                .expiresAt(expiresAt)
                .remainingUnits(period.getRemainingUnits())
                .effectiveUsage(period.getEffectiveUsage())
                .quotaLimit(period.getQuotaLimit())
                .idempotencyKey(idempotencyKey)
                .message("Quota reserved successfully")
                .build();

        // 6. Record Idempotency Record
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            saveIdempotencyRecord(companyId, idempotencyKey, "RESERVE", requestHash, 200, result);
        }

        recordAudit(companyId, featureKey, "ALLOWED", "RESERVED", quantity, period.getRemainingUnits(), reservationId);
        return result;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public QuotaReservationResult commitReservation(QuotaCommitRequest request) {
        if (request == null || request.getCompanyId() == null || request.getCompanyId() <= 0
                || request.getReservationId() == null || request.getReservationId().isBlank()) {
            throw new IllegalArgumentException("A valid company and reservation ID are required");
        }
        String reservationId = request.getReservationId();
        Long companyId = request.getCompanyId();
        String idempotencyKey = request.getIdempotencyKey();

        // 1. Idempotency Check
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            String requestHash = computeHash(companyId + ":" + reservationId);
            Optional<RecruitmentIdempotencyRecordEntity> existingRecord =
                    idempotencyRecordRepository.findByCompanyIdAndIdempotencyKeyAndOperation(companyId, idempotencyKey, "COMMIT");
            if (existingRecord.isPresent()) {
                if (!requestHash.equals(existingRecord.get().getRequestHash())) {
                    throw new IdempotencyConflictException(idempotencyKey, "COMMIT",
                            "Idempotency key was previously used for a different reservation request");
                }
                try {
                    return objectMapper.readValue(existingRecord.get().getResponseBody(), QuotaReservationResult.class);
                } catch (Exception e) {
                    log.error("Failed to deserialize idempotent commit response", e);
                }
            }
        }

        // 2. Fetch Reservation
        RecruitmentQuotaReservationEntity reservation = quotaReservationRepository
                .findByReservationIdAndCompanyIdForUpdate(reservationId, companyId)
                .orElseThrow(() -> new IllegalArgumentException("Reservation not found: " + reservationId));

        if (reservation.getStatus() == RecruitmentReservationStatus.COMMITTED) {
            // Already committed - idempotent replay
            return QuotaReservationResult.builder()
                    .reservationId(reservationId)
                    .companyId(companyId)
                    .featureKey(reservation.getFeatureKey())
                    .status(RecruitmentReservationStatus.COMMITTED)
                    .quantity(reservation.getQuantity())
                    .message("Reservation already committed")
                    .build();
        }

        if (reservation.getStatus() != RecruitmentReservationStatus.RESERVED) {
            throw new IllegalStateException("Reservation cannot be committed because status is " + reservation.getStatus());
        }

        Instant now = Instant.now();
        if (!reservation.getExpiresAt().isAfter(now)) {
            throw new IllegalStateException("Reservation " + reservationId + " has expired");
        }

        // 3. Pessimistic Write Lock on Period to Transfer from Active Reserved to Committed
        RecruitmentUsagePeriodEntity period = usagePeriodRepository.findByIdForUpdate(reservation.getPeriodId())
                .orElseThrow(() -> new IllegalStateException("Usage period not found for reservation: " + reservationId));

        long quantity = reservation.getQuantity();
        period.setActiveReservedUsage(Math.max(0L, period.getActiveReservedUsage() - quantity));
        period.setCommittedUsage(period.getCommittedUsage() + quantity);
        usagePeriodRepository.save(period);

        // 4. Update Reservation
        reservation.setStatus(RecruitmentReservationStatus.COMMITTED);
        reservation.setCommittedAt(now);
        quotaReservationRepository.save(reservation);

        // 5. Append to Durable Ledger
        RecruitmentUsageLedgerEntity ledgerEntry = RecruitmentUsageLedgerEntity.builder()
                .companyId(companyId)
                .featureKey(reservation.getFeatureKey())
                .periodId(period.getId())
                .reservationId(reservationId)
                .deltaUnits(quantity)
                .balanceAfter(period.getCommittedUsage())
                .action("COMMIT")
                .idempotencyKey(idempotencyKey)
                .reason(request.getReason() != null ? request.getReason() : "Quota reservation committed")
                .build();
        usageLedgerRepository.save(ledgerEntry);

        // 6. Sync Redis
        syncRedisCounters(companyId, reservation.getFeatureKey(), period);

        QuotaReservationResult result = QuotaReservationResult.builder()
                .reservationId(reservationId)
                .companyId(companyId)
                .featureKey(reservation.getFeatureKey())
                .status(RecruitmentReservationStatus.COMMITTED)
                .quantity(quantity)
                .remainingUnits(period.getRemainingUnits())
                .effectiveUsage(period.getEffectiveUsage())
                .quotaLimit(period.getQuotaLimit())
                .idempotencyKey(idempotencyKey)
                .message("Reservation successfully committed to usage ledger")
                .build();

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            String requestHash = computeHash(companyId + ":" + reservationId);
            saveIdempotencyRecord(companyId, idempotencyKey, "COMMIT", requestHash, 200, result);
        }

        recordAudit(companyId, reservation.getFeatureKey(), "COMMITTED", "COMMIT_SUCCESS", quantity, period.getRemainingUnits(), reservationId);
        return result;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public QuotaReservationResult releaseReservation(QuotaReleaseRequest request) {
        if (request == null || request.getCompanyId() == null || request.getCompanyId() <= 0
                || request.getReservationId() == null || request.getReservationId().isBlank()) {
            throw new IllegalArgumentException("A valid company and reservation ID are required");
        }
        String reservationId = request.getReservationId();
        Long companyId = request.getCompanyId();

        RecruitmentQuotaReservationEntity reservation = quotaReservationRepository
                .findByReservationIdAndCompanyIdForUpdate(reservationId, companyId)
                .orElseThrow(() -> new IllegalArgumentException("Reservation not found: " + reservationId));

        if (reservation.getStatus() == RecruitmentReservationStatus.RELEASED) {
            return QuotaReservationResult.builder()
                    .reservationId(reservationId)
                    .companyId(companyId)
                    .featureKey(reservation.getFeatureKey())
                    .status(RecruitmentReservationStatus.RELEASED)
                    .quantity(reservation.getQuantity())
                    .message("Reservation already released")
                    .build();
        }

        if (reservation.getStatus() != RecruitmentReservationStatus.RESERVED) {
            throw new IllegalStateException("Reservation cannot be released because status is " + reservation.getStatus());
        }

        // Restore active reserved capacity
        RecruitmentUsagePeriodEntity period = usagePeriodRepository.findByIdForUpdate(reservation.getPeriodId())
                .orElse(null);

        if (period != null) {
            period.setActiveReservedUsage(Math.max(0L, period.getActiveReservedUsage() - reservation.getQuantity()));
            usagePeriodRepository.save(period);
            syncRedisCounters(companyId, reservation.getFeatureKey(), period);
        }

        reservation.setStatus(RecruitmentReservationStatus.RELEASED);
        reservation.setReleasedAt(Instant.now());
        quotaReservationRepository.save(reservation);

        QuotaReservationResult result = QuotaReservationResult.builder()
                .reservationId(reservationId)
                .companyId(companyId)
                .featureKey(reservation.getFeatureKey())
                .status(RecruitmentReservationStatus.RELEASED)
                .quantity(reservation.getQuantity())
                .remainingUnits(period != null ? period.getRemainingUnits() : null)
                .effectiveUsage(period != null ? period.getEffectiveUsage() : null)
                .quotaLimit(period != null ? period.getQuotaLimit() : null)
                .message("Reservation released successfully")
                .build();

        recordAudit(companyId, reservation.getFeatureKey(), "RELEASED", "RELEASE_SUCCESS", reservation.getQuantity(),
                period != null ? period.getRemainingUnits() : null, reservationId);
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public RecruitmentUsageSummaryDto getCompanyUsageSummary(Long companyId) {
        if (companyId == null) {
            throw new IllegalArgumentException("Company ID must not be null");
        }

        RecruitmentEntitlementEvaluationContractDto evaluation = entitlementEvaluationService.evaluateCompanyEntitlements(companyId);

        RecruitmentUsageSummaryDto summary = RecruitmentUsageSummaryDto.builder()
                .companyId(companyId)
                .planId(evaluation != null ? evaluation.getPlanId() : "NONE")
                .planVersion(evaluation != null ? evaluation.getPlanVersion() : 1)
                .subscriptionStatus(evaluation != null ? evaluation.getSubscriptionStatus() : "NONE")
                .isEntitled(evaluation != null && evaluation.isEntitled())
                .build();

        if (evaluation == null || evaluation.getEntitlements() == null) {
            return summary;
        }

        Instant now = Instant.now();
        for (Map.Entry<String, FeatureEntitlementDetailDto> entry : evaluation.getEntitlements().entrySet()) {
            String featureKey = entry.getKey();
            FeatureEntitlementDetailDto detail = entry.getValue();

            boolean isMetered = "METERED".equalsIgnoreCase(detail.getType()) || "NUMERIC_LIMIT".equalsIgnoreCase(detail.getType());
            boolean isUnlimited = Boolean.TRUE.equals(detail.getIsUnlimited());

            FeatureUsageDto.FeatureUsageDtoBuilder featureUsageBuilder = FeatureUsageDto.builder()
                    .featureKey(featureKey)
                    .entitled(detail.isEnabled())
                    .type(detail.getType())
                    .isUnlimited(isUnlimited);

            if (isMetered && !isUnlimited) {
                RecruitmentUsagePeriodEntity period = usagePeriodRepository
                        .findCurrentPeriod(companyId, featureKey, now)
                        .orElse(null);

                long limit = detail.getNumericLimit() != null ? detail.getNumericLimit() : 0L;
                long committed = period != null ? period.getCommittedUsage() : 0L;
                long activeReserved = period != null ? period.getActiveReservedUsage() : 0L;
                long effective = committed + activeReserved;
                long remaining = Math.max(0L, limit - effective);

                Instant periodEnd = period != null ? period.getPeriodEnd() : now.plus(30, ChronoUnit.DAYS);
                long secondsRemaining = Math.max(0L, Duration.between(now, periodEnd).toSeconds());

                featureUsageBuilder
                        .quotaLimit(limit)
                        .committedUsage(committed)
                        .activeReservedUsage(activeReserved)
                        .effectiveUsage(effective)
                        .remainingUnits(remaining)
                        .periodStart(period != null ? period.getPeriodStart() : now)
                        .periodEnd(periodEnd)
                        .resetCountdownSeconds(secondsRemaining);
            }

            summary.getFeatures().put(featureKey, featureUsageBuilder.build());
        }

        return summary;
    }

    @Override
    @Transactional
    public int reconcileExpiredReservations() {
        Instant now = Instant.now();
        List<RecruitmentQuotaReservationEntity> expiredReservations =
                quotaReservationRepository.findByStatusAndExpiresAtBefore(RecruitmentReservationStatus.RESERVED, now);

        int count = 0;
        for (RecruitmentQuotaReservationEntity reservation : expiredReservations) {
            RecruitmentQuotaReservationEntity lockedReservation = quotaReservationRepository
                    .findByReservationIdAndCompanyIdForUpdate(reservation.getReservationId(), reservation.getCompanyId())
                    .orElse(null);
            if (lockedReservation == null
                    || lockedReservation.getStatus() != RecruitmentReservationStatus.RESERVED
                    || !lockedReservation.getExpiresAt().isBefore(now)) {
                continue;
            }
            lockedReservation.setStatus(RecruitmentReservationStatus.EXPIRED);
            quotaReservationRepository.save(lockedReservation);

            if (lockedReservation.getPeriodId() != null) {
                usagePeriodRepository.findByIdForUpdate(lockedReservation.getPeriodId()).ifPresent(period -> {
                    period.setActiveReservedUsage(Math.max(0L, period.getActiveReservedUsage() - lockedReservation.getQuantity()));
                    usagePeriodRepository.save(period);
                    syncRedisCounters(lockedReservation.getCompanyId(), lockedReservation.getFeatureKey(), period);
                });
            }
            count++;
        }

        if (count > 0) {
            log.info("Reconciled and expired {} stale recruitment quota reservations", count);
        }
        return count;
    }

    @Override
    public void invalidateUsageCache(Long companyId) {
        if (redisTemplate != null && companyId != null) {
            try {
                Set<String> keys = redisTemplate.keys(REDIS_COUNTER_PREFIX + companyId + ":*");
                if (keys != null && !keys.isEmpty()) {
                    redisTemplate.delete(keys);
                }
            } catch (Exception e) {
                log.warn("Redis cache invalidation warning for company {}: {}", companyId, e.getMessage());
            }
        }
    }

    private RecruitmentUsagePeriodEntity getOrCreateActivePeriod(Long companyId, String featureKey,
                                                                 FeatureEntitlementDetailDto detail, Instant now) {
        return usagePeriodRepository.findCurrentPeriod(companyId, featureKey, now)
                .orElseGet(() -> createInitialPeriod(companyId, featureKey, detail, now));
    }

    private RecruitmentUsagePeriodEntity getOrCreateActivePeriodForUpdate(Long companyId, String featureKey,
                                                                         FeatureEntitlementDetailDto detail, Instant now) {
        return usagePeriodRepository.findCurrentPeriodForUpdate(companyId, featureKey, now)
                .orElseGet(() -> createInitialPeriod(companyId, featureKey, detail, now));
    }

    private synchronized RecruitmentUsagePeriodEntity createInitialPeriod(Long companyId, String featureKey,
                                                                         FeatureEntitlementDetailDto detail, Instant now) {
        // Double check after sync
        Optional<RecruitmentUsagePeriodEntity> existing = usagePeriodRepository.findCurrentPeriod(companyId, featureKey, now);
        if (existing.isPresent()) {
            return existing.get();
        }

        Instant periodStart = now.truncatedTo(ChronoUnit.DAYS);
        Instant periodEnd = periodStart.plus(30, ChronoUnit.DAYS);
        long limit = detail.getNumericLimit() != null ? detail.getNumericLimit() : 0L;

        RecruitmentUsagePeriodEntity newPeriod = RecruitmentUsagePeriodEntity.builder()
                .companyId(companyId)
                .featureKey(featureKey)
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .quotaLimit(limit)
                .committedUsage(0L)
                .activeReservedUsage(0L)
                .build();

        return usagePeriodRepository.save(newPeriod);
    }

    private void syncRedisCounters(Long companyId, String featureKey, RecruitmentUsagePeriodEntity period) {
        if (redisTemplate != null) {
            try {
                String key = REDIS_COUNTER_PREFIX + companyId + ":" + featureKey;
                Map<String, String> values = Map.of(
                        "quotaLimit", String.valueOf(period.getQuotaLimit()),
                        "committedUsage", String.valueOf(period.getCommittedUsage()),
                        "activeReservedUsage", String.valueOf(period.getActiveReservedUsage()),
                        "effectiveUsage", String.valueOf(period.getEffectiveUsage()),
                        "remainingUnits", String.valueOf(period.getRemainingUnits())
                );
                redisTemplate.opsForHash().putAll(key, values);
                redisTemplate.expire(key, DEFAULT_CACHE_TTL);
            } catch (Exception e) {
                log.warn("Redis quota counter sync warning: {}", e.getMessage());
            }
        }
    }

    private void saveIdempotencyRecord(Long companyId, String idempotencyKey, String operation,
                                       String requestHash, int status, Object responseBody) {
        try {
            String json = objectMapper.writeValueAsString(responseBody);
            RecruitmentIdempotencyRecordEntity record = RecruitmentIdempotencyRecordEntity.builder()
                    .companyId(companyId)
                    .idempotencyKey(idempotencyKey)
                    .operation(operation)
                    .requestHash(requestHash)
                    .responseStatus(status)
                    .responseBody(json)
                    .build();
            idempotencyRecordRepository.save(record);
        } catch (Exception e) {
            log.error("Failed to save idempotency record for key {}", idempotencyKey, e);
            throw new IllegalStateException("Unable to persist quota idempotency record", e);
        }
    }

    private void recordAudit(Long companyId, String featureKey, String decision, String reasonCode,
                             Long requestedUnits, Long remainingUnits, String correlationId) {
        try {
            RecruitmentEnforcementAuditEntity audit = RecruitmentEnforcementAuditEntity.builder()
                    .companyId(companyId)
                    .featureKey(featureKey)
                    .decision(decision)
                    .reasonCode(reasonCode)
                    .requestedUnits(requestedUnits)
                    .remainingUnits(remainingUnits)
                    .correlationId(correlationId)
                    .evaluatedAt(Instant.now())
                    .build();
            auditRepository.save(audit);
        } catch (Exception e) {
            log.warn("Failed to write enforcement audit entry: {}", e.getMessage());
        }
    }

    private String computeHash(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encodedHash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : encodedHash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm not available", e);
        }
    }
}
