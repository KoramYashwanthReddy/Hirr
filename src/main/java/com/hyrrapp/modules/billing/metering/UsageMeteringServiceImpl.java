package com.hyrrapp.modules.billing.metering;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.metering.dto.*;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class UsageMeteringServiceImpl implements UsageMeteringService {

    private final UsageMetricRepository usageMetricRepository;
    private final UsageRecordRepository usageRecordRepository;
    private final UsageAdjustmentRepository usageAdjustmentRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final SubscriptionRepository subscriptionRepository;

    @Override
    @Transactional
    public UsageRecordDto recordUsage(RecordUsageRequest request) {
        if (request == null) {
            throw new BadRequestException("Usage record request cannot be null");
        }

        String normKey = request.getMetricKey() != null ? request.getMetricKey().trim().toLowerCase() : "";
        if (normKey.isBlank()) {
            throw new BadRequestException("Metric key is required for usage recording");
        }

        UsageMetricEntity metric = usageMetricRepository.findByMetricKey(normKey)
                .orElseThrow(() -> new UsageMetricNotFoundException(normKey));

        if (metric.getStatus() == UsageMetricStatus.INACTIVE) {
            throw new BadRequestException("Cannot record usage for inactive metric: " + normKey);
        }

        Long billingAccountId = resolveBillingAccountId(request.getBillingAccountId(), request.getCompanyId(), request.getUserId());
        if (billingAccountId == null) {
            throw new BadRequestException("Unable to resolve valid billing account for tenant or user");
        }

        String idempotencyKey = request.getIdempotencyKey() != null ? request.getIdempotencyKey().trim() : "";
        if (idempotencyKey.isBlank()) {
            throw new BadRequestException("Idempotency key is required to guarantee exactly-once consumption recording");
        }

        // Idempotency check: exactly-once semantics
        Optional<UsageRecordEntity> existingOpt = usageRecordRepository
                .findByBillingAccountIdAndMetricKeyAndIdempotencyKey(billingAccountId, normKey, idempotencyKey);

        if (existingOpt.isPresent()) {
            UsageRecordEntity existing = existingOpt.get();
            if (existing.getQuantity().compareTo(request.getQuantity()) == 0) {
                log.info("Idempotent replay detected for account: {}, metric: {}, idempotencyKey: {}. Returning existing record.",
                        billingAccountId, normKey, idempotencyKey);
                return mapToRecordDto(existing);
            } else {
                log.error("Idempotency conflict for account: {}, key: {}. Existing qty: {}, requested qty: {}",
                        billingAccountId, idempotencyKey, existing.getQuantity(), request.getQuantity());
                throw new IdempotencyConflictException(idempotencyKey,
                        "Idempotency key '" + idempotencyKey + "' was previously recorded with a conflicting quantity: "
                                + existing.getQuantity() + " vs " + request.getQuantity());
            }
        }

        // Resolve billing period boundaries
        LocalDateTime eventTime = request.getEventTimestamp() != null ? request.getEventTimestamp() : LocalDateTime.now();
        LocalDateTime periodStart = null;
        LocalDateTime periodEnd = null;
        Long subId = request.getSubscriptionId();

        if (subId == null) {
            Optional<SubscriptionEntity> subOpt = subscriptionRepository.findActiveByBillingAccountId(billingAccountId);
            if (subOpt.isEmpty() && request.getCompanyId() != null) {
                subOpt = subscriptionRepository.findByCompanyIdAndStatus(request.getCompanyId(), SubscriptionStatus.ACTIVE);
            }
            if (subOpt.isEmpty() && request.getUserId() != null) {
                subOpt = subscriptionRepository.findByUserIdAndStatus(request.getUserId(), SubscriptionStatus.ACTIVE);
            }
            if (subOpt.isPresent()) {
                SubscriptionEntity sub = subOpt.get();
                subId = sub.getId();
                periodStart = sub.getStartDate();
                periodEnd = sub.getRenewalDate() != null ? sub.getRenewalDate() : sub.getNextBillingDate();
            }
        }

        UsageRecordEntity record = UsageRecordEntity.builder()
                .billingAccountId(billingAccountId)
                .companyId(request.getCompanyId())
                .userId(request.getUserId())
                .metricKey(normKey)
                .quantity(request.getQuantity())
                .measurementUnit(request.getMeasurementUnit() != null ? request.getMeasurementUnit() : metric.getMeasurementUnit())
                .eventTimestamp(eventTime)
                .sourceType(request.getSourceType() != null ? request.getSourceType() : "API")
                .sourceEventId(request.getSourceEventId())
                .idempotencyKey(idempotencyKey)
                .resourceId(request.getResourceId())
                .billingPeriodStart(periodStart)
                .billingPeriodEnd(periodEnd)
                .subscriptionId(subId)
                .status(UsageRecordStatus.RECORDED)
                .metadataJson(request.getMetadataJson())
                .build();

        UsageRecordEntity saved = usageRecordRepository.save(record);
        log.info("Recorded authoritative usage: account={}, metric={}, qty={}, idempotencyKey={}",
                billingAccountId, normKey, request.getQuantity(), idempotencyKey);

        return mapToRecordDto(saved);
    }

    @Override
    @Transactional
    public UsageRecordDto recordUsageAuthoritative(
            Long billingAccountId,
            Long companyId,
            Long userId,
            String metricKey,
            long quantity,
            String sourceType,
            String sourceEventId,
            String idempotencyKey,
            String resourceId
    ) {
        RecordUsageRequest req = RecordUsageRequest.builder()
                .billingAccountId(billingAccountId)
                .companyId(companyId)
                .userId(userId)
                .metricKey(metricKey)
                .quantity(BigDecimal.valueOf(quantity))
                .sourceType(sourceType)
                .sourceEventId(sourceEventId)
                .idempotencyKey(idempotencyKey)
                .resourceId(resourceId)
                .build();
        return recordUsage(req);
    }

    @Override
    @Transactional
    public UsageAdjustmentDto createAdjustment(CreateUsageAdjustmentRequest request, String actorEmail) {
        if (request == null) {
            throw new BadRequestException("Adjustment request cannot be null");
        }

        String normKey = request.getMetricKey() != null ? request.getMetricKey().trim().toLowerCase() : "";
        usageMetricRepository.findByMetricKey(normKey)
                .orElseThrow(() -> new UsageMetricNotFoundException(normKey));

        UsageAdjustmentEntity adjustment = UsageAdjustmentEntity.builder()
                .billingAccountId(request.getBillingAccountId())
                .originalRecordId(request.getOriginalRecordId())
                .metricKey(normKey)
                .adjustmentQuantity(request.getAdjustmentQuantity())
                .reason(request.getReason())
                .adjustedByEmail(actorEmail != null ? actorEmail : "superadmin@hyrrapp.com")
                .status(UsageAdjustmentStatus.APPLIED)
                .build();

        UsageAdjustmentEntity saved = usageAdjustmentRepository.save(adjustment);

        // If an original record was targeted, mark it adjusted or reversed
        if (request.getOriginalRecordId() != null) {
            usageRecordRepository.findById(request.getOriginalRecordId()).ifPresent(rec -> {
                rec.setStatus(UsageRecordStatus.ADJUSTED);
                usageRecordRepository.save(rec);
            });
        }

        log.info("Created audited usage adjustment: id={}, account={}, metric={}, qty={}, actor={}",
                saved.getId(), request.getBillingAccountId(), normKey, request.getAdjustmentQuantity(), actorEmail);

        return mapToAdjustmentDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UsageMetricDto> getAllMetrics() {
        return usageMetricRepository.findAll().stream()
                .map(this::mapToMetricDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<UsageMetricDto> getActiveMetrics() {
        return usageMetricRepository.findByStatus(UsageMetricStatus.ACTIVE).stream()
                .map(this::mapToMetricDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public UsageMetricDto getMetric(String metricKey) {
        String normKey = metricKey != null ? metricKey.trim().toLowerCase() : "";
        UsageMetricEntity entity = usageMetricRepository.findByMetricKey(normKey)
                .orElseThrow(() -> new UsageMetricNotFoundException(normKey));
        return mapToMetricDto(entity);
    }

    @Override
    @Transactional
    public UsageMetricDto createOrUpdateMetric(CreateUsageMetricRequest request, String actorEmail) {
        String normKey = request.getMetricKey().trim().toLowerCase();
        Optional<UsageMetricEntity> existingOpt = usageMetricRepository.findByMetricKey(normKey);

        UsageMetricEntity entity;
        if (existingOpt.isPresent()) {
            entity = existingOpt.get();
            entity.setDisplayName(request.getDisplayName());
            entity.setDescription(request.getDescription());
            entity.setMeasurementUnit(request.getMeasurementUnit());
            entity.setMetricType(request.getMetricType());
            entity.setAggregationMethod(request.getAggregationMethod());
            entity.setIsBillable(request.getIsBillable() != null ? request.getIsBillable() : true);
            entity.setIsQuotaLimited(request.getIsQuotaLimited() != null ? request.getIsQuotaLimited() : true);
            entity.setStatus(request.getStatus() != null ? request.getStatus() : UsageMetricStatus.ACTIVE);
        } else {
            entity = UsageMetricEntity.builder()
                    .metricKey(normKey)
                    .displayName(request.getDisplayName())
                    .description(request.getDescription())
                    .measurementUnit(request.getMeasurementUnit())
                    .metricType(request.getMetricType())
                    .aggregationMethod(request.getAggregationMethod())
                    .isBillable(request.getIsBillable() != null ? request.getIsBillable() : true)
                    .isQuotaLimited(request.getIsQuotaLimited() != null ? request.getIsQuotaLimited() : true)
                    .status(request.getStatus() != null ? request.getStatus() : UsageMetricStatus.ACTIVE)
                    .build();
        }

        UsageMetricEntity saved = usageMetricRepository.save(entity);
        log.info("Super Admin {} upserted usage metric definition: {}", actorEmail, normKey);
        return mapToMetricDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UsageRecordDto> getHistoricalUsage(Long billingAccountId, String metricKey, Pageable pageable) {
        if (metricKey != null && !metricKey.isBlank()) {
            return usageRecordRepository.findByBillingAccountIdAndMetricKeyOrderByEventTimestampDesc(
                    billingAccountId, metricKey.trim().toLowerCase(), pageable
            ).map(this::mapToRecordDto);
        }
        return usageRecordRepository.findByBillingAccountIdOrderByEventTimestampDesc(billingAccountId, pageable)
                .map(this::mapToRecordDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getOperationalStats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalMetrics", usageMetricRepository.count());
        stats.put("totalRecordsRecorded", usageRecordRepository.count());
        stats.put("totalAdjustmentsApplied", usageAdjustmentRepository.count());
        stats.put("activeMetricsCount", usageMetricRepository.findByStatus(UsageMetricStatus.ACTIVE).size());
        return stats;
    }

    private Long resolveBillingAccountId(Long explicitId, Long companyId, Long userId) {
        if (explicitId != null) return explicitId;
        if (companyId != null) {
            return billingAccountRepository.findByCompanyId(companyId)
                    .map(BillingAccountEntity::getId)
                    .orElse(null);
        }
        if (userId != null) {
            return billingAccountRepository.findByUserId(userId)
                    .map(BillingAccountEntity::getId)
                    .orElse(null);
        }
        return null;
    }

    private UsageRecordDto mapToRecordDto(UsageRecordEntity e) {
        return UsageRecordDto.builder()
                .id(e.getId())
                .billingAccountId(e.getBillingAccountId())
                .companyId(e.getCompanyId())
                .userId(e.getUserId())
                .metricKey(e.getMetricKey())
                .quantity(e.getQuantity())
                .measurementUnit(e.getMeasurementUnit())
                .eventTimestamp(e.getEventTimestamp())
                .createdAt(e.getCreatedAt())
                .sourceType(e.getSourceType())
                .sourceEventId(e.getSourceEventId())
                .idempotencyKey(e.getIdempotencyKey())
                .resourceId(e.getResourceId())
                .billingPeriodStart(e.getBillingPeriodStart())
                .billingPeriodEnd(e.getBillingPeriodEnd())
                .subscriptionId(e.getSubscriptionId())
                .status(e.getStatus())
                .reversalOfRecordId(e.getReversalOfRecordId())
                .metadataJson(e.getMetadataJson())
                .build();
    }

    private UsageMetricDto mapToMetricDto(UsageMetricEntity e) {
        return UsageMetricDto.builder()
                .id(e.getId())
                .metricKey(e.getMetricKey())
                .displayName(e.getDisplayName())
                .description(e.getDescription())
                .measurementUnit(e.getMeasurementUnit())
                .metricType(e.getMetricType())
                .aggregationMethod(e.getAggregationMethod())
                .isBillable(e.getIsBillable())
                .isQuotaLimited(e.getIsQuotaLimited())
                .status(e.getStatus())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private UsageAdjustmentDto mapToAdjustmentDto(UsageAdjustmentEntity a) {
        return UsageAdjustmentDto.builder()
                .id(a.getId())
                .billingAccountId(a.getBillingAccountId())
                .originalRecordId(a.getOriginalRecordId())
                .metricKey(a.getMetricKey())
                .adjustmentQuantity(a.getAdjustmentQuantity())
                .reason(a.getReason())
                .adjustedByEmail(a.getAdjustedByEmail())
                .createdAt(a.getCreatedAt())
                .status(a.getStatus())
                .build();
    }
}
