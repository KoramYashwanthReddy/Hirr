package com.hyrrapp.modules.billing.contract.service;

import com.hyrrapp.modules.billing.contract.domain.ContractDiscountType;
import com.hyrrapp.modules.billing.contract.domain.ContractRenewalPolicy;
import com.hyrrapp.modules.billing.contract.dto.ContractPricingBreakdownDto;
import com.hyrrapp.modules.billing.contract.dto.ContractRenewalPreviewDto;
import com.hyrrapp.modules.billing.contract.entity.ContractVersionEntity;
import com.hyrrapp.modules.billing.contract.entity.EnterpriseContractEntity;
import com.hyrrapp.modules.billing.contract.exception.ContractNotFoundException;
import com.hyrrapp.modules.billing.contract.repository.ContractVersionRepository;
import com.hyrrapp.modules.billing.contract.repository.EnterpriseContractRepository;
import com.hyrrapp.modules.billing.domain.model.PlanPriceSnapshot;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.service.PricingEngineService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class EnterpriseContractPricingServiceImpl implements EnterpriseContractPricingService {

    public static final BigDecimal DEFAULT_TAX_RATE = new BigDecimal("0.18"); // 18% GST standard
    public static final int MONEY_SCALE = 2;
    public static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_UP;

    private final EnterpriseContractRepository contractRepository;
    private final ContractVersionRepository versionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final PricingEngineService pricingEngineService;
    private final CompanyRepository companyRepository;

    @Override
    @Transactional(readOnly = true)
    public ContractPricingBreakdownDto resolveContractPricing(
            Long companyId,
            Long planId,
            Integer seatCount,
            String currency,
            BillingInterval interval,
            LocalDateTime evaluationTime) {

        LocalDateTime evalTime = evaluationTime != null ? evaluationTime : LocalDateTime.now();
        String targetCurrency = (currency != null && !currency.isBlank()) ? currency.trim().toUpperCase() : "INR";
        BillingInterval targetInterval = interval != null ? interval : BillingInterval.ANNUAL;

        // 1. Look for active, effective enterprise contracts for this company
        List<EnterpriseContractEntity> contracts = contractRepository.findActiveEffectiveContracts(companyId, evalTime);

        EnterpriseContractEntity matchingContract = null;
        for (EnterpriseContractEntity c : contracts) {
            // Must match currency & plan (if specified)
            boolean currencyMatch = Objects.equals(c.getCurrency(), targetCurrency);
            boolean planMatch = (planId == null) || Objects.equals(c.getPlanId(), planId);

            if (currencyMatch && planMatch) {
                matchingContract = c;
                break;
            }
        }

        // 2. If contract found and active, calculate authoritative contract pricing
        if (matchingContract != null) {
            log.info("CONTRACT PRICING RESOLVED: Company #{} matches Contract {} (ID #{})",
                    companyId, matchingContract.getContractNumber(), matchingContract.getId());
            return buildBreakdownFromContract(matchingContract, seatCount, evalTime);
        }

        // 3. Fallback: Standard plan price
        log.info("STANDARD PRICING FALLBACK: No active contract for company #{}, resolving standard plan #{}",
                companyId, planId);
        return buildStandardPlanBreakdown(planId, seatCount, targetCurrency, targetInterval, evalTime);
    }

    @Override
    @Transactional(readOnly = true)
    public ContractPricingBreakdownDto calculatePricingForContract(
            Long contractId,
            Integer seatCount,
            LocalDateTime evaluationTime) {

        EnterpriseContractEntity contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new ContractNotFoundException(contractId));

        LocalDateTime evalTime = evaluationTime != null ? evaluationTime : LocalDateTime.now();
        return buildBreakdownFromContract(contract, seatCount, evalTime);
    }

    @Override
    @Transactional(readOnly = true)
    public ContractRenewalPreviewDto previewRenewal(Long contractId) {
        EnterpriseContractEntity contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new ContractNotFoundException(contractId));

        String companyName = companyRepository.findById(contract.getCompanyId())
                .map(Company::getName)
                .orElse("Company #" + contract.getCompanyId());

        LocalDateTime projectedStart = contract.getEndDate();
        LocalDateTime projectedEnd = calculateNextEndDate(projectedStart, contract.getBillingInterval());

        boolean eligibleForAuto = contract.getRenewalPolicy() == ContractRenewalPolicy.AUTO_RENEW
                && contract.getStatus().isEffectiveForPricing();

        return ContractRenewalPreviewDto.builder()
                .contractId(contract.getId())
                .contractNumber(contract.getContractNumber())
                .companyId(contract.getCompanyId())
                .companyName(companyName)
                .currentStartDate(contract.getStartDate())
                .currentEndDate(contract.getEndDate())
                .projectedRenewalStartDate(projectedStart)
                .projectedRenewalEndDate(projectedEnd)
                .renewalPolicy(contract.getRenewalPolicy())
                .billingInterval(contract.getBillingInterval())
                .currency(contract.getCurrency())
                .currentPrice(contract.getNegotiatedPrice())
                .renewalPrice(contract.getNegotiatedPrice())
                .committedSeats(contract.getCommittedSeats())
                .additionalSeatPrice(contract.getAdditionalSeatPrice())
                .eligibleForAutoRenewal(eligibleForAuto)
                .termsSummary(String.format("Renewal for %s under %s policy at %s %s/%s with %d committed seats.",
                        companyName, contract.getRenewalPolicy(), contract.getCurrency(),
                        contract.getNegotiatedPrice().toPlainString(), contract.getBillingInterval(),
                        contract.getCommittedSeats()))
                .build();
    }

    private ContractPricingBreakdownDto buildBreakdownFromContract(
            EnterpriseContractEntity contract,
            Integer seatCount,
            LocalDateTime evalTime) {

        // Check if there is an active version snapshot
        ContractVersionEntity versionEntity = null;
        if (contract.getActiveVersionId() != null) {
            versionEntity = versionRepository.findById(contract.getActiveVersionId()).orElse(null);
        }
        if (versionEntity == null) {
            List<ContractVersionEntity> versions = versionRepository.findEffectiveVersions(contract.getId(), evalTime);
            if (!versions.isEmpty()) {
                versionEntity = versions.get(0);
            }
        }

        BigDecimal basePrice = (versionEntity != null) ? versionEntity.getNegotiatedPrice() : contract.getNegotiatedPrice();
        Integer committedSeats = (versionEntity != null) ? versionEntity.getCommittedSeats() : contract.getCommittedSeats();
        BigDecimal addSeatRate = (versionEntity != null) ? versionEntity.getAdditionalSeatPrice() : contract.getAdditionalSeatPrice();
        ContractDiscountType discountType = (versionEntity != null) ? versionEntity.getDiscountType() : contract.getDiscountType();
        BigDecimal discountVal = (versionEntity != null) ? versionEntity.getDiscountValue() : contract.getDiscountValue();
        Long planId = (versionEntity != null) ? versionEntity.getPlanId() : contract.getPlanId();

        if (committedSeats == null || committedSeats < 1) committedSeats = 1;
        if (addSeatRate == null) addSeatRate = BigDecimal.ZERO;
        if (discountType == null) discountType = ContractDiscountType.NONE;
        if (discountVal == null) discountVal = BigDecimal.ZERO;

        int requestedSeats = (seatCount != null && seatCount > 0) ? seatCount : committedSeats;
        // If requested seats is lower than committed minimum, contract enforces committed seats minimum
        if (requestedSeats < committedSeats) {
            requestedSeats = committedSeats;
        }

        int additionalSeats = Math.max(0, requestedSeats - committedSeats);
        BigDecimal additionalSeatsTotal = addSeatRate.multiply(BigDecimal.valueOf(additionalSeats))
                .setScale(MONEY_SCALE, ROUNDING_MODE);

        BigDecimal subtotal = basePrice.add(additionalSeatsTotal).setScale(MONEY_SCALE, ROUNDING_MODE);

        BigDecimal discountAmount = BigDecimal.ZERO.setScale(MONEY_SCALE, ROUNDING_MODE);
        if (discountType == ContractDiscountType.PERCENTAGE && discountVal.compareTo(BigDecimal.ZERO) > 0) {
            discountAmount = subtotal.multiply(discountVal)
                    .divide(BigDecimal.valueOf(100), MONEY_SCALE, ROUNDING_MODE);
        } else if (discountType == ContractDiscountType.FIXED_AMOUNT && discountVal.compareTo(BigDecimal.ZERO) > 0) {
            discountAmount = discountVal.min(subtotal).setScale(MONEY_SCALE, ROUNDING_MODE);
        }

        BigDecimal preTaxTotal = subtotal.subtract(discountAmount).max(BigDecimal.ZERO).setScale(MONEY_SCALE, ROUNDING_MODE);

        // Standard plan comparison
        BigDecimal standardPlanPrice = null;
        String planName = contract.getCustomPlanName();
        String planCode = null;
        if (planId != null) {
            Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(planId);
            if (planOpt.isPresent()) {
                SubscriptionPlanEntity p = planOpt.get();
                if (planName == null || planName.isBlank()) {
                    planName = p.getName();
                }
                planCode = p.getCode();
                try {
                    PlanPriceSnapshot stdSnapshot = pricingEngineService.resolvePrice(
                            planId, evalTime, contract.getCurrency(), contract.getBillingInterval());
                    if (stdSnapshot != null && stdSnapshot.getMoney() != null && stdSnapshot.getMoney().getAmount() != null) {
                        standardPlanPrice = stdSnapshot.getMoney().getAmount();
                    }
                } catch (Exception ex) {
                    standardPlanPrice = p.getPrice();
                }
            }
        }

        BigDecimal taxAmount = preTaxTotal.multiply(DEFAULT_TAX_RATE).setScale(MONEY_SCALE, ROUNDING_MODE);
        BigDecimal finalPayable = preTaxTotal.add(taxAmount).setScale(MONEY_SCALE, ROUNDING_MODE);

        String explanation = String.format("Enterprise Contract %s: Negotiated base %s %s covers %d seats. %d additional seats @ %s = %s. Discount: %s. Pre-tax: %s. Tax (18%%): %s. Total: %s %s.",
                contract.getContractNumber(),
                contract.getCurrency(), basePrice.toPlainString(), committedSeats,
                additionalSeats, addSeatRate.toPlainString(), additionalSeatsTotal.toPlainString(),
                discountAmount.toPlainString(), preTaxTotal.toPlainString(), taxAmount.toPlainString(),
                contract.getCurrency(), finalPayable.toPlainString());

        return ContractPricingBreakdownDto.builder()
                .contractPriceApplied(true)
                .contractId(contract.getId())
                .contractNumber(contract.getContractNumber())
                .contractVersionId(versionEntity != null ? versionEntity.getId() : null)
                .contractVersionNumber(versionEntity != null ? versionEntity.getVersionNumber() : contract.getCurrentVersionNumber())
                .planId(planId)
                .planName(planName)
                .planCode(planCode)
                .billingInterval(contract.getBillingInterval())
                .currency(contract.getCurrency())
                .standardPlanPrice(standardPlanPrice)
                .negotiatedBasePrice(basePrice)
                .committedSeats(committedSeats)
                .requestedSeats(requestedSeats)
                .additionalSeats(additionalSeats)
                .additionalSeatPrice(addSeatRate)
                .additionalSeatsTotal(additionalSeatsTotal)
                .subtotalBeforeDiscount(subtotal)
                .discountType(discountType)
                .discountValue(discountVal)
                .discountAmount(discountAmount)
                .preTaxTotal(preTaxTotal)
                .taxRate(DEFAULT_TAX_RATE)
                .taxAmount(taxAmount)
                .finalPayableAmount(finalPayable)
                .pricingExplanation(explanation)
                .build();
    }

    private ContractPricingBreakdownDto buildStandardPlanBreakdown(
            Long planId,
            Integer seatCount,
            String currency,
            BillingInterval interval,
            LocalDateTime evalTime) {

        SubscriptionPlanEntity plan = planRepository.findById(planId)
                .orElseThrow(() -> new IllegalArgumentException("Plan not found: " + planId));

        PlanPriceSnapshot snapshot = pricingEngineService.resolvePrice(planId, evalTime, currency, interval);
        BigDecimal basePrice = snapshot.getMoney().getAmount().setScale(MONEY_SCALE, ROUNDING_MODE);

        int seats = (seatCount != null && seatCount > 0) ? seatCount : 1;
        BigDecimal subtotal = basePrice.multiply(BigDecimal.valueOf(seats)).setScale(MONEY_SCALE, ROUNDING_MODE);
        BigDecimal taxAmount = subtotal.multiply(DEFAULT_TAX_RATE).setScale(MONEY_SCALE, ROUNDING_MODE);
        BigDecimal finalPayable = subtotal.add(taxAmount).setScale(MONEY_SCALE, ROUNDING_MODE);

        String explanation = String.format("Standard Plan %s: %s %s/%s for %d seats. Tax (18%%): %s. Total: %s %s.",
                plan.getName(), currency, basePrice.toPlainString(), interval,
                seats, taxAmount.toPlainString(), currency, finalPayable.toPlainString());

        return ContractPricingBreakdownDto.builder()
                .contractPriceApplied(false)
                .planId(plan.getId())
                .planName(plan.getName())
                .planCode(plan.getCode())
                .billingInterval(interval)
                .currency(currency)
                .standardPlanPrice(basePrice)
                .negotiatedBasePrice(null)
                .committedSeats(1)
                .requestedSeats(seats)
                .additionalSeats(0)
                .additionalSeatPrice(BigDecimal.ZERO)
                .additionalSeatsTotal(BigDecimal.ZERO)
                .subtotalBeforeDiscount(subtotal)
                .discountType(ContractDiscountType.NONE)
                .discountValue(BigDecimal.ZERO)
                .discountAmount(BigDecimal.ZERO)
                .preTaxTotal(subtotal)
                .taxRate(DEFAULT_TAX_RATE)
                .taxAmount(taxAmount)
                .finalPayableAmount(finalPayable)
                .pricingExplanation(explanation)
                .build();
    }

    private LocalDateTime calculateNextEndDate(LocalDateTime start, BillingInterval interval) {
        if (start == null) start = LocalDateTime.now();
        if (interval == null) interval = BillingInterval.ANNUAL;
        return switch (interval) {
            case MONTHLY -> start.plusMonths(1);
            case QUARTERLY -> start.plusMonths(3);
            case SEMI_ANNUAL -> start.plusMonths(6);
            case ANNUAL -> start.plusYears(1);
            default -> start.plusYears(1);
        };
    }
}
