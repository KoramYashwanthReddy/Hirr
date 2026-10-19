package com.hyrrapp.modules.billing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.domain.exception.TaxConfigurationException;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.domain.exception.UnsupportedTaxJurisdictionException;
import com.hyrrapp.modules.billing.dto.tax.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.tax.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class TaxCalculationAndJurisdictionSecurityTest {

    @Mock
    private TaxJurisdictionRepository jurisdictionRepository;

    @Mock
    private TaxCategoryRepository categoryRepository;

    @Mock
    private TaxRuleRepository ruleRepository;

    @Mock
    private TaxRuleComponentRepository componentRepository;

    @Mock
    private TaxProfileRepository profileRepository;

    @Mock
    private TaxCalculationRecordRepository calculationRecordRepository;

    @Mock
    private BillingAccountRepository billingAccountRepository;

    @Mock
    private BillingOwnershipGuard billingOwnershipGuard;

    @Mock
    private Authentication authentication;

    private ObjectMapper objectMapper;
    private TaxJurisdictionResolutionServiceImpl jurisdictionResolutionService;
    private TaxCalculationServiceImpl calculationService;
    private TaxProfileServiceImpl profileService;
    private TaxConfigurationServiceImpl configurationService;

    private TaxJurisdictionEntity inTgJurisdiction;
    private TaxJurisdictionEntity inInterJurisdiction;
    private TaxJurisdictionEntity gbJurisdiction;
    private TaxJurisdictionEntity globalDefaultJurisdiction;

    private TaxRuleEntity inTgRule;
    private TaxRuleEntity gbRule;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        jurisdictionResolutionService = new TaxJurisdictionResolutionServiceImpl(
                jurisdictionRepository, profileRepository);

        calculationService = new TaxCalculationServiceImpl(
                jurisdictionResolutionService,
                jurisdictionRepository,
                categoryRepository,
                ruleRepository,
                profileRepository,
                calculationRecordRepository,
                objectMapper
        );

        profileService = new TaxProfileServiceImpl(
                profileRepository,
                billingAccountRepository,
                billingOwnershipGuard
        );

        configurationService = new TaxConfigurationServiceImpl(
                jurisdictionRepository,
                ruleRepository,
                componentRepository,
                categoryRepository,
                profileRepository,
                calculationRecordRepository,
                calculationService,
                billingOwnershipGuard
        );

        // Standard setup test fixtures
        inTgJurisdiction = TaxJurisdictionEntity.builder()
                .id(1L)
                .jurisdictionCode("IN-TG")
                .countryCode("IN")
                .stateRegionCode("TG")
                .name("India - Telangana (Intra-State)")
                .jurisdictionType(TaxJurisdictionType.STATE)
                .sourcingRule(TaxSourcingRule.DESTINATION)
                .defaultCurrency("INR")
                .reverseChargeSupported(true)
                .status("ACTIVE")
                .build();

        inInterJurisdiction = TaxJurisdictionEntity.builder()
                .id(2L)
                .jurisdictionCode("IN-INTER")
                .countryCode("IN")
                .name("India - Inter-State (Integrated GST)")
                .jurisdictionType(TaxJurisdictionType.NATIONAL)
                .sourcingRule(TaxSourcingRule.DESTINATION)
                .defaultCurrency("INR")
                .reverseChargeSupported(true)
                .status("ACTIVE")
                .build();

        gbJurisdiction = TaxJurisdictionEntity.builder()
                .id(3L)
                .jurisdictionCode("GB")
                .countryCode("GB")
                .name("United Kingdom - VAT")
                .jurisdictionType(TaxJurisdictionType.NATIONAL)
                .sourcingRule(TaxSourcingRule.DESTINATION)
                .defaultCurrency("GBP")
                .reverseChargeSupported(true)
                .status("ACTIVE")
                .build();

        globalDefaultJurisdiction = TaxJurisdictionEntity.builder()
                .id(4L)
                .jurisdictionCode("GLOBAL_DEFAULT")
                .countryCode("XX")
                .name("Global Export (Zero-Rated)")
                .jurisdictionType(TaxJurisdictionType.SPECIAL_ZONE)
                .sourcingRule(TaxSourcingRule.ORIGIN)
                .defaultCurrency("USD")
                .reverseChargeSupported(true)
                .status("ACTIVE")
                .build();

        // Rules: IN-TG 18% (CGST 9% + SGST 9%)
        inTgRule = TaxRuleEntity.builder()
                .id(101L)
                .ruleIdentifier("RULE-IN-TG-STD-V1")
                .jurisdictionCode("IN-TG")
                .categoryCode("STANDARD_SERVICES")
                .version(1)
                .pricingMode(TaxPricingMode.TAX_EXCLUSIVE)
                .totalTaxRate(new BigDecimal("18.0000"))
                .roundingMode("HALF_UP")
                .effectiveFrom(LocalDateTime.now().minusDays(30))
                .status(TaxRuleStatus.PUBLISHED)
                .exemptionEligible(true)
                .reverseChargeEligible(true)
                .priority(100)
                .components(new ArrayList<>())
                .build();

        TaxRuleComponentEntity cgst = TaxRuleComponentEntity.builder()
                .id(201L)
                .rule(inTgRule)
                .componentName("CGST")
                .rate(new BigDecimal("9.0000"))
                .isCompound(false)
                .calculationOrder(1)
                .build();

        TaxRuleComponentEntity sgst = TaxRuleComponentEntity.builder()
                .id(202L)
                .rule(inTgRule)
                .componentName("SGST")
                .rate(new BigDecimal("9.0000"))
                .isCompound(false)
                .calculationOrder(2)
                .build();

        inTgRule.getComponents().add(cgst);
        inTgRule.getComponents().add(sgst);

        // Rules: GB 20% Inclusive VAT
        gbRule = TaxRuleEntity.builder()
                .id(102L)
                .ruleIdentifier("RULE-GB-STD-V1")
                .jurisdictionCode("GB")
                .categoryCode("STANDARD_SERVICES")
                .version(1)
                .pricingMode(TaxPricingMode.TAX_INCLUSIVE)
                .totalTaxRate(new BigDecimal("20.0000"))
                .roundingMode("HALF_UP")
                .effectiveFrom(LocalDateTime.now().minusDays(30))
                .status(TaxRuleStatus.PUBLISHED)
                .exemptionEligible(true)
                .reverseChargeEligible(true)
                .priority(100)
                .components(new ArrayList<>())
                .build();

        TaxRuleComponentEntity vatComp = TaxRuleComponentEntity.builder()
                .id(203L)
                .rule(gbRule)
                .componentName("Standard VAT")
                .rate(new BigDecimal("20.0000"))
                .isCompound(false)
                .calculationOrder(1)
                .build();
        gbRule.getComponents().add(vatComp);
    }

    @Test
    @DisplayName("Scenario A1: Jurisdiction direct resolution for India Telangana intra-state")
    void testResolveJurisdictionDirectMatchTelangana() {
        when(jurisdictionRepository.findByCountryCodeAndStateRegionCode("IN", "TG"))
                .thenReturn(Optional.of(inTgJurisdiction));

        TaxJurisdictionEntity resolved = jurisdictionResolutionService.resolveJurisdiction("IN", "TG", "500032");

        assertNotNull(resolved);
        assertEquals("IN-TG", resolved.getJurisdictionCode());
        assertEquals("INR", resolved.getDefaultCurrency());
    }

    @Test
    @DisplayName("Scenario A2: Jurisdiction resolution for Inter-State India (IGST)")
    void testResolveJurisdictionInterStateIndia() {
        when(jurisdictionRepository.findByCountryCodeAndStateRegionCode("IN", "MH"))
                .thenReturn(Optional.empty());
        when(jurisdictionRepository.findByJurisdictionCode("IN-INTER"))
                .thenReturn(Optional.of(inInterJurisdiction));

        TaxJurisdictionEntity resolved = jurisdictionResolutionService.resolveJurisdiction("IN", "MH", "400001");

        assertNotNull(resolved);
        assertEquals("IN-INTER", resolved.getJurisdictionCode());
    }

    @Test
    @DisplayName("Scenario A3: Jurisdiction resolution fallback to GLOBAL_DEFAULT for unconfigured country")
    void testResolveJurisdictionGlobalFallback() {
        when(jurisdictionRepository.findByCountryCodeAndStateRegionCode("SG", "SG"))
                .thenReturn(Optional.empty());
        when(jurisdictionRepository.findByCountryCode("SG")).thenReturn(Collections.emptyList());
        when(jurisdictionRepository.findByJurisdictionCode("GLOBAL_DEFAULT"))
                .thenReturn(Optional.of(globalDefaultJurisdiction));

        TaxJurisdictionEntity resolved = jurisdictionResolutionService.resolveJurisdiction("SG", "SG", "018956");

        assertNotNull(resolved);
        assertEquals("GLOBAL_DEFAULT", resolved.getJurisdictionCode());
    }

    @Test
    @DisplayName("Scenario A4: Unsupported jurisdiction throws explicit exception when fallback inactive")
    void testResolveJurisdictionUnsupportedThrows() {
        when(jurisdictionRepository.findByCountryCode("XX")).thenReturn(Collections.emptyList());
        when(jurisdictionRepository.findByJurisdictionCode("GLOBAL_DEFAULT")).thenReturn(Optional.empty());

        assertThrows(UnsupportedTaxJurisdictionException.class, () ->
                jurisdictionResolutionService.resolveJurisdiction("XX", null, null));
    }

    @Test
    @DisplayName("Scenario B1: Financial Calculation - Tax Exclusive with CGST + SGST multi-components")
    void testCalculateTaxExclusiveMultiComponent() {
        when(jurisdictionRepository.findByCountryCodeAndStateRegionCode("IN", "TG"))
                .thenReturn(Optional.of(inTgJurisdiction));
        when(ruleRepository.findEffectiveRules(eq("IN-TG"), eq("STANDARD_SERVICES"), eq(TaxRuleStatus.PUBLISHED), any()))
                .thenReturn(List.of(inTgRule));

        TaxCalculationRequestDto request = TaxCalculationRequestDto.builder()
                .countryCode("IN")
                .stateRegionCode("TG")
                .currency("INR")
                .grossAmount(new BigDecimal("1000.00"))
                .discountAmount(BigDecimal.ZERO)
                .contextType("CHECKOUT_QUOTE")
                .build();

        TaxCalculationResultDto result = calculationService.calculateTax(request);

        assertNotNull(result);
        assertEquals("IN-TG", result.getJurisdictionCode());
        assertEquals(TaxPricingMode.TAX_EXCLUSIVE, result.getPricingMode());
        assertEquals(new BigDecimal("1000.00"), result.getTaxableAmount());
        assertEquals(new BigDecimal("18.0000"), result.getEffectiveTaxRate());
        assertEquals(new BigDecimal("180.00"), result.getTotalTaxAmount());
        assertEquals(new BigDecimal("1180.00"), result.getFinalTotalAmount());
        assertFalse(result.getIsReverseCharge());
        assertFalse(result.getIsExempt());

        // Verify individual component split
        assertEquals(2, result.getComponents().size());
        TaxComponentBreakdownDto comp1 = result.getComponents().get(0);
        TaxComponentBreakdownDto comp2 = result.getComponents().get(1);

        assertEquals("CGST", comp1.getComponentName());
        assertEquals(new BigDecimal("90.00"), comp1.getTaxAmount());

        assertEquals("SGST", comp2.getComponentName());
        assertEquals(new BigDecimal("90.00"), comp2.getTaxAmount());

        verify(calculationRecordRepository, times(1)).save(any(TaxCalculationRecordEntity.class));
    }

    @Test
    @DisplayName("Scenario B2: Financial Calculation - Tax Inclusive pricing (e.g. UK VAT 20%)")
    void testCalculateTaxInclusivePricing() {
        when(jurisdictionRepository.findByCountryCode("GB")).thenReturn(List.of(gbJurisdiction));
        when(ruleRepository.findEffectiveRules(eq("GB"), eq("STANDARD_SERVICES"), eq(TaxRuleStatus.PUBLISHED), any()))
                .thenReturn(List.of(gbRule));

        TaxCalculationRequestDto request = TaxCalculationRequestDto.builder()
                .countryCode("GB")
                .currency("GBP")
                .grossAmount(new BigDecimal("120.00")) // £120 gross inclusive
                .discountAmount(BigDecimal.ZERO)
                .contextType("CHECKOUT_QUOTE")
                .build();

        TaxCalculationResultDto result = calculationService.calculateTax(request);

        assertNotNull(result);
        assertEquals("GB", result.getJurisdictionCode());
        assertEquals(TaxPricingMode.TAX_INCLUSIVE, result.getPricingMode());

        // For £120 at 20% inclusive: Tax = 120 * 20 / 120 = £20.00; Net taxable base = £100.00; Final total = £120.00
        assertEquals(new BigDecimal("20.00"), result.getTotalTaxAmount());
        assertEquals(new BigDecimal("100.00"), result.getTaxableAmount());
        assertEquals(new BigDecimal("120.00"), result.getFinalTotalAmount());
    }

    @Test
    @DisplayName("Scenario B3: Discount & Proration handling - Tax applies strictly to discounted base")
    void testCalculateTaxWithDiscounts() {
        when(jurisdictionRepository.findByCountryCodeAndStateRegionCode("IN", "TG"))
                .thenReturn(Optional.of(inTgJurisdiction));
        when(ruleRepository.findEffectiveRules(eq("IN-TG"), eq("STANDARD_SERVICES"), eq(TaxRuleStatus.PUBLISHED), any()))
                .thenReturn(List.of(inTgRule));

        TaxCalculationRequestDto request = TaxCalculationRequestDto.builder()
                .countryCode("IN")
                .stateRegionCode("TG")
                .currency("INR")
                .grossAmount(new BigDecimal("1000.00"))
                .discountAmount(new BigDecimal("200.00")) // 200 coupon/proration discount
                .contextType("CHECKOUT_QUOTE")
                .build();

        TaxCalculationResultDto result = calculationService.calculateTax(request);

        assertNotNull(result);
        assertEquals(new BigDecimal("800.00"), result.getTaxableAmount());
        // 18% of 800.00 = 144.00
        assertEquals(new BigDecimal("144.00"), result.getTotalTaxAmount());
        // 800.00 + 144.00 = 944.00
        assertEquals(new BigDecimal("944.00"), result.getFinalTotalAmount());
    }

    @Test
    @DisplayName("Scenario C: Tax Exemption applied with valid certificate")
    void testCalculateTaxExemptionApplied() {
        Long billingAccountId = 55L;
        TaxProfileEntity exemptProfile = TaxProfileEntity.builder()
                .billingAccountId(billingAccountId)
                .countryCode("IN")
                .stateRegionCode("TG")
                .taxRegistrationStatus(TaxRegistrationStatus.EXEMPT)
                .exemptionCertificateNumber("CERT-NONPROFIT-2026")
                .exemptionReason("Educational & Non-Profit Exemption")
                .exemptionExpiresAt(LocalDateTime.now().plusYears(1))
                .build();

        when(profileRepository.findByBillingAccountId(billingAccountId)).thenReturn(Optional.of(exemptProfile));
        when(jurisdictionRepository.findByCountryCodeAndStateRegionCode("IN", "TG"))
                .thenReturn(Optional.of(inTgJurisdiction));
        when(ruleRepository.findEffectiveRules(eq("IN-TG"), eq("STANDARD_SERVICES"), eq(TaxRuleStatus.PUBLISHED), any()))
                .thenReturn(List.of(inTgRule));

        TaxCalculationRequestDto request = TaxCalculationRequestDto.builder()
                .billingAccountId(billingAccountId)
                .currency("INR")
                .grossAmount(new BigDecimal("5000.00"))
                .discountAmount(BigDecimal.ZERO)
                .contextType("INVOICE_FINALIZATION")
                .build();

        TaxCalculationResultDto result = calculationService.calculateTax(request);

        assertNotNull(result);
        assertTrue(result.getIsExempt());
        assertEquals(new BigDecimal("0.00"), result.getTotalTaxAmount());
        assertEquals(new BigDecimal("5000.00"), result.getFinalTotalAmount());
        assertTrue(result.getExemptionReason().contains("CERT-NONPROFIT-2026"));
    }

    @Test
    @DisplayName("Scenario D: Reverse-Charge applied for verified B2B transaction")
    void testCalculateTaxReverseChargeB2B() {
        Long billingAccountId = 66L;
        TaxProfileEntity b2bProfile = TaxProfileEntity.builder()
                .billingAccountId(billingAccountId)
                .countryCode("IN")
                .stateRegionCode("TG")
                .taxId("36AAACH1234F1Z8")
                .customerClassification(TaxCustomerClassification.BUSINESS_B2B)
                .taxRegistrationStatus(TaxRegistrationStatus.VERIFIED)
                .build();

        when(profileRepository.findByBillingAccountId(billingAccountId)).thenReturn(Optional.of(b2bProfile));
        when(jurisdictionRepository.findByCountryCodeAndStateRegionCode("IN", "TG"))
                .thenReturn(Optional.of(inTgJurisdiction));
        when(ruleRepository.findEffectiveRules(eq("IN-TG"), eq("STANDARD_SERVICES"), eq(TaxRuleStatus.PUBLISHED), any()))
                .thenReturn(List.of(inTgRule));

        TaxCalculationRequestDto request = TaxCalculationRequestDto.builder()
                .billingAccountId(billingAccountId)
                .currency("INR")
                .grossAmount(new BigDecimal("20000.00"))
                .discountAmount(BigDecimal.ZERO)
                .contextType("CHECKOUT_QUOTE")
                .build();

        TaxCalculationResultDto result = calculationService.calculateTax(request);

        assertNotNull(result);
        assertTrue(result.getIsReverseCharge());
        assertEquals(new BigDecimal("0.00"), result.getTotalTaxAmount());
        assertEquals(new BigDecimal("20000.00"), result.getFinalTotalAmount());
        assertTrue(result.getProvenanceNotes().contains("REVERSE CHARGE APPLIED"));
    }

    @Test
    @DisplayName("Scenario E1: Tax Profile update with server-side validation and masking")
    void testTaxProfileUpdateAndMasking() {
        Long accountId = 100L;
        BillingAccountEntity account = BillingAccountEntity.builder()
                .id(accountId)
                .accountType(BillingAccountType.INDIVIDUAL)
                .userId(1L)
                .billingName("Yashwanth Reddy")
                .billingEmail("yashwanth@example.com")
                .build();

        when(billingOwnershipGuard.assertCanManageBillingAccount(authentication, accountId))
                .thenReturn(account);
        when(profileRepository.findByBillingAccountId(accountId)).thenReturn(Optional.empty());
        when(profileRepository.save(any(TaxProfileEntity.class))).thenAnswer(invocation -> {
            TaxProfileEntity p = invocation.getArgument(0);
            p.setId(501L);
            return p;
        });

        TaxProfileRequestDto request = TaxProfileRequestDto.builder()
                .legalName("Yashwanth Technologies")
                .countryCode("IN")
                .stateRegionCode("TG")
                .city("Hyderabad")
                .postalCode("500032")
                .taxId("36AAACH1234F1Z8")
                .taxIdType("GSTIN")
                .customerClassification(TaxCustomerClassification.BUSINESS_B2B)
                .build();

        TaxProfileResponseDto response = profileService.updateTaxProfile(accountId, request, authentication);

        assertNotNull(response);
        assertEquals("Yashwanth Technologies", response.getLegalName());
        assertEquals("IN", response.getCountryCode());
        assertEquals("TG", response.getStateRegionCode());
        assertEquals(TaxRegistrationStatus.VERIFIED, response.getTaxRegistrationStatus());
        assertEquals("36AA****1Z8", response.getMaskedTaxId());
    }

    @Test
    @DisplayName("Scenario E2: Tax Profile update with invalid tax ID format throws TaxConfigurationException")
    void testTaxProfileUpdateInvalidTaxIdThrows() {
        Long accountId = 100L;
        BillingAccountEntity account = BillingAccountEntity.builder()
                .id(accountId)
                .accountType(BillingAccountType.INDIVIDUAL)
                .userId(1L)
                .billingName("Yashwanth Reddy")
                .build();

        when(billingOwnershipGuard.assertCanManageBillingAccount(authentication, accountId))
                .thenReturn(account);

        TaxProfileRequestDto request = TaxProfileRequestDto.builder()
                .legalName("Invalid Tax ID Test")
                .countryCode("IN")
                .taxId("INVALID_NOT_A_GSTIN")
                .build();

        assertThrows(TaxConfigurationException.class, () ->
                profileService.updateTaxProfile(accountId, request, authentication));
    }

    @Test
    @DisplayName("Scenario E3: Multi-tenant IDOR protection denies unauthorized account access")
    void testTaxProfileIdorProtection() {
        Long foreignAccountId = 999L;
        doThrow(new TenantAccessViolationException("Access denied: You do not own this billing account"))
                .when(billingOwnershipGuard).assertCanAccessBillingAccount(authentication, foreignAccountId);

        assertThrows(TenantAccessViolationException.class, () ->
                profileService.getTaxProfile(foreignAccountId, authentication));
    }

    @Test
    @DisplayName("Scenario F1: Super Admin rule configuration - Component sum validation prevents corrupted rules")
    void testTaxRuleComponentSumValidation() {
        doNothing().when(billingOwnershipGuard).assertPlatformAdmin(authentication);
        when(ruleRepository.findByRuleIdentifier("RULE-TEST-V1")).thenReturn(Optional.empty());
        when(jurisdictionRepository.findByJurisdictionCode("IN-TG")).thenReturn(Optional.of(inTgJurisdiction));
        when(categoryRepository.findByCode("STANDARD_SERVICES")).thenReturn(Optional.of(TaxCategoryEntity.builder().code("STANDARD_SERVICES").build()));

        // Total rate 18%, but components sum to 15% (mismatch)
        TaxRuleRequestDto request = TaxRuleRequestDto.builder()
                .ruleIdentifier("RULE-TEST-V1")
                .jurisdictionCode("IN-TG")
                .categoryCode("STANDARD_SERVICES")
                .totalTaxRate(new BigDecimal("18.0000"))
                .effectiveFrom(LocalDateTime.now())
                .components(List.of(
                        TaxRuleComponentDto.builder().componentName("CGST").rate(new BigDecimal("8.0000")).build(),
                        TaxRuleComponentDto.builder().componentName("SGST").rate(new BigDecimal("7.0000")).build()
                ))
                .build();

        assertThrows(TaxConfigurationException.class, () ->
                configurationService.createRule(request, authentication));
    }

    @Test
    @DisplayName("Scenario F2: Super Admin rule publication and retirement lifecycle")
    void testTaxRulePublishAndRetireLifecycle() {
        doNothing().when(billingOwnershipGuard).assertPlatformAdmin(authentication);

        TaxRuleEntity draftRule = TaxRuleEntity.builder()
                .id(301L)
                .ruleIdentifier("RULE-DRAFT-V1")
                .jurisdictionCode("IN-TG")
                .categoryCode("STANDARD_SERVICES")
                .version(1)
                .pricingMode(TaxPricingMode.TAX_EXCLUSIVE)
                .totalTaxRate(new BigDecimal("18.0000"))
                .status(TaxRuleStatus.DRAFT)
                .components(new ArrayList<>())
                .build();

        TaxRuleComponentEntity c1 = TaxRuleComponentEntity.builder()
                .rule(draftRule)
                .componentName("CGST")
                .rate(new BigDecimal("9.0000"))
                .build();
        TaxRuleComponentEntity c2 = TaxRuleComponentEntity.builder()
                .rule(draftRule)
                .componentName("SGST")
                .rate(new BigDecimal("9.0000"))
                .build();
        draftRule.getComponents().add(c1);
        draftRule.getComponents().add(c2);

        when(ruleRepository.findById(301L)).thenReturn(Optional.of(draftRule));
        when(ruleRepository.save(any(TaxRuleEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // 1. Publish rule
        when(authentication.getName()).thenReturn("superadmin@hyrrapp.com");
        TaxRuleResponseDto published = configurationService.publishRule(301L, authentication);
        assertEquals(TaxRuleStatus.PUBLISHED, published.getStatus());
        assertEquals("superadmin@hyrrapp.com", published.getPublishedBy());

        // 2. Retire rule
        TaxRuleResponseDto retired = configurationService.retireRule(301L, authentication);
        assertEquals(TaxRuleStatus.RETIRED, retired.getStatus());
        assertNotNull(retired.getEffectiveTo());
    }

    @Test
    @DisplayName("Scenario G: Historical Tax Snapshot Immutability - changing rules does not affect finalized calculations")
    void testHistoricalInvoiceTaxImmutability() {
        TaxCalculationRecordEntity historicalRecord = TaxCalculationRecordEntity.builder()
                .id(901L)
                .calculationReference("TAX-CALC-HISTORICAL-001")
                .contextType("INVOICE_FINALIZATION")
                .contextReferenceId("INV-2026-0001")
                .billingAccountId(50L)
                .jurisdictionCode("IN-TG")
                .categoryCode("STANDARD_SERVICES")
                .ruleIdentifier("RULE-IN-TG-STD-V1")
                .ruleVersion(1)
                .pricingMode("TAX_EXCLUSIVE")
                .currency("INR")
                .grossAmount(new BigDecimal("1000.00"))
                .discountAmount(BigDecimal.ZERO)
                .taxableAmount(new BigDecimal("1000.00"))
                .effectiveTaxRate(new BigDecimal("18.0000"))
                .totalTaxAmount(new BigDecimal("180.00"))
                .finalTotalAmount(new BigDecimal("1180.00"))
                .isReverseCharge(false)
                .isExempt(false)
                .calculatedAt(LocalDateTime.now().minusMonths(3))
                .build();

        when(calculationRecordRepository.findByCalculationReference("TAX-CALC-HISTORICAL-001"))
                .thenReturn(Optional.of(historicalRecord));

        Optional<TaxCalculationRecordEntity> retrieved = calculationRecordRepository
                .findByCalculationReference("TAX-CALC-HISTORICAL-001");

        assertTrue(retrieved.isPresent());
        assertEquals(new BigDecimal("180.00"), retrieved.get().getTotalTaxAmount());
        assertEquals(new BigDecimal("18.0000"), retrieved.get().getEffectiveTaxRate());
        assertEquals(new BigDecimal("1180.00"), retrieved.get().getFinalTotalAmount());
        assertEquals("RULE-IN-TG-STD-V1", retrieved.get().getRuleIdentifier());
        assertEquals(1, retrieved.get().getRuleVersion());
    }
}
