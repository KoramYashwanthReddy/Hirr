package com.hyrrapp.modules.billing.tax.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.billing.domain.exception.TaxConfigurationException;
import com.hyrrapp.modules.billing.dto.tax.TaxCalculationRequestDto;
import com.hyrrapp.modules.billing.dto.tax.TaxCalculationResultDto;
import com.hyrrapp.modules.billing.dto.tax.TaxComponentBreakdownDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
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
public class TaxCalculationServiceImpl implements TaxCalculationService {

    private final TaxJurisdictionResolutionService jurisdictionResolutionService;
    private final TaxJurisdictionRepository jurisdictionRepository;
    private final TaxCategoryRepository categoryRepository;
    private final TaxRuleRepository ruleRepository;
    private final TaxProfileRepository profileRepository;
    private final TaxCalculationRecordRepository calculationRecordRepository;
    private final ObjectMapper objectMapper;

    private static final BigDecimal HUNDRED = new BigDecimal("100.0000");

    @Override
    @Transactional
    public TaxCalculationResultDto calculateTax(TaxCalculationRequestDto request) {
        TaxCalculationResultDto result = executeCalculation(request);
        persistCalculationRecord(request, result);
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public TaxCalculationResultDto previewTax(TaxCalculationRequestDto request) {
        return executeCalculation(request);
    }

    private TaxCalculationResultDto executeCalculation(TaxCalculationRequestDto request) {
        Objects.requireNonNull(request, "TaxCalculationRequestDto cannot be null");
        BigDecimal grossAmount = (request.getGrossAmount() != null) ? request.getGrossAmount() : BigDecimal.ZERO;
        BigDecimal discountAmount = (request.getDiscountAmount() != null) ? request.getDiscountAmount() : BigDecimal.ZERO;
        LocalDateTime txDate = (request.getTransactionDate() != null) ? request.getTransactionDate() : LocalDateTime.now();
        String currency = (request.getCurrency() != null && !request.getCurrency().isBlank()) ? request.getCurrency().trim().toUpperCase() : "INR";
        String categoryCode = (request.getCategoryCode() != null && !request.getCategoryCode().isBlank()) 
                ? request.getCategoryCode().trim().toUpperCase() 
                : "STANDARD_SERVICES";

        // 1. Calculate taxable base (after discount)
        BigDecimal taxableBase = grossAmount.subtract(discountAmount);
        if (taxableBase.compareTo(BigDecimal.ZERO) < 0) {
            taxableBase = BigDecimal.ZERO;
        }
        taxableBase = taxableBase.setScale(2, RoundingMode.HALF_UP);

        // 2. Resolve Tax Profile if billing account exists
        Optional<TaxProfileEntity> profileOpt = Optional.empty();
        if (request.getBillingAccountId() != null) {
            profileOpt = profileRepository.findByBillingAccountId(request.getBillingAccountId());
        }

        // 3. Resolve Jurisdiction
        String countryCode = request.getCountryCode();
        String stateRegion = request.getStateRegionCode();
        String postalCode = request.getPostalCode();
        if ((countryCode == null || countryCode.isBlank()) && profileOpt.isPresent()) {
            countryCode = profileOpt.get().getCountryCode();
            stateRegion = profileOpt.get().getStateRegionCode();
            postalCode = profileOpt.get().getPostalCode();
        }

        TaxJurisdictionEntity jurisdiction;
        if (countryCode != null && !countryCode.isBlank()) {
            jurisdiction = jurisdictionResolutionService.resolveJurisdiction(countryCode, stateRegion, postalCode);
        } else if (request.getBillingAccountId() != null) {
            jurisdiction = jurisdictionResolutionService.resolveForBillingAccount(request.getBillingAccountId());
        } else {
            jurisdiction = jurisdictionResolutionService.resolveJurisdiction("IN", "TG", null);
        }

        // 4. Check Tax Category
        Optional<TaxCategoryEntity> categoryOpt = categoryRepository.findByCode(categoryCode);
        boolean isTaxableCategory = categoryOpt.map(TaxCategoryEntity::getIsTaxable).orElse(true);

        // 5. Check Customer Exemption
        boolean isExempt = false;
        String exemptionReason = null;
        if (profileOpt.isPresent()) {
            TaxProfileEntity profile = profileOpt.get();
            if (profile.getTaxRegistrationStatus() == TaxRegistrationStatus.EXEMPT) {
                isExempt = true;
                String certPrefix = (profile.getExemptionCertificateNumber() != null && !profile.getExemptionCertificateNumber().isBlank())
                        ? "Certificate #" + profile.getExemptionCertificateNumber() + ": "
                        : "";
                exemptionReason = certPrefix + ((profile.getExemptionReason() != null) ? profile.getExemptionReason() : "Statutory tax exemption verified");
            } else if (profile.getExemptionCertificateNumber() != null && !profile.getExemptionCertificateNumber().isBlank()) {
                if (profile.getExemptionExpiresAt() == null || profile.getExemptionExpiresAt().isAfter(txDate)) {
                    isExempt = true;
                    exemptionReason = "Certificate #" + profile.getExemptionCertificateNumber() + 
                            (profile.getExemptionReason() != null ? ": " + profile.getExemptionReason() : "");
                }
            }
        }

        // 6. Find effective published Tax Rule
        List<TaxRuleEntity> effectiveRules = ruleRepository.findEffectiveRules(
                jurisdiction.getJurisdictionCode(), categoryCode, TaxRuleStatus.PUBLISHED, txDate);

        if (effectiveRules.isEmpty()) {
            // Check fallback category STANDARD_SERVICES if current is not standard
            if (!"STANDARD_SERVICES".equalsIgnoreCase(categoryCode)) {
                effectiveRules = ruleRepository.findEffectiveRules(
                        jurisdiction.getJurisdictionCode(), "STANDARD_SERVICES", TaxRuleStatus.PUBLISHED, txDate);
            }
        }

        TaxRuleEntity rule = null;
        if (!effectiveRules.isEmpty()) {
            rule = effectiveRules.get(0);
        } else {
            // If no rule found, check if ZERO rate rule exists in GLOBAL_DEFAULT or create zero-rate fallthrough
            log.warn("No active tax rule for jurisdiction={} and category={}, using zero-rate fallback",
                    jurisdiction.getJurisdictionCode(), categoryCode);
        }

        // 7. Check B2B Reverse Charge eligibility
        boolean isReverseCharge = false;
        if (rule != null && Boolean.TRUE.equals(rule.getReverseChargeEligible()) && Boolean.TRUE.equals(jurisdiction.getReverseChargeSupported())) {
            if (profileOpt.isPresent()) {
                TaxProfileEntity profile = profileOpt.get();
                if (profile.getCustomerClassification() == TaxCustomerClassification.BUSINESS_B2B 
                        && profile.getTaxId() != null && !profile.getTaxId().isBlank()
                        && profile.getTaxRegistrationStatus() != TaxRegistrationStatus.REJECTED) {
                    isReverseCharge = true;
                }
            }
        }

        // 8. Financial Calculation
        TaxPricingMode pricingMode = (rule != null) ? rule.getPricingMode() : TaxPricingMode.TAX_EXCLUSIVE;
        BigDecimal totalTaxRate = (rule != null) ? rule.getTotalTaxRate() : BigDecimal.ZERO;
        if (!isTaxableCategory) {
            totalTaxRate = BigDecimal.ZERO;
        }

        BigDecimal calculatedTaxAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal effectiveTaxableAmount = taxableBase;
        BigDecimal finalTotal = taxableBase;
        List<TaxComponentBreakdownDto> componentBreakdowns = new ArrayList<>();

        if (isExempt || isReverseCharge || totalTaxRate.compareTo(BigDecimal.ZERO) == 0) {
            // 0 tax applied
            calculatedTaxAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            effectiveTaxableAmount = taxableBase;
            finalTotal = taxableBase;
            if (rule != null && rule.getComponents() != null) {
                for (TaxRuleComponentEntity comp : rule.getComponents()) {
                    componentBreakdowns.add(TaxComponentBreakdownDto.builder()
                            .componentName(comp.getComponentName())
                            .rate(comp.getRate())
                            .taxAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                            .isCompound(comp.getIsCompound())
                            .calculationOrder(comp.getCalculationOrder())
                            .build());
                }
            }
        } else if (pricingMode == TaxPricingMode.TAX_INCLUSIVE) {
            // Tax-Inclusive pricing: Total payable is fixed to taxableBase; extract tax
            // Tax = taxableBase * totalTaxRate / (100 + totalTaxRate)
            BigDecimal rateFraction = totalTaxRate.divide(HUNDRED.add(totalTaxRate), 8, RoundingMode.HALF_UP);
            calculatedTaxAmount = taxableBase.multiply(rateFraction).setScale(2, RoundingMode.HALF_UP);
            effectiveTaxableAmount = taxableBase.subtract(calculatedTaxAmount).setScale(2, RoundingMode.HALF_UP);
            finalTotal = taxableBase; // Total charged is inclusive amount

            // Allocate across components proportionally
            if (rule.getComponents() != null && !rule.getComponents().isEmpty() && totalTaxRate.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal remainingTax = calculatedTaxAmount;
                for (int i = 0; i < rule.getComponents().size(); i++) {
                    TaxRuleComponentEntity comp = rule.getComponents().get(i);
                    BigDecimal compTax;
                    if (i == rule.getComponents().size() - 1) {
                        compTax = remainingTax;
                    } else {
                        BigDecimal proportion = comp.getRate().divide(totalTaxRate, 8, RoundingMode.HALF_UP);
                        compTax = calculatedTaxAmount.multiply(proportion).setScale(2, RoundingMode.HALF_UP);
                        remainingTax = remainingTax.subtract(compTax);
                    }
                    componentBreakdowns.add(TaxComponentBreakdownDto.builder()
                            .componentName(comp.getComponentName())
                            .rate(comp.getRate())
                            .taxAmount(compTax)
                            .isCompound(comp.getIsCompound())
                            .calculationOrder(comp.getCalculationOrder())
                            .build());
                }
            }
        } else {
            // Tax-Exclusive pricing: Calculate tax on taxableBase
            if (rule != null && rule.getComponents() != null && !rule.getComponents().isEmpty()) {
                BigDecimal cumulativeTax = BigDecimal.ZERO;
                for (TaxRuleComponentEntity comp : rule.getComponents()) {
                    BigDecimal baseForComponent = Boolean.TRUE.equals(comp.getIsCompound())
                            ? taxableBase.add(cumulativeTax)
                            : taxableBase;
                    BigDecimal compRateFraction = comp.getRate().divide(HUNDRED, 8, RoundingMode.HALF_UP);
                    BigDecimal compTax = baseForComponent.multiply(compRateFraction).setScale(2, RoundingMode.HALF_UP);
                    cumulativeTax = cumulativeTax.add(compTax);

                    componentBreakdowns.add(TaxComponentBreakdownDto.builder()
                            .componentName(comp.getComponentName())
                            .rate(comp.getRate())
                            .taxAmount(compTax)
                            .isCompound(comp.getIsCompound())
                            .calculationOrder(comp.getCalculationOrder())
                            .build());
                }
                calculatedTaxAmount = cumulativeTax.setScale(2, RoundingMode.HALF_UP);
            } else {
                BigDecimal rateFraction = totalTaxRate.divide(HUNDRED, 8, RoundingMode.HALF_UP);
                calculatedTaxAmount = taxableBase.multiply(rateFraction).setScale(2, RoundingMode.HALF_UP);
            }

            effectiveTaxableAmount = taxableBase;
            finalTotal = taxableBase.add(calculatedTaxAmount).setScale(2, RoundingMode.HALF_UP);
        }

        String provenance = "Jurisdiction: " + jurisdiction.getJurisdictionCode() + " (" + jurisdiction.getName() + ")" +
                (rule != null ? " | Rule: " + rule.getRuleIdentifier() + " v" + rule.getVersion() : "") +
                " | Pricing: " + pricingMode.name() +
                (isReverseCharge ? " | REVERSE CHARGE APPLIED" : "") +
                (isExempt ? " | EXEMPTION APPLIED: " + exemptionReason : "");

        return TaxCalculationResultDto.builder()
                .calculationReference("TAX-CALC-" + UUID.randomUUID().toString().substring(0, 13).toUpperCase())
                .jurisdictionCode(jurisdiction.getJurisdictionCode())
                .jurisdictionName(jurisdiction.getName())
                .categoryCode(categoryCode)
                .ruleIdentifier(rule != null ? rule.getRuleIdentifier() : "DEFAULT_FALLBACK")
                .ruleVersion(rule != null ? rule.getVersion() : 1)
                .pricingMode(pricingMode)
                .currency(currency)
                .grossAmount(grossAmount.setScale(2, RoundingMode.HALF_UP))
                .discountAmount(discountAmount.setScale(2, RoundingMode.HALF_UP))
                .taxableAmount(effectiveTaxableAmount)
                .effectiveTaxRate(totalTaxRate.setScale(4, RoundingMode.HALF_UP))
                .totalTaxAmount(calculatedTaxAmount)
                .finalTotalAmount(finalTotal)
                .isReverseCharge(isReverseCharge)
                .isExempt(isExempt)
                .exemptionReason(exemptionReason)
                .components(componentBreakdowns)
                .provenanceNotes(provenance)
                .calculatedAt(LocalDateTime.now())
                .build();
    }

    private void persistCalculationRecord(TaxCalculationRequestDto request, TaxCalculationResultDto result) {
        try {
            String componentsJson = objectMapper.writeValueAsString(result.getComponents());
            TaxCalculationRecordEntity record = TaxCalculationRecordEntity.builder()
                    .calculationReference(result.getCalculationReference())
                    .contextType(request.getContextType() != null ? request.getContextType() : "TRANSACTION")
                    .contextReferenceId(request.getContextReferenceId())
                    .billingAccountId(request.getBillingAccountId())
                    .jurisdictionCode(result.getJurisdictionCode())
                    .categoryCode(result.getCategoryCode())
                    .ruleIdentifier(result.getRuleIdentifier())
                    .ruleVersion(result.getRuleVersion())
                    .pricingMode(result.getPricingMode() != null ? result.getPricingMode().name() : "TAX_EXCLUSIVE")
                    .currency(result.getCurrency())
                    .grossAmount(result.getGrossAmount())
                    .discountAmount(result.getDiscountAmount())
                    .taxableAmount(result.getTaxableAmount())
                    .effectiveTaxRate(result.getEffectiveTaxRate())
                    .totalTaxAmount(result.getTotalTaxAmount())
                    .finalTotalAmount(result.getFinalTotalAmount())
                    .isReverseCharge(result.getIsReverseCharge())
                    .isExempt(result.getIsExempt())
                    .componentsBreakdownJson(componentsJson)
                    .calculationProvenanceNotes(result.getProvenanceNotes())
                    .build();

            calculationRecordRepository.save(record);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize components breakdown for tax calculation record: {}", result.getCalculationReference(), e);
        }
    }
}
