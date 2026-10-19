package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.billing.contract.domain.*;
import com.hyrrapp.modules.billing.contract.dto.ContractPricingBreakdownDto;
import com.hyrrapp.modules.billing.contract.dto.ContractRenewalPreviewDto;
import com.hyrrapp.modules.billing.contract.entity.ContractVersionEntity;
import com.hyrrapp.modules.billing.contract.entity.EnterpriseContractEntity;
import com.hyrrapp.modules.billing.contract.repository.ContractVersionRepository;
import com.hyrrapp.modules.billing.contract.repository.EnterpriseContractRepository;
import com.hyrrapp.modules.billing.contract.service.EnterpriseContractPricingServiceImpl;
import com.hyrrapp.modules.billing.domain.model.Money;
import com.hyrrapp.modules.billing.domain.model.PlanPriceSnapshot;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.service.PricingEngineService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Currency;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 34: Enterprise Contract Pricing Engine Tests")
class EnterpriseContractPricingEngineTest {

    @Mock
    private EnterpriseContractRepository contractRepository;

    @Mock
    private ContractVersionRepository versionRepository;

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private PricingEngineService pricingEngineService;

    @Mock
    private CompanyRepository companyRepository;

    @InjectMocks
    private EnterpriseContractPricingServiceImpl pricingService;

    private EnterpriseContractEntity activeContract;
    private SubscriptionPlanEntity enterprisePlan;
    private Company companyA;

    @BeforeEach
    void setUp() {
        companyA = Company.builder().id(10L).name("Acme Corp").build();

        enterprisePlan = SubscriptionPlanEntity.builder()
                .id(5L)
                .name("Enterprise Tier")
                .code("ENTERPRISE")
                .price(new BigDecimal("200000.00"))
                .currency("INR")
                .build();

        activeContract = EnterpriseContractEntity.builder()
                .id(1L)
                .companyId(10L)
                .contractNumber("CTR-2026-ACME")
                .title("Acme 2026 Custom Agreement")
                .planId(5L)
                .customPlanName("Acme Platinum Custom Tier")
                .status(ContractStatus.ACTIVE)
                .billingInterval(BillingInterval.ANNUAL)
                .currency("INR")
                .negotiatedPrice(new BigDecimal("150000.00")) // Discounted negotiated price
                .committedSeats(10)
                .additionalSeatPrice(new BigDecimal("5000.00"))
                .startDate(LocalDateTime.now().minusDays(10))
                .endDate(LocalDateTime.now().plusDays(355))
                .renewalPolicy(ContractRenewalPolicy.AUTO_RENEW)
                .currentVersionNumber(1)
                .build();
    }

    @Nested
    @DisplayName("1. Pricing Precedence Resolution")
    class PrecedenceTests {

        @Test
        @DisplayName("Active enterprise contract must take precedence over standard plan catalog pricing")
        void shouldResolveActiveEnterpriseContractOverCatalogPrice() {
            when(contractRepository.findActiveEffectiveContracts(eq(10L), any(LocalDateTime.class)))
                    .thenReturn(List.of(activeContract));
            when(versionRepository.findEffectiveVersions(eq(1L), any(LocalDateTime.class)))
                    .thenReturn(List.of());
            when(planRepository.findById(5L)).thenReturn(Optional.of(enterprisePlan));

            PlanPriceSnapshot catalogSnapshot = mockPriceSnapshot("200000.00", "INR");
            when(pricingEngineService.resolvePrice(eq(5L), any(LocalDateTime.class), eq("INR"), eq(BillingInterval.ANNUAL)))
                    .thenReturn(catalogSnapshot);

            ContractPricingBreakdownDto breakdown = pricingService.resolveContractPricing(
                    10L, 5L, 10, "INR", BillingInterval.ANNUAL, LocalDateTime.now());

            assertThat(breakdown).isNotNull();
            assertThat(breakdown.isContractPriceApplied()).isTrue();
            assertThat(breakdown.getContractId()).isEqualTo(1L);
            assertThat(breakdown.getContractNumber()).isEqualTo("CTR-2026-ACME");
            assertThat(breakdown.getPlanName()).isEqualTo("Acme Platinum Custom Tier");
            assertThat(breakdown.getNegotiatedBasePrice()).isEqualByComparingTo("150000.00");
            assertThat(breakdown.getStandardPlanPrice()).isEqualByComparingTo("200000.00");
            assertThat(breakdown.getCommittedSeats()).isEqualTo(10);
            assertThat(breakdown.getAdditionalSeats()).isEqualTo(0);
            assertThat(breakdown.getAdditionalSeatsTotal()).isEqualByComparingTo("0.00");
            assertThat(breakdown.getSubtotalBeforeDiscount()).isEqualByComparingTo("150000.00");
            assertThat(breakdown.getDiscountAmount()).isEqualByComparingTo("0.00");
            assertThat(breakdown.getPreTaxTotal()).isEqualByComparingTo("150000.00");

            // 18% Tax = 150000 * 0.18 = 27000
            assertThat(breakdown.getTaxAmount()).isEqualByComparingTo("27000.00");
            // Final Payable = 150000 + 27000 = 177000
            assertThat(breakdown.getFinalPayableAmount()).isEqualByComparingTo("177000.00");
        }

        @Test
        @DisplayName("Should fallback to standard catalog pricing when company has no active enterprise contract")
        void shouldFallbackToStandardPricingWhenNoContract() {
            when(contractRepository.findActiveEffectiveContracts(eq(20L), any(LocalDateTime.class)))
                    .thenReturn(List.of());
            when(planRepository.findById(5L)).thenReturn(Optional.of(enterprisePlan));

            PlanPriceSnapshot catalogSnapshot = mockPriceSnapshot("200000.00", "INR");
            when(pricingEngineService.resolvePrice(eq(5L), any(LocalDateTime.class), eq("INR"), eq(BillingInterval.ANNUAL)))
                    .thenReturn(catalogSnapshot);

            ContractPricingBreakdownDto breakdown = pricingService.resolveContractPricing(
                    20L, 5L, 1, "INR", BillingInterval.ANNUAL, LocalDateTime.now());

            assertThat(breakdown).isNotNull();
            assertThat(breakdown.isContractPriceApplied()).isFalse();
            assertThat(breakdown.getContractId()).isNull();
            assertThat(breakdown.getSubtotalBeforeDiscount()).isEqualByComparingTo("200000.00");

            // 18% Tax on 200,000 = 36,000
            assertThat(breakdown.getTaxAmount()).isEqualByComparingTo("36000.00");
            assertThat(breakdown.getFinalPayableAmount()).isEqualByComparingTo("236000.00");
        }
    }

    @Nested
    @DisplayName("2. Seat Commitments and Additional Seat Billing")
    class SeatCommitmentTests {

        @Test
        @DisplayName("Should calculate additional seat charges when requested seats exceed committed seats")
        void shouldChargeAdditionalSeatPriceForOverageSeats() {
            // Committed: 10 seats, Requested: 14 seats => 4 additional seats @ 5,000 = 20,000
            when(contractRepository.findActiveEffectiveContracts(eq(10L), any(LocalDateTime.class)))
                    .thenReturn(List.of(activeContract));
            when(versionRepository.findEffectiveVersions(eq(1L), any(LocalDateTime.class)))
                    .thenReturn(List.of());
            when(planRepository.findById(5L)).thenReturn(Optional.of(enterprisePlan));

            PlanPriceSnapshot catalogSnapshot = mockPriceSnapshot("200000.00", "INR");
            when(pricingEngineService.resolvePrice(eq(5L), any(LocalDateTime.class), eq("INR"), eq(BillingInterval.ANNUAL)))
                    .thenReturn(catalogSnapshot);

            ContractPricingBreakdownDto breakdown = pricingService.resolveContractPricing(
                    10L, 5L, 14, "INR", BillingInterval.ANNUAL, LocalDateTime.now());

            assertThat(breakdown.getCommittedSeats()).isEqualTo(10);
            assertThat(breakdown.getRequestedSeats()).isEqualTo(14);
            assertThat(breakdown.getAdditionalSeats()).isEqualTo(4);
            assertThat(breakdown.getAdditionalSeatsTotal()).isEqualByComparingTo("20000.00"); // 4 * 5000
            assertThat(breakdown.getNegotiatedBasePrice()).isEqualByComparingTo("150000.00");
            assertThat(breakdown.getSubtotalBeforeDiscount()).isEqualByComparingTo("170000.00"); // 150000 + 20000

            // 18% tax on 170,000 = 30,600
            assertThat(breakdown.getTaxAmount()).isEqualByComparingTo("30600.00");
            // Final = 170,000 + 30,600 = 200,600
            assertThat(breakdown.getFinalPayableAmount()).isEqualByComparingTo("200600.00");
        }

        @Test
        @DisplayName("Should charge base contract price without excess when requested seats is within commitment")
        void shouldNotChargeOverageWhenWithinCommitment() {
            when(contractRepository.findActiveEffectiveContracts(eq(10L), any(LocalDateTime.class)))
                    .thenReturn(List.of(activeContract));
            when(versionRepository.findEffectiveVersions(eq(1L), any(LocalDateTime.class)))
                    .thenReturn(List.of());
            when(planRepository.findById(5L)).thenReturn(Optional.of(enterprisePlan));

            PlanPriceSnapshot catalogSnapshot = mockPriceSnapshot("200000.00", "INR");
            when(pricingEngineService.resolvePrice(eq(5L), any(LocalDateTime.class), eq("INR"), eq(BillingInterval.ANNUAL)))
                    .thenReturn(catalogSnapshot);

            ContractPricingBreakdownDto breakdown = pricingService.resolveContractPricing(
                    10L, 5L, 8, "INR", BillingInterval.ANNUAL, LocalDateTime.now());

            // Requested 8 < committed 10 -> enforces committed seats minimum
            assertThat(breakdown.getCommittedSeats()).isEqualTo(10);
            assertThat(breakdown.getRequestedSeats()).isEqualTo(10);
            assertThat(breakdown.getAdditionalSeats()).isEqualTo(0);
            assertThat(breakdown.getAdditionalSeatsTotal()).isEqualByComparingTo("0.00");
            assertThat(breakdown.getSubtotalBeforeDiscount()).isEqualByComparingTo("150000.00");
        }
    }

    @Nested
    @DisplayName("3. Commercial Discounts and Adjustments")
    class CommercialDiscountsTests {

        @Test
        @DisplayName("Should apply percentage discount to contract subtotal before tax calculation")
        void shouldApplyPercentageDiscount() {
            activeContract.setDiscountType(ContractDiscountType.PERCENTAGE);
            activeContract.setDiscountValue(new BigDecimal("10.00")); // 10% discount

            when(contractRepository.findActiveEffectiveContracts(eq(10L), any(LocalDateTime.class)))
                    .thenReturn(List.of(activeContract));
            when(versionRepository.findEffectiveVersions(eq(1L), any(LocalDateTime.class)))
                    .thenReturn(List.of());
            when(planRepository.findById(5L)).thenReturn(Optional.of(enterprisePlan));

            PlanPriceSnapshot catalogSnapshot = mockPriceSnapshot("200000.00", "INR");
            when(pricingEngineService.resolvePrice(eq(5L), any(LocalDateTime.class), eq("INR"), eq(BillingInterval.ANNUAL)))
                    .thenReturn(catalogSnapshot);

            ContractPricingBreakdownDto breakdown = pricingService.resolveContractPricing(
                    10L, 5L, 10, "INR", BillingInterval.ANNUAL, LocalDateTime.now());

            // Subtotal = 150000
            // 10% Discount = 15000
            assertThat(breakdown.getDiscountAmount()).isEqualByComparingTo("15000.00");
            // Pre-tax = 150000 - 15000 = 135000
            assertThat(breakdown.getPreTaxTotal()).isEqualByComparingTo("135000.00");
            // 18% Tax on 135,000 = 24,300
            assertThat(breakdown.getTaxAmount()).isEqualByComparingTo("24300.00");
            // Final = 135,000 + 24,300 = 159,300
            assertThat(breakdown.getFinalPayableAmount()).isEqualByComparingTo("159300.00");
        }

        @Test
        @DisplayName("Should apply fixed discount to contract subtotal before tax calculation")
        void shouldApplyFixedDiscount() {
            activeContract.setDiscountType(ContractDiscountType.FIXED_AMOUNT);
            activeContract.setDiscountValue(new BigDecimal("25000.00")); // Fixed 25,000 off

            when(contractRepository.findActiveEffectiveContracts(eq(10L), any(LocalDateTime.class)))
                    .thenReturn(List.of(activeContract));
            when(versionRepository.findEffectiveVersions(eq(1L), any(LocalDateTime.class)))
                    .thenReturn(List.of());
            when(planRepository.findById(5L)).thenReturn(Optional.of(enterprisePlan));

            PlanPriceSnapshot catalogSnapshot = mockPriceSnapshot("200000.00", "INR");
            when(pricingEngineService.resolvePrice(eq(5L), any(LocalDateTime.class), eq("INR"), eq(BillingInterval.ANNUAL)))
                    .thenReturn(catalogSnapshot);

            ContractPricingBreakdownDto breakdown = pricingService.resolveContractPricing(
                    10L, 5L, 10, "INR", BillingInterval.ANNUAL, LocalDateTime.now());

            assertThat(breakdown.getDiscountAmount()).isEqualByComparingTo("25000.00");
            // Pre-tax = 150,000 - 25,000 = 125,000
            assertThat(breakdown.getPreTaxTotal()).isEqualByComparingTo("125000.00");
            // 18% Tax on 125,000 = 22,500
            assertThat(breakdown.getTaxAmount()).isEqualByComparingTo("22500.00");
            // Final = 125,000 + 22,500 = 147,500
            assertThat(breakdown.getFinalPayableAmount()).isEqualByComparingTo("147500.00");
        }
    }

    @Nested
    @DisplayName("4. Contract Renewal Preview")
    class RenewalPreviewTests {

        @Test
        @DisplayName("Should calculate renewal terms and projected renewal billing window correctly")
        void shouldGenerateRenewalPreview() {
            when(contractRepository.findById(1L)).thenReturn(Optional.of(activeContract));
            when(companyRepository.findById(10L)).thenReturn(Optional.of(companyA));

            ContractRenewalPreviewDto preview = pricingService.previewRenewal(1L);

            assertThat(preview).isNotNull();
            assertThat(preview.getContractId()).isEqualTo(1L);
            assertThat(preview.getContractNumber()).isEqualTo("CTR-2026-ACME");
            assertThat(preview.getCompanyName()).isEqualTo("Acme Corp");
            assertThat(preview.getCommittedSeats()).isEqualTo(10);
            assertThat(preview.getRenewalPrice()).isEqualByComparingTo("150000.00");
            assertThat(preview.getRenewalPolicy()).isEqualTo(ContractRenewalPolicy.AUTO_RENEW);
            assertThat(preview.isEligibleForAutoRenewal()).isTrue();
            assertThat(preview.getProjectedRenewalStartDate()).isEqualTo(activeContract.getEndDate());
            assertThat(preview.getProjectedRenewalEndDate()).isEqualTo(activeContract.getEndDate().plusYears(1));
        }
    }

    private PlanPriceSnapshot mockPriceSnapshot(String amountStr, String currencyStr) {
        Money money = Money.of(new BigDecimal(amountStr), currencyStr);
        PlanPriceSnapshot snapshot = org.mockito.Mockito.mock(PlanPriceSnapshot.class);
        when(snapshot.getMoney()).thenReturn(money);
        return snapshot;
    }
}
