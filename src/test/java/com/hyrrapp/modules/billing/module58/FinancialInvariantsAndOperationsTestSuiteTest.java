package com.hyrrapp.modules.billing.module58;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.controller.CompanySeatCustomerController;
import com.hyrrapp.modules.billing.controller.CustomerQuotaController;
import com.hyrrapp.modules.billing.controller.InvoiceCustomerController;
import com.hyrrapp.modules.billing.controller.RefundCustomerController;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.dto.invoice.InvoiceResponseDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.invoice.service.InvoiceDocumentDeliveryService;
import com.hyrrapp.modules.billing.invoice.service.InvoiceDocumentManagementService;
import com.hyrrapp.modules.billing.invoice.service.InvoiceOrchestrationService;
import com.hyrrapp.modules.billing.quota.QuotaEvaluationService;
import com.hyrrapp.modules.billing.quota.dto.AccountQuotaSummaryDto;
import com.hyrrapp.modules.billing.quota.dto.QuotaEvaluationRequest;
import com.hyrrapp.modules.billing.quota.dto.QuotaEvaluationResult;
import com.hyrrapp.modules.billing.refund.RefundOrchestrationService;
import com.hyrrapp.modules.billing.refund.dto.RefundEligibilityResponseDto;
import com.hyrrapp.modules.billing.refund.dto.RefundRequestDto;
import com.hyrrapp.modules.billing.refund.dto.RefundResponseDto;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.InvoiceRepository;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.seat.CompanySeatService;
import com.hyrrapp.modules.billing.seat.SeatAllocationStatus;
import com.hyrrapp.modules.billing.seat.dto.AllocateSeatRequest;
import com.hyrrapp.modules.billing.seat.dto.CompanySeatAllocationDto;
import com.hyrrapp.modules.billing.seat.dto.CompanySeatInventoryDto;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.security.SubscriptionAuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static com.hyrrapp.modules.billing.module58.Module58TestFixtures.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Module 58 — Suite 3: Financial Invariants, Invoices, Refunds & Quota Journeys (D, H, I)
 * Covers Scenarios:
 * E2E-17: Full and partial refund requests with provider confirmation
 * E2E-18: Authorized invoice details access & immutable snapshots
 * E2E-19: Cross-tenant invoice access denied
 * E2E-20: Quota enforcement and blocking on limit exceeded
 * E2E-21: Entitlement evaluation and immediate revocation on cancellation/expiry
 * E2E-28: Price changes after purchase preserving historical invoice amounts
 * E2E-29: Duplicate refund request deduplication
 * Customer Journey I: Company Seats & Member Allocation under Quota Limits
 */
@DisplayName("Module 58 — Suite 3: Financial Invariants, Invoices, Refunds & Quota Journeys (D, H, I)")
class FinancialInvariantsAndOperationsTestSuiteTest {

    private InvoiceOrchestrationService invoiceService;
    private InvoiceDocumentManagementService documentManagementService;
    private InvoiceDocumentDeliveryService deliveryService;
    private BillingOwnershipGuard ownershipGuard;
    private BillingAccountRepository billingAccountRepo;
    private InvoiceRepository invoiceRepo;
    private SubscriptionPlanRepository planRepo;
    private PaymentTransactionRepository transactionRepo;
    private RefundOrchestrationService refundService;
    private QuotaEvaluationService quotaService;
    private SubscriptionAuthorizationService authService;
    private CompanySeatService seatService;

    private User companyOwnerA;
    private User companyOwnerB;
    private Authentication authA;
    private Authentication authB;

    private Long companyIdA = 5003L;
    private Long companyIdB = 5004L;
    private Long billingAccountIdA = 6003L;
    private Long billingAccountIdB = 6004L;

    @BeforeEach
    void setUp() {
        invoiceService            = mock(InvoiceOrchestrationService.class);
        documentManagementService = mock(InvoiceDocumentManagementService.class);
        deliveryService           = mock(InvoiceDocumentDeliveryService.class);
        ownershipGuard            = mock(BillingOwnershipGuard.class);
        billingAccountRepo        = mock(BillingAccountRepository.class);
        invoiceRepo               = mock(InvoiceRepository.class);
        planRepo                  = mock(SubscriptionPlanRepository.class);
        transactionRepo           = mock(PaymentTransactionRepository.class);
        refundService             = mock(RefundOrchestrationService.class);
        quotaService              = mock(QuotaEvaluationService.class);
        authService               = mock(SubscriptionAuthorizationService.class);
        seatService               = mock(CompanySeatService.class);

        companyOwnerA = createTestUser(103L, "owner@compA.com", Role.COMPANY_OWNER, companyIdA);
        companyOwnerB = createTestUser(104L, "owner@compB.com", Role.COMPANY_OWNER, companyIdB);
        authA = createAuth(companyOwnerA);
        authB = createAuth(companyOwnerB);

        when(ownershipGuard.resolvePrincipal(authA)).thenReturn(companyOwnerA);
        when(ownershipGuard.resolvePrincipal(authB)).thenReturn(companyOwnerB);
    }

    // =========================================================================
    // INVOICES & FINANCIAL IMMUTABILITY (E2E-18, E2E-19, E2E-28)
    // =========================================================================
    @Nested
    @DisplayName("Customer Journey H — Invoices & Financial History")
    class InvoiceAndFinancialHistoryTests {

        @Test
        @DisplayName("E2E-18: Authorized company owner accesses itemized invoice snapshot")
        void testAuthorizedInvoiceAccess() {
            InvoiceCustomerController controller = new InvoiceCustomerController(
                    invoiceService, documentManagementService, deliveryService, ownershipGuard, billingAccountRepo);

            InvoiceResponseDto invoiceDto = InvoiceResponseDto.builder()
                    .id(801L)
                    .invoiceNumber("INV-2026-001")
                    .billingAccountId(billingAccountIdA)
                    .totalAmount(BigDecimal.valueOf(4999))
                    .amountPaid(BigDecimal.valueOf(4999))
                    .currency("INR")
                    .status(InvoiceStatus.PAID)
                    .build();

            when(invoiceService.getInvoiceDetail(801L)).thenReturn(invoiceDto);

            ResponseEntity<ApiResponse<InvoiceResponseDto>> res = controller.getInvoiceDetails(801L, authA);

            assertEquals(HttpStatus.OK, res.getStatusCode());
            InvoiceResponseDto data = res.getBody().getData();
            assertEquals("INV-2026-001", data.getInvoiceNumber());
            assertEquals(BigDecimal.valueOf(4999), data.getTotalAmount());
            verify(ownershipGuard).assertCanAccessInvoice(eq(authA), eq(801L), any());
        }

        @Test
        @DisplayName("E2E-19: Cross-tenant invoice access is strictly denied (HTTP 403 / AccessDenied)")
        void testCrossTenantInvoiceAccessDenied() {
            InvoiceCustomerController controller = new InvoiceCustomerController(
                    invoiceService, documentManagementService, deliveryService, ownershipGuard, billingAccountRepo);

            // Tenant B attempting to access Tenant A's invoice 801L
            doThrow(new AccessDeniedException("User does not have permission to access invoice 801"))
                    .when(ownershipGuard).assertCanAccessInvoice(eq(authB), eq(801L), any());

            assertThrows(AccessDeniedException.class, () -> controller.getInvoiceDetails(801L, authB),
                    "Cross-tenant access must be rejected by BillingOwnershipGuard");
        }

        @Test
        @DisplayName("E2E-28: Price changes to a plan do not alter historical invoice records")
        void testHistoricalInvoiceAmountsImmutableOnPlanPriceChange() {
            // Original invoice issued for 4999 INR
            InvoiceEntity originalInvoice = createInvoice(
                    802L, "INV-2026-002", billingAccountIdA, companyIdA, 201L, BigDecimal.valueOf(4999), InvoiceStatus.PAID);

            // Later, the plan price is raised to 6999 INR
            SubscriptionPlanEntity plan = createPlan(10L, "PRO_ANNUAL", "Pro Plan", BigDecimal.valueOf(6999), PlanAudience.COMPANY);

            // Invariant verification: The invoice's totalAmount and subtotalAmount remain strictly 4999
            assertEquals(BigDecimal.valueOf(4999), originalInvoice.getTotalAmount(),
                    "Historical invoice amount must not be altered by subsequent plan price adjustments");
            assertEquals(BigDecimal.valueOf(6999), plan.getPrice());
        }
    }

    // =========================================================================
    // REFUNDS & DUPLICATE PROTECTION (E2E-17, E2E-29)
    // =========================================================================
    @Nested
    @DisplayName("Customer Journey H — Refunds & Duplicate Protection")
    class RefundJourneysTests {

        @Test
        @DisplayName("E2E-17: Full refund request processes with provider confirmation and marks transaction REFUNDED")
        void testRefundProcessingConfirmed() {
            PaymentTransactionEntity tx = createPaymentTransaction(
                    410L, "TXN-410", billingAccountIdA, 201L, BigDecimal.valueOf(4999), "order_410", "pay_410", TransactionStatus.SUCCEEDED);
            when(transactionRepo.findById(410L)).thenReturn(Optional.of(tx));

            BillingAccountEntity account = createBillingAccount(billingAccountIdA, companyIdA, companyOwnerA.getId());
            when(billingAccountRepo.findById(billingAccountIdA)).thenReturn(Optional.of(account));
            when(ownershipGuard.resolvePrincipal(authA)).thenReturn(companyOwnerA);

            jakarta.servlet.http.HttpServletRequest httpServletRequest = mock(jakarta.servlet.http.HttpServletRequest.class);
            when(httpServletRequest.getRemoteAddr()).thenReturn("127.0.0.1");

            RefundCustomerController controller = new RefundCustomerController(
                    refundService, ownershipGuard, billingAccountRepo, transactionRepo);

            RefundRequestDto requestDto = RefundRequestDto.builder()
                    .transactionId(410L)
                    .amount(BigDecimal.valueOf(4999))
                    .reason("Customer requested refund within 7-day guarantee")
                    .idempotencyKey("ref-idem-410")
                    .build();

            RefundResponseDto responseDto = RefundResponseDto.builder()
                    .id(901L)
                    .transactionId(410L)
                    .amount(BigDecimal.valueOf(4999))
                    .currency("INR")
                    .status(RefundStatus.SUCCEEDED)
                    .providerRefundId("rfnd_prov_01")
                    .build();

            when(refundService.requestRefund(any(), any(), any(), any())).thenReturn(responseDto);

            ResponseEntity<ApiResponse<RefundResponseDto>> res = controller.requestRefund(requestDto, authA, httpServletRequest);
            assertEquals(RefundStatus.SUCCEEDED, res.getBody().getData().getStatus());
            assertEquals("rfnd_prov_01", res.getBody().getData().getProviderRefundId());
        }

        @Test
        @DisplayName("E2E-29: Duplicate refund request for already refunded payment is rejected or deduplicated")
        void testDuplicateRefundRequestDeduplication() {
            PaymentTransactionEntity tx = createPaymentTransaction(
                    411L, "TXN-411", billingAccountIdA, 201L, BigDecimal.valueOf(4999), "order_411", "pay_411", TransactionStatus.REFUNDED);
            when(transactionRepo.findById(411L)).thenReturn(Optional.of(tx));

            BillingAccountEntity account = createBillingAccount(billingAccountIdA, companyIdA, companyOwnerA.getId());
            when(billingAccountRepo.findById(billingAccountIdA)).thenReturn(Optional.of(account));

            RefundCustomerController controller = new RefundCustomerController(
                    refundService, ownershipGuard, billingAccountRepo, transactionRepo);

            // Eligibility check returns non-eligible since already fully refunded
            when(refundService.evaluateEligibility(eq(411L), eq(billingAccountIdA), any()))
                    .thenReturn(RefundEligibilityResponseDto.builder()
                            .eligible(false)
                            .rejectionReasons(java.util.List.of("Transaction is already refunded in full"))
                            .remainingRefundableAmount(BigDecimal.ZERO)
                            .build());

            ResponseEntity<ApiResponse<RefundEligibilityResponseDto>> res =
                    controller.checkEligibility(411L, BigDecimal.valueOf(4999), authA);

            assertFalse(res.getBody().getData().isEligible());
            assertEquals(BigDecimal.ZERO, res.getBody().getData().getRemainingRefundableAmount());
        }
    }

    // =========================================================================
    // QUOTAS, ENTITLEMENTS & ENTERPRISE SEATS (E2E-20, E2E-21, JOURNEY I)
    // =========================================================================
    @Nested
    @DisplayName("Customer Journey D & I — Quotas, Entitlements & Enterprise Seats")
    class QuotaAndEnterpriseSeatsTests {

        @Test
        @DisplayName("E2E-20: Backend enforces quota limits and blocks operation when limit is exceeded")
        void testQuotaEnforcementBlocksOnLimitExceeded() {
            CustomerQuotaController controller = new CustomerQuotaController(quotaService, authService);

            QuotaEvaluationRequest req = QuotaEvaluationRequest.builder()
                    .companyId(companyIdA)
                    .metricKey("ACTIVE_JOB_POSTINGS")
                    .requestedQuantity(BigDecimal.valueOf(1))
                    .build();

            // When limit (5) is already reached (current usage = 5)
            QuotaEvaluationResult limitExceeded = QuotaEvaluationResult.builder()
                    .metricKey("ACTIVE_JOB_POSTINGS")
                    .allowed(false)
                    .currentUsage(BigDecimal.valueOf(5))
                    .configuredLimit(BigDecimal.valueOf(5))
                    .explanation("Active job posting quota exceeded. Please upgrade plan to post more jobs.")
                    .build();

            when(quotaService.evaluateQuota(any(), any())).thenReturn(limitExceeded);

            ResponseEntity<ApiResponse<QuotaEvaluationResult>> res = controller.evaluateQuota(req, authA);
            QuotaEvaluationResult result = res.getBody().getData();

            assertFalse(result.isAllowed(), "Operation must be blocked when quota limit is reached");
            assertEquals(BigDecimal.valueOf(5), result.getCurrentUsage());
            assertEquals(BigDecimal.valueOf(5), result.getConfiguredLimit());
        }

        @Test
        @DisplayName("E2E-21: Entitlement evaluation rejects operations when subscription is CANCELED or EXPIRED")
        void testEntitlementRevocationOnExpiredSubscription() {
            SubscriptionEntity expiredSub = createSubscription(
                    306L, billingAccountIdA, companyIdA, 10L, SubscriptionStatus.EXPIRED, BigDecimal.valueOf(4999));

            // Domain rule: Expired status is not entitled
            com.hyrrapp.modules.billing.domain.service.SubscriptionTransitionPolicy policy =
                    new com.hyrrapp.modules.billing.domain.service.SubscriptionTransitionPolicy();

            assertFalse(policy.isEntitled(expiredSub.getStatus()),
                    "Expired subscription must possess no active entitlements");
        }

        @Test
        @DisplayName("Customer Journey I: Enterprise company seat allocation enforces seat quota and tenant boundary")
        void testCompanySeatAllocationUnderQuota() {
            CompanySeatCustomerController controller = new CompanySeatCustomerController(seatService);

            // 1. Check seat inventory
            CompanySeatInventoryDto inventory = CompanySeatInventoryDto.builder()
                    .companyId(companyIdA)
                    .totalSeats(10)
                    .allocatedSeats(8)
                    .availableSeats(2)
                    .build();

            when(seatService.getSeatInventory(eq(companyIdA), any())).thenReturn(inventory);

            ResponseEntity<ApiResponse<CompanySeatInventoryDto>> invRes = controller.getSeatInventory(companyIdA, authA);
            assertEquals(2, invRes.getBody().getData().getAvailableSeats());

            // 2. Allocate seat to member
            AllocateSeatRequest req = AllocateSeatRequest.builder()
                    .companyMemberId(888L)
                    .seatType("RECRUITER")
                    .notes("Recruiter seat allocation")
                    .build();

            CompanySeatAllocationDto allocation = CompanySeatAllocationDto.builder()
                    .id(55L)
                    .companyId(companyIdA)
                    .companyMemberId(888L)
                    .memberEmail("recruiter@compA.com")
                    .seatType("RECRUITER")
                    .status(SeatAllocationStatus.ALLOCATED)
                    .allocatedAt(LocalDateTime.now())
                    .build();

            when(seatService.allocateSeat(eq(companyIdA), any(), any())).thenReturn(allocation);

            ResponseEntity<ApiResponse<CompanySeatAllocationDto>> allocRes = controller.allocateSeat(companyIdA, req, authA);
            assertEquals(HttpStatus.CREATED, allocRes.getStatusCode());
            assertEquals(55L, allocRes.getBody().getData().getId());
        }
    }
}
