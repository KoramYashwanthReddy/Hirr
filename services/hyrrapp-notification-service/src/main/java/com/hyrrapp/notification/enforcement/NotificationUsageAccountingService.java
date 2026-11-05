package com.hyrrapp.notification.enforcement;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.UUID;

/**
 * Module 28: Concurrency-Safe Usage Accounting and Two-Phase Reservation Service.
 * Coordinates durable quota reservations, prevents check-then-act race conditions,
 * guarantees idempotency, and eliminates duplicate quota consumption during retries.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationUsageAccountingService {

    private final NotificationUsageRecordRepository recordRepository;
    private final NotificationUsageReservationRepository reservationRepository;
    private final SubscriptionEntitlementClient entitlementClient;

    private static final DateTimeFormatter PERIOD_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM");
    private static final int DEFAULT_RESERVATION_TTL_MINUTES = 10;

    public String getCurrentPeriodKey() {
        return LocalDateTime.now().format(PERIOD_FORMATTER);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public UsageReservationResult reserveUsage(
            Long tenantId,
            String featureKey,
            int units,
            String idempotencyKey
    ) {
        if (tenantId == null || featureKey == null || units <= 0) {
            return UsageReservationResult.dependencyUnavailable("Invalid reservation parameters");
        }

        String periodKey = getCurrentPeriodKey();

        // 1. Idempotency Check: if idempotencyKey is supplied, verify if previously processed
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<NotificationUsageReservation> existingOpt =
                    reservationRepository.findByTenantIdAndFeatureKeyAndIdempotencyKey(
                            tenantId, featureKey, idempotencyKey.trim());
            if (existingOpt.isPresent()) {
                NotificationUsageReservation existing = existingOpt.get();
                if (existing.getStatus() == NotificationUsageReservation.ReservationStatus.COMMITTED ||
                        existing.getStatus() == NotificationUsageReservation.ReservationStatus.RESERVED) {
                    log.info("Idempotent replay detected for tenant {} feature {} idempotencyKey {}. Reusing reservation {}",
                            tenantId, featureKey, idempotencyKey, existing.getReservationId());
                    return UsageReservationResult.idempotent(existing.getReservationId());
                }
            }
        }

        // 2. Ensure Usage Record exists for (tenantId, featureKey, periodKey)
        ensureUsageRecordExists(tenantId, featureKey, periodKey);

        // 3. Execute Atomic Reservation directly in the database
        LocalDateTime now = LocalDateTime.now();
        int updatedRows = recordRepository.atomicReserveQuota(tenantId, featureKey, periodKey, units, now);

        if (updatedRows > 0) {
            // Quota successfully reserved atomically
            String reservationId = "res-" + UUID.randomUUID();
            NotificationUsageReservation reservation = NotificationUsageReservation.builder()
                    .reservationId(reservationId)
                    .tenantId(tenantId)
                    .featureKey(featureKey)
                    .idempotencyKey(idempotencyKey != null ? idempotencyKey.trim() : null)
                    .status(NotificationUsageReservation.ReservationStatus.RESERVED)
                    .units(units)
                    .reservedAt(now)
                    .expiresAt(now.plusMinutes(DEFAULT_RESERVATION_TTL_MINUTES))
                    .build();

            try {
                reservationRepository.save(reservation);
                log.info("Reserved {} units of {} for tenant {} (resId={}, period={})",
                        units, featureKey, tenantId, reservationId, periodKey);
                return UsageReservationResult.success(reservationId);
            } catch (DataIntegrityViolationException ex) {
                // In case of concurrent replay of the exact same idempotencyKey
                if (idempotencyKey != null) {
                    Optional<NotificationUsageReservation> raceExisting =
                            reservationRepository.findByTenantIdAndFeatureKeyAndIdempotencyKey(
                                    tenantId, featureKey, idempotencyKey.trim());
                    if (raceExisting.isPresent()) {
                        // Roll back the atomic reservation we just made
                        recordRepository.atomicReleaseQuota(tenantId, featureKey, periodKey, units, LocalDateTime.now());
                        return UsageReservationResult.idempotent(raceExisting.get().getReservationId());
                    }
                }
                throw ex;
            }
        } else {
            // Atomic update failed because (consumed + reserved + units) > quotaLimit
            log.warn("Usage limit reached for tenant {} feature {} period {}. Request denied.",
                    tenantId, featureKey, periodKey);
            return UsageReservationResult.quotaExceeded(
                    "Usage quota limit exceeded for feature: " + featureKey + " in period " + periodKey);
        }
    }

    @Transactional
    public void commitUsage(String reservationId) {
        if (reservationId == null || reservationId.isBlank()) {
            return;
        }

        Optional<NotificationUsageReservation> resOpt = reservationRepository.findByReservationId(reservationId.trim());
        if (resOpt.isEmpty()) {
            log.warn("Cannot commit non-existent reservation ID: {}", reservationId);
            return;
        }

        NotificationUsageReservation res = resOpt.get();
        if (res.getStatus() == NotificationUsageReservation.ReservationStatus.COMMITTED) {
            log.debug("Reservation {} is already COMMITTED", reservationId);
            return;
        }

        if (res.getStatus() != NotificationUsageReservation.ReservationStatus.RESERVED) {
            log.warn("Cannot commit reservation {} with status {}", reservationId, res.getStatus());
            return;
        }

        String periodKey = getCurrentPeriodKey();
        LocalDateTime now = LocalDateTime.now();

        recordRepository.atomicCommitQuota(res.getTenantId(), res.getFeatureKey(), periodKey, res.getUnits(), now);
        res.setStatus(NotificationUsageReservation.ReservationStatus.COMMITTED);
        res.setResolvedAt(now);
        res.setResolutionReason("DISPATCH_SUCCESS");
        reservationRepository.save(res);

        log.info("Committed reservation {} ({} units of {}) for tenant {}",
                reservationId, res.getUnits(), res.getFeatureKey(), res.getTenantId());
    }

    @Transactional
    public void releaseUsage(String reservationId, String reason) {
        if (reservationId == null || reservationId.isBlank()) {
            return;
        }

        Optional<NotificationUsageReservation> resOpt = reservationRepository.findByReservationId(reservationId.trim());
        if (resOpt.isEmpty()) {
            log.warn("Cannot release non-existent reservation ID: {}", reservationId);
            return;
        }

        NotificationUsageReservation res = resOpt.get();
        if (res.getStatus() != NotificationUsageReservation.ReservationStatus.RESERVED) {
            log.debug("Reservation {} is not in RESERVED state (current: {}); skip release",
                    reservationId, res.getStatus());
            return;
        }

        String periodKey = getCurrentPeriodKey();
        LocalDateTime now = LocalDateTime.now();

        recordRepository.atomicReleaseQuota(res.getTenantId(), res.getFeatureKey(), periodKey, res.getUnits(), now);
        res.setStatus(NotificationUsageReservation.ReservationStatus.RELEASED);
        res.setResolvedAt(now);
        res.setResolutionReason(reason != null ? reason : "DISPATCH_FAILED_OR_CANCELLED");
        reservationRepository.save(res);

        log.info("Released reservation {} ({} units of {}) for tenant {} [reason={}]",
                reservationId, res.getUnits(), res.getFeatureKey(), res.getTenantId(), reason);
    }

    @Transactional(readOnly = true)
    public UsageStatusDto getUsageStatus(Long tenantId, String featureKey) {
        String periodKey = getCurrentPeriodKey();
        Optional<NotificationUsageRecord> recordOpt =
                recordRepository.findByTenantIdAndFeatureKeyAndPeriodKey(tenantId, featureKey, periodKey);

        if (recordOpt.isPresent()) {
            NotificationUsageRecord r = recordOpt.get();
            return UsageStatusDto.builder()
                    .tenantId(tenantId)
                    .featureKey(featureKey)
                    .periodKey(periodKey)
                    .quotaLimit(r.getQuotaLimit())
                    .consumedCount(r.getConsumedCount())
                    .reservedCount(r.getReservedCount())
                    .availableQuota(r.getAvailableQuota())
                    .lastUpdatedAt(r.getUpdatedAt())
                    .build();
        }

        // Return default status if no record created yet
        int defaultLimit = resolveDefaultQuota(tenantId, featureKey);
        return UsageStatusDto.builder()
                .tenantId(tenantId)
                .featureKey(featureKey)
                .periodKey(periodKey)
                .quotaLimit(defaultLimit)
                .consumedCount(0)
                .reservedCount(0)
                .availableQuota(defaultLimit)
                .lastUpdatedAt(LocalDateTime.now())
                .build();
    }

    private void ensureUsageRecordExists(Long tenantId, String featureKey, String periodKey) {
        Optional<NotificationUsageRecord> existing =
                recordRepository.findByTenantIdAndFeatureKeyAndPeriodKey(tenantId, featureKey, periodKey);
        if (existing.isPresent()) {
            return;
        }

        int quota = resolveDefaultQuota(tenantId, featureKey);
        NotificationUsageRecord record = NotificationUsageRecord.builder()
                .tenantId(tenantId)
                .featureKey(featureKey)
                .periodKey(periodKey)
                .quotaLimit(quota)
                .consumedCount(0)
                .reservedCount(0)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .version(0L)
                .build();

        try {
            recordRepository.saveAndFlush(record);
        } catch (DataIntegrityViolationException ignored) {
            // Handled concurrent creation race
        }
    }

    private int resolveDefaultQuota(Long tenantId, String featureKey) {
        Optional<CompanyEntitlementDto> entOpt = entitlementClient.resolveCompanyEntitlements(tenantId);
        if (entOpt.isPresent()) {
            return entOpt.get().getQuotaLimit(featureKey, 10000);
        }
        return 10000;
    }
}

