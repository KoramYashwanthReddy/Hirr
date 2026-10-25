package com.hyrrapp.modules.billing.service.impl;

import com.hyrrapp.modules.billing.domain.exception.ConflictingEffectivePriceException;
import com.hyrrapp.modules.billing.domain.exception.InvalidPricingConfigurationException;
import com.hyrrapp.modules.billing.domain.exception.PriceNotFoundException;
import com.hyrrapp.modules.billing.domain.exception.UnsupportedCurrencyException;
import com.hyrrapp.modules.billing.domain.model.Money;
import com.hyrrapp.modules.billing.domain.model.PlanPriceSnapshot;
import com.hyrrapp.modules.billing.dto.PriceChangeRequest;
import com.hyrrapp.modules.billing.dto.PriceHistoryDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.BillingAuditLogRepository;
import com.hyrrapp.modules.billing.repository.PlanPriceHistoryRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.service.PricingEngineService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class PricingEngineServiceImpl implements PricingEngineService {

    public static final Set<String> SUPPORTED_CURRENCIES = Set.of("INR", "USD", "EUR", "GBP", "CAD", "AUD", "SGD", "AED");
    public static final int PRICE_SCALE = 2;
    public static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_UP;

    private final SubscriptionPlanRepository planRepository;
    private final PlanPriceHistoryRepository priceHistoryRepository;
    private final BillingAuditLogRepository auditLogRepository;

    @Override
    @Transactional
    public PlanPriceSnapshot resolvePrice(Long planId, LocalDateTime evaluationTime, String currency, BillingInterval interval) {
        LocalDateTime evalTime = evaluationTime != null ? evaluationTime : LocalDateTime.now();
        String targetCurrency = validateAndNormalizeCurrency(currency);
        BillingInterval targetInterval = interval != null ? interval : BillingInterval.MONTHLY;

        // 1. Activate any scheduled prices due by evaluationTime
        activateScheduledPrices(evalTime);

        // 2. Query effective price records
        List<PlanPriceHistoryEntity> effectivePrices = priceHistoryRepository.findEffectivePrices(
                planId, PriceStatus.ACTIVE, targetCurrency, targetInterval, evalTime);

        if (!effectivePrices.isEmpty()) {
            PlanPriceHistoryEntity activePrice = effectivePrices.get(0);
            return mapToSnapshot(activePrice, evalTime);
        }

        // 3. Fallback: look up parent plan and bootstrap baseline price record if absent
        SubscriptionPlanEntity plan = planRepository.findById(planId)
                .orElseThrow(() -> new PriceNotFoundException(planId, targetCurrency));

        return bootstrapBaselinePriceIfEligible(plan, evalTime, targetCurrency, targetInterval);
    }

    @Override
    @Transactional
    public PlanPriceSnapshot resolvePriceForPlanCode(String planCode, LocalDateTime evaluationTime, String currency, BillingInterval interval) {
        LocalDateTime evalTime = evaluationTime != null ? evaluationTime : LocalDateTime.now();
        String targetCurrency = validateAndNormalizeCurrency(currency);
        BillingInterval targetInterval = interval != null ? interval : BillingInterval.MONTHLY;

        activateScheduledPrices(evalTime);

        List<PlanPriceHistoryEntity> effectivePrices = priceHistoryRepository.findEffectivePricesByCode(
                planCode, PriceStatus.ACTIVE, targetCurrency, targetInterval, evalTime);

        if (!effectivePrices.isEmpty()) {
            return mapToSnapshot(effectivePrices.get(0), evalTime);
        }

        SubscriptionPlanEntity plan = planRepository.findByCode(planCode)
                .orElseThrow(() -> new PriceNotFoundException("No plan found with code: " + planCode));

        return bootstrapBaselinePriceIfEligible(plan, evalTime, targetCurrency, targetInterval);
    }

    @Override
    @Transactional
    public PriceHistoryDto recordPriceChange(Long planId, PriceChangeRequest request, String actorEmail) {
        SubscriptionPlanEntity plan = planRepository.findById(planId)
                .orElseThrow(() -> new PriceNotFoundException("Plan not found: " + planId));

        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidPricingConfigurationException("Price amount must be non-negative: " + request.getAmount());
        }

        String currency = validateAndNormalizeCurrency(request.getCurrency());
        BillingInterval interval = request.getBillingInterval() != null ? request.getBillingInterval() : plan.getBillingInterval();
        PricingType pricingType = request.getPricingType() != null ? request.getPricingType() : PricingType.STANDARD;

        if (request.getChangeReason() == null || request.getChangeReason().trim().isEmpty()) {
            throw new InvalidPricingConfigurationException("Change reason must be provided for audit tracking");
        }

        BigDecimal scaledAmount = request.getAmount().setScale(PRICE_SCALE, ROUNDING_MODE);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime effectiveStart = request.getEffectiveStartDate() != null ? request.getEffectiveStartDate() : now;

        boolean isFutureDated = effectiveStart.isAfter(now);
        PriceStatus newStatus = isFutureDated ? PriceStatus.SCHEDULED : PriceStatus.ACTIVE;

        Long supersededPriceId = null;

        if (!isFutureDated) {
            // Supersede any currently active price record for same currency and interval
            List<PlanPriceHistoryEntity> currentlyActive = priceHistoryRepository.findEffectivePrices(
                    planId, PriceStatus.ACTIVE, currency, interval, now);

            for (PlanPriceHistoryEntity existing : currentlyActive) {
                existing.setStatus(PriceStatus.SUPERSEDED);
                existing.setEffectiveEndDate(effectiveStart);
                existing.setUpdatedBy(actorEmail);
                priceHistoryRepository.save(existing);
                supersededPriceId = existing.getId();
            }

            // Synchronize parent plan price mirror if currency matches plan default
            if (currency.equalsIgnoreCase(plan.getCurrency())) {
                plan.setPrice(scaledAmount);
                plan.setBillingInterval(interval);
                plan.setUpdatedBy(actorEmail);
                planRepository.save(plan);
            }
        }

        PlanPriceHistoryEntity priceRecord = PlanPriceHistoryEntity.builder()
                .planId(plan.getId())
                .planVersionId(request.getPlanVersionId() != null ? request.getPlanVersionId() : plan.getActiveVersionId())
                .planCode(plan.getCode())
                .amount(scaledAmount)
                .currency(currency)
                .billingInterval(interval)
                .pricingType(pricingType)
                .status(newStatus)
                .effectiveStartDate(effectiveStart)
                .effectiveEndDate(null)
                .changeReason(request.getChangeReason().trim())
                .supersededPriceId(supersededPriceId)
                .createdBy(actorEmail)
                .updatedBy(actorEmail)
                .build();

        PlanPriceHistoryEntity saved = priceHistoryRepository.save(priceRecord);

        String auditAction = isFutureDated ? "SCHEDULE_PLAN_PRICE_CHANGE" : "CHANGE_PLAN_PRICE";
        logAudit(actorEmail, auditAction, "PlanPriceHistory", saved.getId().toString(),
                String.format("Recorded price change for plan %s (%s %s %s): %s -> %s. Status: %s. Reason: %s",
                        plan.getCode(), scaledAmount, currency, interval,
                        supersededPriceId != null ? "superseded #" + supersededPriceId : "baseline",
                        scaledAmount, newStatus, request.getChangeReason()));

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public PriceHistoryDto cancelScheduledPriceChange(Long priceHistoryId, String cancelReason, String actorEmail) {
        PlanPriceHistoryEntity priceRecord = priceHistoryRepository.findById(priceHistoryId)
                .orElseThrow(() -> new PriceNotFoundException("Price history record not found: " + priceHistoryId));

        if (priceRecord.getStatus() != PriceStatus.SCHEDULED) {
            throw new InvalidPricingConfigurationException("Cannot cancel price record with non-scheduled status: " + priceRecord.getStatus());
        }

        priceRecord.setStatus(PriceStatus.CANCELLED);
        priceRecord.setChangeReason(priceRecord.getChangeReason() + " [CANCELLED: " + (cancelReason != null ? cancelReason : "Admin cancel") + "]");
        priceRecord.setUpdatedBy(actorEmail);

        PlanPriceHistoryEntity saved = priceHistoryRepository.save(priceRecord);
        logAudit(actorEmail, "CANCEL_SCHEDULED_PRICE_CHANGE", "PlanPriceHistory", saved.getId().toString(),
                "Cancelled scheduled price change for plan " + saved.getPlanCode());

        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PriceHistoryDto> getPriceHistory(Long planId) {
        return priceHistoryRepository.findByPlanIdOrderByEffectiveStartDateDesc(planId).stream()
                .map(this::mapToDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PriceHistoryDto> getPriceHistoryByCode(String planCode) {
        return priceHistoryRepository.findByPlanCodeOrderByEffectiveStartDateDesc(planCode).stream()
                .map(this::mapToDto)
                .toList();
    }

    @Override
    @Transactional
    public void activateScheduledPrices(LocalDateTime now) {
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
            return;
        }

        List<PlanPriceHistoryEntity> dueScheduled = priceHistoryRepository
                .findByStatusAndEffectiveStartDateLessThanEqual(PriceStatus.SCHEDULED, now);

        for (PlanPriceHistoryEntity scheduled : dueScheduled) {
            // Find currently active prices to supersede
            List<PlanPriceHistoryEntity> activeToSupersede = priceHistoryRepository.findEffectivePrices(
                    scheduled.getPlanId(), PriceStatus.ACTIVE, scheduled.getCurrency(), scheduled.getBillingInterval(), now);

            for (PlanPriceHistoryEntity active : activeToSupersede) {
                active.setStatus(PriceStatus.SUPERSEDED);
                active.setEffectiveEndDate(scheduled.getEffectiveStartDate());
                priceHistoryRepository.save(active);
                scheduled.setSupersededPriceId(active.getId());
            }

            scheduled.setStatus(PriceStatus.ACTIVE);
            priceHistoryRepository.save(scheduled);

            // Update plan default mirror if currency matches
            planRepository.findById(scheduled.getPlanId()).ifPresent(plan -> {
                if (scheduled.getCurrency().equalsIgnoreCase(plan.getCurrency())) {
                    plan.setPrice(scheduled.getAmount());
                    plan.setBillingInterval(scheduled.getBillingInterval());
                    planRepository.save(plan);
                }
            });

            logAudit("SYSTEM_SCHEDULER", "ACTIVATE_SCHEDULED_PRICE", "PlanPriceHistory", scheduled.getId().toString(),
                    "Activated scheduled price change for plan " + scheduled.getPlanCode() + ": " + scheduled.getAmount() + " " + scheduled.getCurrency());
        }
    }

    // ==========================================
    // HELPERS
    // ==========================================

    private PlanPriceSnapshot bootstrapBaselinePriceIfEligible(SubscriptionPlanEntity plan, LocalDateTime evalTime, String currency, BillingInterval interval) {
        BigDecimal planPrice = plan.getPrice() != null ? plan.getPrice().setScale(PRICE_SCALE, ROUNDING_MODE) : BigDecimal.ZERO;
        String planCurrency = plan.getCurrency() != null ? plan.getCurrency() : "INR";
        BillingInterval planInterval = plan.getBillingInterval() != null ? plan.getBillingInterval() : BillingInterval.MONTHLY;

        // Auto-bootstrap baseline price history entity
        PlanPriceHistoryEntity baseline = PlanPriceHistoryEntity.builder()
                .planId(plan.getId())
                .planVersionId(plan.getActiveVersionId())
                .planCode(plan.getCode())
                .amount(planPrice)
                .currency(planCurrency)
                .billingInterval(planInterval)
                .pricingType(PricingType.STANDARD)
                .status(PriceStatus.ACTIVE)
                .effectiveStartDate(plan.getCreatedAt() != null ? plan.getCreatedAt() : evalTime.minusDays(1))
                .effectiveEndDate(null)
                .changeReason("Baseline catalog price")
                .createdBy(plan.getCreatedBy() != null ? plan.getCreatedBy() : "system")
                .updatedBy(plan.getUpdatedBy() != null ? plan.getUpdatedBy() : "system")
                .build();

        if (org.springframework.transaction.support.TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
            return mapToSnapshot(baseline, evalTime);
        }

        try {
            PlanPriceHistoryEntity saved = priceHistoryRepository.save(baseline);
            return mapToSnapshot(saved, evalTime);
        } catch (Exception ex) {
            log.warn("Could not persist bootstrapped baseline price entity: {}", ex.getMessage());
            return mapToSnapshot(baseline, evalTime);
        }
    }

    private String validateAndNormalizeCurrency(String currency) {
        if (currency == null || currency.isBlank()) {
            return "INR";
        }
        String clean = currency.trim().toUpperCase();
        if (!SUPPORTED_CURRENCIES.contains(clean)) {
            throw new UnsupportedCurrencyException(clean);
        }
        return clean;
    }

    private PlanPriceSnapshot mapToSnapshot(PlanPriceHistoryEntity entity, LocalDateTime evalTime) {
        return PlanPriceSnapshot.builder()
                .planId(entity.getPlanId())
                .planCode(entity.getPlanCode())
                .planVersionId(entity.getPlanVersionId())
                .money(Money.of(entity.getAmount(), entity.getCurrency()))
                .billingInterval(entity.getBillingInterval())
                .pricingType(entity.getPricingType())
                .effectiveStartDate(entity.getEffectiveStartDate())
                .evaluationTimestamp(evalTime)
                .priceHistoryId(entity.getId())
                .build();
    }

    private PriceHistoryDto mapToDto(PlanPriceHistoryEntity entity) {
        return PriceHistoryDto.builder()
                .id(entity.getId())
                .planId(entity.getPlanId())
                .planVersionId(entity.getPlanVersionId())
                .planCode(entity.getPlanCode())
                .amount(entity.getAmount())
                .currency(entity.getCurrency())
                .billingInterval(entity.getBillingInterval())
                .pricingType(entity.getPricingType())
                .status(entity.getStatus())
                .effectiveStartDate(entity.getEffectiveStartDate())
                .effectiveEndDate(entity.getEffectiveEndDate())
                .changeReason(entity.getChangeReason())
                .supersededPriceId(entity.getSupersededPriceId())
                .createdBy(entity.getCreatedBy())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private void logAudit(String actorEmail, String action, String targetEntity, String targetId, String summary) {
        BillingAuditLogEntity audit = BillingAuditLogEntity.builder()
                .actorEmail(actorEmail != null ? actorEmail : "superadmin@hyrrapp.com")
                .actorRole("SUPER_ADMIN")
                .action(action)
                .targetEntity(targetEntity)
                .targetEntityId(targetId)
                .safeSummary(summary)
                .build();
        auditLogRepository.save(audit);
    }
}
