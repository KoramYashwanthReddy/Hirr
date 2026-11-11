package com.hyrrapp.modules.referral.tax.service;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService;
import com.hyrrapp.modules.referral.tax.dto.*;
import com.hyrrapp.modules.referral.tax.entity.*;
import com.hyrrapp.modules.referral.tax.enums.*;
import com.hyrrapp.modules.referral.tax.repository.*;
import com.hyrrapp.modules.referral.tax.service.impl.ReferralTaxComplianceServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReferralTaxComplianceServiceTest {

    @Mock
    private ReferralTaxPolicyRepository taxPolicyRepository;
    @Mock
    private ReferralTaxPolicyVersionRepository taxPolicyVersionRepository;
    @Mock
    private RecipientTaxProfileRepository recipientTaxProfileRepository;
    @Mock
    private ReferralRewardTaxClassificationRepository classificationRepository;
    @Mock
    private ReferralTaxAuditLogRepository auditLogRepository;
    @Mock
    private CurrencyPrecisionService currencyPrecisionService;
    @Mock
    private DomainEventPublisher eventPublisher;

    private ReferralTaxComplianceService service;

    @BeforeEach
    void setUp() {
        service = new ReferralTaxComplianceServiceImpl(
                taxPolicyRepository,
                taxPolicyVersionRepository,
                recipientTaxProfileRepository,
                classificationRepository,
                auditLogRepository,
                currencyPrecisionService,
                eventPublisher
        );
    }

    @Test
    @DisplayName("Successfully creates draft tax policy with version 1")
    void testCreateDraftPolicy() {
        Long companyId = 100L;
        CreateTaxPolicyRequest request = CreateTaxPolicyRequest.builder()
                .policyCode("US-STANDARD-20")
                .policyName("US Standard Withholding")
                .jurisdiction("US")
                .recipientCategory(RecipientTaxCategory.INDIVIDUAL)
                .rewardCategory(RewardTaxCategory.BOUNTY)
                .effectiveFrom(LocalDateTime.now().minusDays(1))
                .calculationMethod(WithholdingCalculationMethod.PERCENTAGE)
                .ratePercentage(new BigDecimal("20.0000"))
                .withholdingBaseType(WithholdingBaseType.GROSS_BOUNTY)
                .currency("USD")
                .build();

        when(taxPolicyRepository.findByCompanyIdAndPolicyCode(companyId, "US-STANDARD-20")).thenReturn(Optional.empty());
        when(taxPolicyRepository.save(any(ReferralTaxPolicyEntity.class))).thenAnswer(invocation -> {
            ReferralTaxPolicyEntity entity = invocation.getArgument(0);
            entity.setId(1L);
            return entity;
        });

        TaxPolicyDto dto = service.createDraftPolicy(companyId, request, 42L);

        assertThat(dto).isNotNull();
        assertThat(dto.getPolicyCode()).isEqualTo("US-STANDARD-20");
        assertThat(dto.getStatus()).isEqualTo(TaxPolicyStatus.DRAFT);
        assertThat(dto.getCurrentVersion()).isEqualTo(1);
        verify(taxPolicyVersionRepository).save(any(ReferralTaxPolicyVersionEntity.class));
        verify(auditLogRepository).save(any(ReferralTaxAuditLogEntity.class));
    }

    @Test
    @DisplayName("Publishing policy transitions status to ACTIVE")
    void testPublishPolicy() {
        Long companyId = 100L;
        ReferralTaxPolicyEntity draft = ReferralTaxPolicyEntity.builder()
                .id(1L)
                .companyId(companyId)
                .policyCode("US-WTH-1")
                .status(TaxPolicyStatus.APPROVED)
                .currentVersion(1)
                .build();

        when(taxPolicyRepository.findById(1L)).thenReturn(Optional.of(draft));
        when(taxPolicyRepository.save(any(ReferralTaxPolicyEntity.class))).thenAnswer(i -> i.getArgument(0));

        TaxPolicyDto dto = service.publishPolicy(companyId, 1L, 42L);

        assertThat(dto.getStatus()).isEqualTo(TaxPolicyStatus.ACTIVE);
        assertThat(dto.getPublishedByUserId()).isEqualTo(42L);
    }

    @Test
    @DisplayName("Clean classification with percentage withholding under active policy")
    void testClassifyRewardTaxPercentage() {
        Long companyId = 100L;
        Long recipientUserId = 200L;
        String currency = "USD";
        BigDecimal grossReward = new BigDecimal("1000.00");
        BigDecimal commission = new BigDecimal("100.00");

        RecipientTaxProfileEntity profile = RecipientTaxProfileEntity.builder()
                .userId(recipientUserId)
                .companyId(companyId)
                .taxResidencyCountry("US")
                .recipientCategory(RecipientTaxCategory.INDIVIDUAL)
                .documentationStatus(TaxDocumentationStatus.VERIFIED)
                .build();

        ReferralTaxPolicyEntity policy = ReferralTaxPolicyEntity.builder()
                .id(10L)
                .companyId(companyId)
                .policyCode("US-IND-20")
                .status(TaxPolicyStatus.ACTIVE)
                .jurisdiction("US")
                .recipientCategory(RecipientTaxCategory.INDIVIDUAL)
                .rewardCategory(RewardTaxCategory.BOUNTY)
                .effectiveFrom(LocalDateTime.now().minusDays(10))
                .calculationMethod(WithholdingCalculationMethod.PERCENTAGE)
                .ratePercentage(new BigDecimal("20.0000"))
                .withholdingBaseType(WithholdingBaseType.NET_AFTER_PLATFORM_FEES)
                .currency(currency)
                .currentVersion(1)
                .build();

        when(classificationRepository.findByRewardObligationReference("OBL-101")).thenReturn(Optional.empty());
        when(recipientTaxProfileRepository.findByUserIdAndCompanyId(recipientUserId, companyId)).thenReturn(Optional.of(profile));
        when(taxPolicyRepository.findApplicableActivePolicies(eq(companyId), eq(TaxPolicyStatus.ACTIVE), eq("US"), any())).thenReturn(List.of(policy));
        when(currencyPrecisionService.roundToCurrencyPrecision(any(), eq(currency), eq(RoundingMode.HALF_UP)))
                .thenAnswer(i -> ((BigDecimal) i.getArgument(0)).setScale(2, RoundingMode.HALF_UP));

        when(classificationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        ClassifyRewardTaxRequest request = ClassifyRewardTaxRequest.builder()
                .companyId(companyId)
                .rewardObligationReference("OBL-101")
                .recipientUserId(recipientUserId)
                .grossRewardAmount(grossReward)
                .platformCommissionAmount(commission)
                .currency(currency)
                .build();

        RewardTaxClassificationDto result = service.classifyRewardTax(request, 1L);

        assertThat(result).isNotNull();
        assertThat(result.getClassificationStatus()).isEqualTo(TaxClassificationStatus.CLASSIFIED_WITH_WITHHOLDING);
        // Base is NET_AFTER_PLATFORM_FEES = 1000 - 100 = 900. Withholding = 20% of 900 = 180.
        assertThat(result.getTaxableBaseAmount()).isEqualByComparingTo("900.00");
        assertThat(result.getWithholdingAmount()).isEqualByComparingTo("180.00");
        // Net payable = 1000 - 100 - 180 = 720.
        assertThat(result.getNetPayableRewardAmount()).isEqualByComparingTo("720.00");
    }

    @Test
    @DisplayName("No matching policy marks classification as REVIEW_REQUIRED (never defaults to 0 withholding)")
    void testNoApplicablePolicyRequiresReview() {
        Long companyId = 100L;
        Long recipientUserId = 200L;
        String currency = "USD";

        RecipientTaxProfileEntity profile = RecipientTaxProfileEntity.builder()
                .userId(recipientUserId)
                .companyId(companyId)
                .taxResidencyCountry("JP")
                .recipientCategory(RecipientTaxCategory.INDIVIDUAL)
                .documentationStatus(TaxDocumentationStatus.VERIFIED)
                .build();

        when(classificationRepository.findByRewardObligationReference("OBL-NO-POL")).thenReturn(Optional.empty());
        when(recipientTaxProfileRepository.findByUserIdAndCompanyId(recipientUserId, companyId)).thenReturn(Optional.of(profile));
        when(taxPolicyRepository.findApplicableActivePolicies(eq(companyId), eq(TaxPolicyStatus.ACTIVE), eq("JP"), any())).thenReturn(List.of());
        when(taxPolicyRepository.findApplicableActivePolicies(eq(companyId), eq(TaxPolicyStatus.ACTIVE), eq("GLOBAL"), any())).thenReturn(List.of());
        when(classificationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        ClassifyRewardTaxRequest request = ClassifyRewardTaxRequest.builder()
                .companyId(companyId)
                .rewardObligationReference("OBL-NO-POL")
                .recipientUserId(recipientUserId)
                .grossRewardAmount(new BigDecimal("500.00"))
                .currency(currency)
                .build();

        RewardTaxClassificationDto result = service.classifyRewardTax(request, 1L);

        assertThat(result.getClassificationStatus()).isEqualTo(TaxClassificationStatus.REVIEW_REQUIRED);
        assertThat(result.getMissingRequirements()).contains("NO_APPLICABLE_TAX_POLICY");
        assertThat(result.getComplianceNotes()).contains("Blocked: Requires manual tax compliance review");
    }

    @Test
    @DisplayName("Missing tax documentation sets status to INFORMATION_REQUIRED")
    void testMissingDocumentationRequiresInfo() {
        Long companyId = 100L;
        Long recipientUserId = 200L;
        String currency = "USD";

        RecipientTaxProfileEntity profile = RecipientTaxProfileEntity.builder()
                .userId(recipientUserId)
                .companyId(companyId)
                .taxResidencyCountry("US")
                .recipientCategory(RecipientTaxCategory.INDIVIDUAL)
                .documentationStatus(TaxDocumentationStatus.NONE)
                .build();

        ReferralTaxPolicyEntity policy = ReferralTaxPolicyEntity.builder()
                .id(10L)
                .companyId(companyId)
                .policyCode("US-STRICT")
                .status(TaxPolicyStatus.ACTIVE)
                .jurisdiction("US")
                .recipientCategory(RecipientTaxCategory.INDIVIDUAL)
                .rewardCategory(RewardTaxCategory.BOUNTY)
                .effectiveFrom(LocalDateTime.now().minusDays(10))
                .requiresTaxDocumentation(true)
                .requiredDocumentationType(TaxDocumentationType.W9)
                .currency(currency)
                .build();

        when(classificationRepository.findByRewardObligationReference("OBL-DOC-REQ")).thenReturn(Optional.empty());
        when(recipientTaxProfileRepository.findByUserIdAndCompanyId(recipientUserId, companyId)).thenReturn(Optional.of(profile));
        when(taxPolicyRepository.findApplicableActivePolicies(eq(companyId), eq(TaxPolicyStatus.ACTIVE), eq("US"), any())).thenReturn(List.of(policy));
        when(classificationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        ClassifyRewardTaxRequest request = ClassifyRewardTaxRequest.builder()
                .companyId(companyId)
                .rewardObligationReference("OBL-DOC-REQ")
                .recipientUserId(recipientUserId)
                .grossRewardAmount(new BigDecimal("500.00"))
                .currency(currency)
                .build();

        RewardTaxClassificationDto result = service.classifyRewardTax(request, 1L);

        assertThat(result.getClassificationStatus()).isEqualTo(TaxClassificationStatus.INFORMATION_REQUIRED);
        assertThat(result.getMissingRequirements()).contains("REQUIRED_TAX_DOCUMENTATION_UNVERIFIED: W9");
    }

    @Test
    @DisplayName("Compliance clearance gate blocks unclassified and review-required obligations")
    void testComplianceClearanceGate() {
        Long companyId = 100L;

        // 1. Missing classification
        when(classificationRepository.findByRewardObligationReference("OBL-MISSING")).thenReturn(Optional.empty());
        ComplianceClearanceDto clearance1 = service.verifyComplianceClearance(companyId, "OBL-MISSING");
        assertThat(clearance1.isCleared()).isFalse();
        assertThat(clearance1.getBlockingReason()).contains("TAX_CLASSIFICATION_NOT_FOUND");

        // 2. Incomplete classification
        ReferralRewardTaxClassificationEntity incomplete = ReferralRewardTaxClassificationEntity.builder()
                .companyId(companyId)
                .rewardObligationReference("OBL-REV")
                .classificationStatus(TaxClassificationStatus.REVIEW_REQUIRED)
                .missingRequirements("NO_POLICY")
                .build();
        when(classificationRepository.findByRewardObligationReference("OBL-REV")).thenReturn(Optional.of(incomplete));

        ComplianceClearanceDto clearance2 = service.verifyComplianceClearance(companyId, "OBL-REV");
        assertThat(clearance2.isCleared()).isFalse();
        assertThat(clearance2.getBlockingReason()).contains("REWARD_TAX_COMPLIANCE_BLOCKED");

        // 3. Cleared with withholding
        ReferralRewardTaxClassificationEntity cleared = ReferralRewardTaxClassificationEntity.builder()
                .companyId(companyId)
                .rewardObligationReference("OBL-CLEARED")
                .classificationStatus(TaxClassificationStatus.CLASSIFIED_WITH_WITHHOLDING)
                .grossRewardAmount(new BigDecimal("1000.00"))
                .withholdingAmount(new BigDecimal("200.00"))
                .netPayableRewardAmount(new BigDecimal("800.00"))
                .currency("USD")
                .build();
        when(classificationRepository.findByRewardObligationReference("OBL-CLEARED")).thenReturn(Optional.of(cleared));

        ComplianceClearanceDto clearance3 = service.verifyComplianceClearance(companyId, "OBL-CLEARED");
        assertThat(clearance3.isCleared()).isTrue();
        assertThat(clearance3.getBlockingReason()).isNull();
        assertThat(clearance3.getNetPayableRewardAmount()).isEqualByComparingTo("800.00");
    }

    @Test
    @DisplayName("Tenant isolation prevents cross-company access")
    void testTenantIsolation() {
        ReferralTaxPolicyEntity foreignPolicy = ReferralTaxPolicyEntity.builder()
                .id(999L)
                .companyId(200L) // different company
                .build();

        when(taxPolicyRepository.findById(999L)).thenReturn(Optional.of(foreignPolicy));

        assertThatThrownBy(() -> service.getPolicyById(100L, 999L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Unauthorized access to company tax policy");
    }
}

