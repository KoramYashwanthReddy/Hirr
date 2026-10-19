package com.hyrrapp.modules.billing.tax.service;

import com.hyrrapp.modules.billing.domain.exception.TaxConfigurationException;
import com.hyrrapp.modules.billing.dto.tax.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class TaxConfigurationServiceImpl implements TaxConfigurationService {

    private final TaxJurisdictionRepository jurisdictionRepository;
    private final TaxRuleRepository ruleRepository;
    private final TaxRuleComponentRepository componentRepository;
    private final TaxCategoryRepository categoryRepository;
    private final TaxProfileRepository profileRepository;
    private final TaxCalculationRecordRepository calculationRecordRepository;
    private final TaxCalculationService calculationService;
    private final BillingOwnershipGuard billingOwnershipGuard;

    @Override
    @Transactional(readOnly = true)
    public List<TaxJurisdictionDto> listJurisdictions() {
        return jurisdictionRepository.findAll().stream()
                .map(this::toJurisdictionDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public TaxJurisdictionDto getJurisdiction(String jurisdictionCode) {
        return jurisdictionRepository.findByJurisdictionCode(jurisdictionCode)
                .map(this::toJurisdictionDto)
                .orElseThrow(() -> new TaxConfigurationException("Tax jurisdiction not found: " + jurisdictionCode));
    }

    @Override
    @Transactional
    public TaxJurisdictionDto createJurisdiction(TaxJurisdictionDto dto, Authentication auth) {
        billingOwnershipGuard.assertPlatformAdmin(auth);

        if (jurisdictionRepository.findByJurisdictionCode(dto.getJurisdictionCode()).isPresent()) {
            throw new TaxConfigurationException("Jurisdiction with code " + dto.getJurisdictionCode() + " already exists");
        }

        TaxJurisdictionEntity entity = TaxJurisdictionEntity.builder()
                .jurisdictionCode(dto.getJurisdictionCode().trim().toUpperCase())
                .countryCode(dto.getCountryCode().trim().toUpperCase())
                .stateRegionCode(dto.getStateRegionCode() != null ? dto.getStateRegionCode().trim().toUpperCase() : null)
                .name(dto.getName().trim())
                .jurisdictionType(dto.getJurisdictionType() != null ? dto.getJurisdictionType() : TaxJurisdictionType.PROVINCIAL)
                .sourcingRule(dto.getSourcingRule() != null ? dto.getSourcingRule() : TaxSourcingRule.DESTINATION)
                .defaultCurrency(dto.getDefaultCurrency() != null ? dto.getDefaultCurrency().trim().toUpperCase() : "INR")
                .reverseChargeSupported(Boolean.TRUE.equals(dto.getReverseChargeSupported()))
                .status(dto.getStatus() != null ? dto.getStatus().trim().toUpperCase() : "ACTIVE")
                .build();

        TaxJurisdictionEntity saved = jurisdictionRepository.save(entity);
        log.info("Super Admin created tax jurisdiction: {}", saved.getJurisdictionCode());
        return toJurisdictionDto(saved);
    }

    @Override
    @Transactional
    public TaxJurisdictionDto updateJurisdiction(Long id, TaxJurisdictionDto dto, Authentication auth) {
        billingOwnershipGuard.assertPlatformAdmin(auth);

        TaxJurisdictionEntity entity = jurisdictionRepository.findById(id)
                .orElseThrow(() -> new TaxConfigurationException("Jurisdiction not found with ID: " + id));

        entity.setName(dto.getName().trim());
        if (dto.getJurisdictionType() != null) entity.setJurisdictionType(dto.getJurisdictionType());
        if (dto.getSourcingRule() != null) entity.setSourcingRule(dto.getSourcingRule());
        if (dto.getDefaultCurrency() != null) entity.setDefaultCurrency(dto.getDefaultCurrency().trim().toUpperCase());
        if (dto.getReverseChargeSupported() != null) entity.setReverseChargeSupported(dto.getReverseChargeSupported());
        if (dto.getStatus() != null) entity.setStatus(dto.getStatus().trim().toUpperCase());

        TaxJurisdictionEntity updated = jurisdictionRepository.save(entity);
        log.info("Super Admin updated tax jurisdiction: {}", updated.getJurisdictionCode());
        return toJurisdictionDto(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaxRuleResponseDto> listRules(String jurisdictionCode, TaxRuleStatus status) {
        List<TaxRuleEntity> rules;
        if (jurisdictionCode != null && !jurisdictionCode.isBlank()) {
            rules = ruleRepository.findByJurisdictionCode(jurisdictionCode.trim().toUpperCase());
        } else if (status != null) {
            rules = ruleRepository.findByStatus(status);
        } else {
            rules = ruleRepository.findAll();
        }

        return rules.stream()
                .filter(r -> status == null || r.getStatus() == status)
                .map(this::toRuleResponseDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public TaxRuleResponseDto getRule(Long id) {
        TaxRuleEntity entity = ruleRepository.findById(id)
                .orElseThrow(() -> new TaxConfigurationException("Tax rule not found with ID: " + id));
        return toRuleResponseDto(entity);
    }

    @Override
    @Transactional
    public TaxRuleResponseDto createRule(TaxRuleRequestDto request, Authentication auth) {
        billingOwnershipGuard.assertPlatformAdmin(auth);

        String ruleId = request.getRuleIdentifier().trim().toUpperCase();
        if (ruleRepository.findByRuleIdentifier(ruleId).isPresent()) {
            throw new TaxConfigurationException("Tax rule with identifier " + ruleId + " already exists");
        }

        jurisdictionRepository.findByJurisdictionCode(request.getJurisdictionCode())
                .orElseThrow(() -> new TaxConfigurationException("Jurisdiction code does not exist: " + request.getJurisdictionCode()));

        categoryRepository.findByCode(request.getCategoryCode())
                .orElseThrow(() -> new TaxConfigurationException("Tax category code does not exist: " + request.getCategoryCode()));

        validateRuleDates(request.getEffectiveFrom(), request.getEffectiveTo());
        validateComponentSum(request.getTotalTaxRate(), request.getComponents());

        TaxRuleEntity entity = TaxRuleEntity.builder()
                .ruleIdentifier(ruleId)
                .jurisdictionCode(request.getJurisdictionCode().trim().toUpperCase())
                .categoryCode(request.getCategoryCode().trim().toUpperCase())
                .version(1)
                .pricingMode(request.getPricingMode() != null ? request.getPricingMode() : TaxPricingMode.TAX_EXCLUSIVE)
                .totalTaxRate(request.getTotalTaxRate().setScale(4, RoundingMode.HALF_UP))
                .roundingMode(request.getRoundingMode() != null ? request.getRoundingMode() : "HALF_UP")
                .effectiveFrom(request.getEffectiveFrom())
                .effectiveTo(request.getEffectiveTo())
                .status(TaxRuleStatus.DRAFT) // All new rules created via API start in DRAFT
                .exemptionEligible(Boolean.TRUE.equals(request.getExemptionEligible()))
                .reverseChargeEligible(Boolean.TRUE.equals(request.getReverseChargeEligible()))
                .priority(request.getPriority() != null ? request.getPriority() : 100)
                .createdBy(auth.getName())
                .publishedBy(null)
                .build();

        TaxRuleEntity saved = ruleRepository.save(entity);

        if (request.getComponents() != null) {
            for (TaxRuleComponentDto compDto : request.getComponents()) {
                TaxRuleComponentEntity comp = TaxRuleComponentEntity.builder()
                        .rule(saved)
                        .componentName(compDto.getComponentName().trim())
                        .rate(compDto.getRate().setScale(4, RoundingMode.HALF_UP))
                        .isCompound(Boolean.TRUE.equals(compDto.getIsCompound()))
                        .calculationOrder(compDto.getCalculationOrder() != null ? compDto.getCalculationOrder() : 1)
                        .build();
                saved.getComponents().add(comp);
            }
            saved = ruleRepository.save(saved);
        }

        log.info("Super Admin created draft tax rule: {}", saved.getRuleIdentifier());
        return toRuleResponseDto(saved);
    }

    @Override
    @Transactional
    public TaxRuleResponseDto publishRule(Long id, Authentication auth) {
        billingOwnershipGuard.assertPlatformAdmin(auth);

        TaxRuleEntity rule = ruleRepository.findById(id)
                .orElseThrow(() -> new TaxConfigurationException("Tax rule not found: " + id));

        if (rule.getStatus() == TaxRuleStatus.RETIRED) {
            throw new TaxConfigurationException("Cannot publish a RETIRED rule. Create a new version instead.");
        }

        // Validate components sum against total rate
        if (rule.getComponents() != null && !rule.getComponents().isEmpty()) {
            BigDecimal compSum = rule.getComponents().stream()
                    .map(TaxRuleComponentEntity::getRate)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (compSum.compareTo(rule.getTotalTaxRate()) != 0) {
                throw new TaxConfigurationException(
                        "Cannot publish rule: sum of components (" + compSum + ") does not match total rate (" + rule.getTotalTaxRate() + ")");
            }
        }

        rule.setStatus(TaxRuleStatus.PUBLISHED);
        rule.setPublishedBy(auth.getName());
        TaxRuleEntity updated = ruleRepository.save(rule);

        log.info("Super Admin published tax rule: {}", updated.getRuleIdentifier());
        return toRuleResponseDto(updated);
    }

    @Override
    @Transactional
    public TaxRuleResponseDto retireRule(Long id, Authentication auth) {
        billingOwnershipGuard.assertPlatformAdmin(auth);

        TaxRuleEntity rule = ruleRepository.findById(id)
                .orElseThrow(() -> new TaxConfigurationException("Tax rule not found: " + id));

        rule.setStatus(TaxRuleStatus.RETIRED);
        rule.setEffectiveTo(LocalDateTime.now());
        TaxRuleEntity updated = ruleRepository.save(rule);

        log.info("Super Admin retired tax rule: {}", updated.getRuleIdentifier());
        return toRuleResponseDto(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public TaxCalculationResultDto simulateCalculation(TaxSimulationRequestDto request) {
        TaxCalculationRequestDto calcRequest = TaxCalculationRequestDto.builder()
                .countryCode(request.getCountryCode())
                .stateRegionCode(request.getStateRegionCode())
                .postalCode(request.getPostalCode())
                .categoryCode(request.getCategoryCode())
                .currency(request.getCurrency())
                .grossAmount(request.getGrossAmount())
                .discountAmount(request.getDiscountAmount())
                .contextType("SIMULATION")
                .transactionDate(request.getSimulationDate() != null ? request.getSimulationDate() : LocalDateTime.now())
                .build();

        return calculationService.previewTax(calcRequest);
    }

    @Override
    @Transactional(readOnly = true)
    public TaxOperationalMetricsDto getOperationalMetrics() {
        List<TaxJurisdictionEntity> jurisdictions = jurisdictionRepository.findAll();
        List<TaxRuleEntity> rules = ruleRepository.findAll();

        long activeJurisdictions = jurisdictions.stream()
                .filter(j -> "ACTIVE".equalsIgnoreCase(j.getStatus()))
                .count();

        long publishedRules = rules.stream().filter(r -> r.getStatus() == TaxRuleStatus.PUBLISHED).count();
        long draftRules = rules.stream().filter(r -> r.getStatus() == TaxRuleStatus.DRAFT).count();
        long retiredRules = rules.stream().filter(r -> r.getStatus() == TaxRuleStatus.RETIRED).count();

        long totalProfiles = profileRepository.count();
        long verifiedB2B = profileRepository.findAll().stream()
                .filter(p -> p.getCustomerClassification() == TaxCustomerClassification.BUSINESS_B2B 
                        && p.getTaxRegistrationStatus() == TaxRegistrationStatus.VERIFIED)
                .count();

        long totalCalculations = calculationRecordRepository.count();

        Map<String, Long> byJurisdiction = new HashMap<>();
        for (TaxJurisdictionEntity j : jurisdictions) {
            byJurisdiction.put(j.getJurisdictionCode(), 
                    rules.stream().filter(r -> r.getJurisdictionCode().equals(j.getJurisdictionCode())).count());
        }

        return TaxOperationalMetricsDto.builder()
                .totalJurisdictions(jurisdictions.size())
                .activeJurisdictions(activeJurisdictions)
                .totalRules(rules.size())
                .publishedRules(publishedRules)
                .draftRules(draftRules)
                .retiredRules(retiredRules)
                .totalTaxProfiles(totalProfiles)
                .verifiedB2BProfiles(verifiedB2B)
                .totalCalculationsRecorded(totalCalculations)
                .calculationsByJurisdiction(byJurisdiction)
                .build();
    }

    private void validateRuleDates(LocalDateTime from, LocalDateTime to) {
        if (from == null) {
            throw new TaxConfigurationException("effectiveFrom date is required");
        }
        if (to != null && to.isBefore(from)) {
            throw new TaxConfigurationException("effectiveTo must be on or after effectiveFrom");
        }
    }

    private void validateComponentSum(BigDecimal totalRate, List<TaxRuleComponentDto> components) {
        if (components != null && !components.isEmpty()) {
            BigDecimal compSum = components.stream()
                    .map(TaxRuleComponentDto::getRate)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (compSum.compareTo(totalRate) != 0) {
                throw new TaxConfigurationException(
                        "Components sum (" + compSum + ") does not equal totalTaxRate (" + totalRate + ")");
            }
        }
    }

    private TaxJurisdictionDto toJurisdictionDto(TaxJurisdictionEntity entity) {
        return TaxJurisdictionDto.builder()
                .id(entity.getId())
                .jurisdictionCode(entity.getJurisdictionCode())
                .countryCode(entity.getCountryCode())
                .stateRegionCode(entity.getStateRegionCode())
                .name(entity.getName())
                .jurisdictionType(entity.getJurisdictionType())
                .sourcingRule(entity.getSourcingRule())
                .defaultCurrency(entity.getDefaultCurrency())
                .reverseChargeSupported(entity.getReverseChargeSupported())
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private TaxRuleResponseDto toRuleResponseDto(TaxRuleEntity entity) {
        List<TaxRuleComponentDto> components = (entity.getComponents() != null)
                ? entity.getComponents().stream().map(c -> TaxRuleComponentDto.builder()
                        .id(c.getId())
                        .componentName(c.getComponentName())
                        .rate(c.getRate())
                        .isCompound(c.getIsCompound())
                        .calculationOrder(c.getCalculationOrder())
                        .build()).collect(Collectors.toList())
                : new ArrayList<>();

        return TaxRuleResponseDto.builder()
                .id(entity.getId())
                .ruleIdentifier(entity.getRuleIdentifier())
                .jurisdictionCode(entity.getJurisdictionCode())
                .categoryCode(entity.getCategoryCode())
                .version(entity.getVersion())
                .pricingMode(entity.getPricingMode())
                .totalTaxRate(entity.getTotalTaxRate())
                .roundingMode(entity.getRoundingMode())
                .effectiveFrom(entity.getEffectiveFrom())
                .effectiveTo(entity.getEffectiveTo())
                .status(entity.getStatus())
                .exemptionEligible(entity.getExemptionEligible())
                .reverseChargeEligible(entity.getReverseChargeEligible())
                .priority(entity.getPriority())
                .createdBy(entity.getCreatedBy())
                .publishedBy(entity.getPublishedBy())
                .components(components)
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
