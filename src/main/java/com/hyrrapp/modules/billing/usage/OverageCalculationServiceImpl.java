package com.hyrrapp.modules.billing.usage;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.billing.dto.invoice.InvoiceGenerationRequestDto;
import com.hyrrapp.modules.billing.dto.invoice.InvoiceLineRequestDto;
import com.hyrrapp.modules.billing.entity.InvoiceEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.invoice.service.InvoiceOrchestrationService;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.usage.dto.OveragePolicyDto;
import com.hyrrapp.modules.billing.usage.dto.UsageOverageDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class OverageCalculationServiceImpl implements OverageCalculationService {

    private final UsageOverageRepository usageOverageRepository;
    private final OveragePolicyRepository overagePolicyRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final UsagePeriodSummaryRepository periodSummaryRepository;
    private final InvoiceOrchestrationService invoiceOrchestrationService;

    @Override
    @Transactional
    public UsageOverageDto calculateOverage(UsagePeriodSummaryEntity closedSummary) {
        if (closedSummary == null) {
            return null;
        }

        BigDecimal overageQty = closedSummary.getOverageQuantity() != null
                ? closedSummary.getOverageQuantity()
                : BigDecimal.ZERO;

        if (overageQty.compareTo(BigDecimal.ZERO) <= 0) {
            log.debug("No overage quantity for period summary id: {}", closedSummary.getId());
            return null;
        }

        Long billingAccountId = closedSummary.getBillingAccountId();
        String metricKey = closedSummary.getMetricKey();

        // Idempotency: return existing calculated overage if already exists for this summary
        Optional<UsageOverageEntity> existingOpt = usageOverageRepository.findByPeriodSummaryId(closedSummary.getId());
        if (existingOpt.isPresent()) {
            log.info("Idempotent overage calculation replay for summary id: {}", closedSummary.getId());
            return toDto(existingOpt.get());
        }

        Long planId = null;
        if (closedSummary.getSubscriptionId() != null) {
            planId = subscriptionRepository.findById(closedSummary.getSubscriptionId())
                    .map(SubscriptionEntity::getPlanId)
                    .orElse(null);
        }

        OveragePolicyEntity policy = resolveEffectivePolicyEntity(billingAccountId, planId, metricKey);
        if (policy == null || Boolean.FALSE.equals(policy.getIsOverageEnabled())) {
            log.info("Overage is not enabled for account: {}, metric: {}. Overage quantity of {} recorded as unbilled.",
                    billingAccountId, metricKey, overageQty);
            return null;
        }

        BigDecimal minBillable = policy.getMinBillableQuantity() != null && policy.getMinBillableQuantity().compareTo(BigDecimal.ZERO) > 0
                ? policy.getMinBillableQuantity()
                : BigDecimal.ONE;

        BigDecimal billableQty = overageQty.max(minBillable);
        BigDecimal unitPrice = policy.getUnitPrice() != null ? policy.getUnitPrice() : BigDecimal.ZERO;
        String currency = policy.getCurrency() != null ? policy.getCurrency() : "INR";

        RoundingMode roundingMode = RoundingMode.HALF_UP;
        if (policy.getRoundingMode() != null) {
            try {
                roundingMode = RoundingMode.valueOf(policy.getRoundingMode());
            } catch (Exception ignored) {
            }
        }

        BigDecimal totalCharge = billableQty.multiply(unitPrice).setScale(2, roundingMode);

        if (policy.getMaxChargeCap() != null && policy.getMaxChargeCap().compareTo(BigDecimal.ZERO) > 0) {
            if (totalCharge.compareTo(policy.getMaxChargeCap()) > 0) {
                totalCharge = policy.getMaxChargeCap();
            }
        }

        OverageStatus status = Boolean.TRUE.equals(policy.getRequiresAdminApproval())
                ? OverageStatus.PENDING_APPROVAL
                : OverageStatus.CALCULATED;

        UsageOverageEntity overage = UsageOverageEntity.builder()
                .periodSummaryId(closedSummary.getId())
                .billingAccountId(billingAccountId)
                .subscriptionId(closedSummary.getSubscriptionId())
                .metricKey(metricKey)
                .overageQuantity(overageQty)
                .billableQuantity(billableQty)
                .unitPrice(unitPrice)
                .currency(currency)
                .totalCharge(totalCharge)
                .status(status)
                .notes("Calculated for period " + closedSummary.getPeriodStart() + " to " + closedSummary.getPeriodEnd())
                .build();

        UsageOverageEntity saved = usageOverageRepository.save(overage);
        log.info("Calculated overage: id={}, account={}, metric={}, qty={}, totalCharge={} {}, status={}",
                saved.getId(), billingAccountId, metricKey, overageQty, totalCharge, currency, status);

        return toDto(saved);
    }

    @Override
    @Transactional
    public UsageOverageDto approveOverage(Long overageId, String approvedBy) {
        UsageOverageEntity overage = usageOverageRepository.findById(overageId)
                .orElseThrow(() -> new ResourceNotFoundException("UsageOverage", "id", overageId));

        if (overage.getStatus() != OverageStatus.PENDING_APPROVAL && overage.getStatus() != OverageStatus.CALCULATED) {
            throw new IllegalStateException("Overage id " + overageId + " cannot be approved from status " + overage.getStatus());
        }

        overage.setStatus(OverageStatus.APPROVED);
        overage.setApprovedBy(approvedBy != null ? approvedBy : "admin");
        overage.setApprovedAt(LocalDateTime.now());
        UsageOverageEntity saved = usageOverageRepository.save(overage);
        log.info("Approved overage id: {} by {}", overageId, approvedBy);

        return toDto(saved);
    }

    @Override
    @Transactional
    public UsageOverageDto invoiceOverage(Long overageId, String actor) {
        UsageOverageEntity overage = usageOverageRepository.findById(overageId)
                .orElseThrow(() -> new ResourceNotFoundException("UsageOverage", "id", overageId));

        if (overage.getStatus() == OverageStatus.INVOICED) {
            log.info("Overage id {} is already invoiced (invoiceId: {})", overageId, overage.getInvoiceId());
            return toDto(overage);
        }

        if (overage.getStatus() != OverageStatus.APPROVED && overage.getStatus() != OverageStatus.CALCULATED) {
            throw new IllegalStateException("Overage id " + overageId + " must be approved before invoicing. Current status: " + overage.getStatus());
        }

        // Generate authoritative invoice through Module 22
        String idempotencyKey = "overage-inv-" + overage.getId();

        InvoiceLineRequestDto lineDto = InvoiceLineRequestDto.builder()
                .lineType("USAGE_OVERAGE")
                .productCode("OVERAGE_" + overage.getMetricKey().toUpperCase())
                .productName("Usage Overage: " + overage.getMetricKey())
                .description("Consumption overage for " + overage.getMetricKey() + " (" + overage.getOverageQuantity() + " units)")
                .quantity(overage.getBillableQuantity().intValue())
                .unitPrice(overage.getUnitPrice())
                .periodStart(LocalDateTime.now().minusMonths(1))
                .periodEnd(LocalDateTime.now())
                .build();

        InvoiceGenerationRequestDto invoiceReq = InvoiceGenerationRequestDto.builder()
                .billingAccountId(overage.getBillingAccountId())
                .subscriptionId(overage.getSubscriptionId())
                .billingEventType("USAGE_OVERAGE")
                .businessEventId("OVERAGE-" + overage.getId())
                .idempotencyKey(idempotencyKey)
                .currency(overage.getCurrency())
                .lines(Collections.singletonList(lineDto))
                .autoFinalize(true)
                .generatePdf(false)
                .build();

        try {
            InvoiceEntity invoice = invoiceOrchestrationService.generateOrGetInvoice(invoiceReq, actor);
            overage.setInvoiceId(invoice.getId());
            overage.setStatus(OverageStatus.INVOICED);

            if (overage.getPeriodSummaryId() != null) {
                periodSummaryRepository.findById(overage.getPeriodSummaryId()).ifPresent(s -> {
                    s.setIsOverageBilled(true);
                    periodSummaryRepository.save(s);
                });
            }

            UsageOverageEntity saved = usageOverageRepository.save(overage);
            log.info("Invoiced overage id: {}, invoiceId: {}", overageId, invoice.getId());
            return toDto(saved);
        } catch (Exception e) {
            log.error("Failed to generate invoice for overage id: {}", overageId, e);
            throw new RuntimeException("Invoice creation failed for overage: " + e.getMessage(), e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public OveragePolicyDto getEffectivePolicy(Long billingAccountId, Long planId, String metricKey) {
        OveragePolicyEntity entity = resolveEffectivePolicyEntity(billingAccountId, planId, metricKey);
        return entity != null ? toPolicyDto(entity) : null;
    }

    @Override
    @Transactional
    public OveragePolicyDto savePolicy(OveragePolicyDto policyDto) {
        if (policyDto == null || policyDto.getMetricKey() == null) {
            throw new IllegalArgumentException("Metric key is required for overage policy");
        }

        String normKey = policyDto.getMetricKey().trim().toLowerCase();
        OveragePolicyEntity entity = policyDto.getId() != null
                ? overagePolicyRepository.findById(policyDto.getId()).orElse(new OveragePolicyEntity())
                : new OveragePolicyEntity();

        entity.setMetricKey(normKey);
        entity.setPlanId(policyDto.getPlanId());
        entity.setPlanCode(policyDto.getPlanCode());
        entity.setBillingAccountId(policyDto.getBillingAccountId());
        entity.setIsOverageEnabled(policyDto.getIsOverageEnabled() != null ? policyDto.getIsOverageEnabled() : false);
        entity.setUnitPrice(policyDto.getUnitPrice() != null ? policyDto.getUnitPrice() : BigDecimal.ZERO);
        entity.setCurrency(policyDto.getCurrency() != null ? policyDto.getCurrency() : "INR");
        entity.setPricingUnit(policyDto.getPricingUnit() != null ? policyDto.getPricingUnit() : "unit");
        entity.setRoundingMode(policyDto.getRoundingMode() != null ? policyDto.getRoundingMode() : "HALF_UP");
        entity.setMinBillableQuantity(policyDto.getMinBillableQuantity() != null ? policyDto.getMinBillableQuantity() : BigDecimal.ONE);
        entity.setMaxChargeCap(policyDto.getMaxChargeCap());
        entity.setRequiresAdminApproval(policyDto.getRequiresAdminApproval() != null ? policyDto.getRequiresAdminApproval() : false);
        entity.setRequiresCustomerAuthorization(policyDto.getRequiresCustomerAuthorization() != null ? policyDto.getRequiresCustomerAuthorization() : false);
        entity.setRolloverEnabled(policyDto.getRolloverEnabled() != null ? policyDto.getRolloverEnabled() : false);
        entity.setMaxRolloverQuantity(policyDto.getMaxRolloverQuantity() != null ? policyDto.getMaxRolloverQuantity() : BigDecimal.ZERO);
        entity.setRolloverExpiryPeriods(policyDto.getRolloverExpiryPeriods() != null ? policyDto.getRolloverExpiryPeriods() : 1);
        entity.setStatus(policyDto.getStatus() != null ? policyDto.getStatus() : "ACTIVE");

        OveragePolicyEntity saved = overagePolicyRepository.save(entity);
        return toPolicyDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UsageOverageDto> getOveragesForAccount(Long billingAccountId, Pageable pageable) {
        return usageOverageRepository.findByBillingAccountId(billingAccountId, pageable).map(this::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UsageOverageDto> getAllOverages(Pageable pageable) {
        return usageOverageRepository.findAll(pageable).map(this::toDto);
    }

    private OveragePolicyEntity resolveEffectivePolicyEntity(Long billingAccountId, Long planId, String metricKey) {
        String normKey = metricKey != null ? metricKey.trim().toLowerCase() : "";
        if (billingAccountId != null) {
            Optional<OveragePolicyEntity> acc = overagePolicyRepository.findAccountOverride(billingAccountId, normKey);
            if (acc.isPresent()) return acc.get();
        }
        if (planId != null) {
            Optional<OveragePolicyEntity> plan = overagePolicyRepository.findPlanPolicy(planId, normKey);
            if (plan.isPresent()) return plan.get();
        }
        return overagePolicyRepository.findDefaultPolicy(normKey).orElse(null);
    }

    private UsageOverageDto toDto(UsageOverageEntity entity) {
        return UsageOverageDto.builder()
                .id(entity.getId())
                .periodSummaryId(entity.getPeriodSummaryId())
                .billingAccountId(entity.getBillingAccountId())
                .subscriptionId(entity.getSubscriptionId())
                .metricKey(entity.getMetricKey())
                .overageQuantity(entity.getOverageQuantity())
                .billableQuantity(entity.getBillableQuantity())
                .unitPrice(entity.getUnitPrice())
                .currency(entity.getCurrency())
                .totalCharge(entity.getTotalCharge())
                .status(entity.getStatus())
                .approvedBy(entity.getApprovedBy())
                .approvedAt(entity.getApprovedAt())
                .invoiceId(entity.getInvoiceId())
                .invoiceLineId(entity.getInvoiceLineId())
                .notes(entity.getNotes())
                .build();
    }

    private OveragePolicyDto toPolicyDto(OveragePolicyEntity entity) {
        return OveragePolicyDto.builder()
                .id(entity.getId())
                .metricKey(entity.getMetricKey())
                .planId(entity.getPlanId())
                .planCode(entity.getPlanCode())
                .billingAccountId(entity.getBillingAccountId())
                .isOverageEnabled(entity.getIsOverageEnabled())
                .unitPrice(entity.getUnitPrice())
                .currency(entity.getCurrency())
                .pricingUnit(entity.getPricingUnit())
                .roundingMode(entity.getRoundingMode())
                .minBillableQuantity(entity.getMinBillableQuantity())
                .maxChargeCap(entity.getMaxChargeCap())
                .requiresAdminApproval(entity.getRequiresAdminApproval())
                .requiresCustomerAuthorization(entity.getRequiresCustomerAuthorization())
                .rolloverEnabled(entity.getRolloverEnabled())
                .maxRolloverQuantity(entity.getMaxRolloverQuantity())
                .rolloverExpiryPeriods(entity.getRolloverExpiryPeriods())
                .status(entity.getStatus())
                .build();
    }
}
