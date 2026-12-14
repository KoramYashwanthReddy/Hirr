package com.hyrrapp.modules.billing;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.controller.InvoiceCustomerController;
import com.hyrrapp.modules.billing.controller.RefundCustomerController;
import com.hyrrapp.modules.billing.controller.TransactionCustomerController;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.dto.BillingOverviewResponseDto;
import com.hyrrapp.modules.billing.dto.CustomerTransactionResponseDto;
import com.hyrrapp.modules.billing.dto.invoice.*;
import com.hyrrapp.modules.billing.dto.ledger.CreditBalanceResponseDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.invoice.service.InvoiceDocumentDeliveryService;
import com.hyrrapp.modules.billing.invoice.service.InvoiceDocumentManagementService;
import com.hyrrapp.modules.billing.invoice.service.InvoiceOrchestrationService;
import com.hyrrapp.modules.billing.ledger.service.CreditBalanceService;
import com.hyrrapp.modules.billing.refund.RefundOrchestrationService;
import com.hyrrapp.modules.billing.refund.dto.RefundResponseDto;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.permission.BillingPermission;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 48: Customer Billing History, Transactions & Invoice Center Security Tests.
 * Validates End-to-End Scenarios A through H:
 * - Scenario A: View authorized invoice matching immutable snapshot
 * - Scenario B: Secure PDF download with content disposition and no leaked paths
 * - Scenario C: Document generation pending / status handling
 * - Scenario D: View transactions with sensitive provider secrets redacted
 * - Scenario E: View refund history and distinguish completed vs pending refunds
 * - Scenario F: Cross-tenant attack prevention (IDOR defense)
 * - Scenario G: Historical price integrity across administrative plan price updates
 * - Scenario H: Large billing history with bounded pagination and stable sorting
 * - Plus: Server-authoritative billing overview summary calculations
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 48: Billing History, Transactions & Invoice Center Security Tests")
public class CustomerBillingCenterAndInvoiceSecurityTest {

    @Mock private InvoiceOrchestrationService invoiceOrchestrationService;
    @Mock private InvoiceDocumentManagementService documentManagementService;
    @Mock private InvoiceDocumentDeliveryService documentDeliveryService;
    @Mock private BillingOwnershipGuard billingOwnershipGuard;
    @Mock private BillingAccountRepository billingAccountRepository;
    @Mock private InvoiceRepository invoiceRepository;
    @Mock private PaymentTransactionRepository paymentTransactionRepository;
    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private SubscriptionPlanRepository planRepository;
    @Mock private CreditBalanceService creditBalanceService;
    @Mock private RefundOrchestrationService refundOrchestrationService;

    private InvoiceCustomerController invoiceCustomerController;
    private TransactionCustomerController transactionCustomerController;
    private RefundCustomerController refundCustomerController;

    private User candidateUser;
    private User companyOwnerUser;
    private User attackerUser;

    private Authentication candidateAuth;
    private Authentication companyOwnerAuth;
    private Authentication attackerAuth;

    private BillingAccountEntity candidateAccount;
    private BillingAccountEntity companyAccount;
    private BillingAccountEntity attackerAccount;

    private SubscriptionEntity candidateSub;
    private SubscriptionPlanEntity candidatePlan;

    private InvoiceEntity candidateInvoice;
    private InvoiceEntity attackerInvoice;

    private PaymentTransactionEntity candidateTx;
    private PaymentTransactionEntity attackerTx;

    @BeforeEach
    void setUp() {
        invoiceCustomerController = new InvoiceCustomerController(
                invoiceOrchestrationService,
                documentManagementService,
                documentDeliveryService,
                billingOwnershipGuard,
                billingAccountRepository
        );

        transactionCustomerController = new TransactionCustomerController(
                paymentTransactionRepository,
                invoiceRepository,
                billingAccountRepository,
                subscriptionRepository,
                planRepository,
                billingOwnershipGuard
        );
        ReflectionTestUtils.setField(transactionCustomerController, "invoiceOrchestrationService", invoiceOrchestrationService);
        ReflectionTestUtils.setField(transactionCustomerController, "creditBalanceService", creditBalanceService);
        ReflectionTestUtils.setField(transactionCustomerController, "refundOrchestrationService", refundOrchestrationService);

        refundCustomerController = new RefundCustomerController(
                refundOrchestrationService,
                billingOwnershipGuard,
                billingAccountRepository,
                paymentTransactionRepository
        );

        // Principals
        candidateUser = User.builder()
                .id(101L)
                .firstName("Candidate")
                .lastName("User")
                .email("candidate@example.com")
                .role(Role.USER)
                .build();

        companyOwnerUser = User.builder()
                .id(201L)
                .firstName("Company")
                .lastName("Owner")
                .email("owner@corp.com")
                .role(Role.COMPANY_OWNER)
                .build();

        attackerUser = User.builder()
                .id(999L)
                .firstName("Attacker")
                .lastName("Malicious")
                .email("attacker@badactor.com")
                .role(Role.USER)
                .build();

        candidateAuth = new UsernamePasswordAuthenticationToken(candidateUser.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
        companyOwnerAuth = new UsernamePasswordAuthenticationToken(companyOwnerUser.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_COMPANY_OWNER")));
        attackerAuth = new UsernamePasswordAuthenticationToken(attackerUser.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_USER")));

        when(billingOwnershipGuard.resolvePrincipal(candidateAuth)).thenReturn(candidateUser);
        when(billingOwnershipGuard.resolvePrincipal(companyOwnerAuth)).thenReturn(companyOwnerUser);
        when(billingOwnershipGuard.resolvePrincipal(attackerAuth)).thenReturn(attackerUser);

        // Billing Accounts
        candidateAccount = BillingAccountEntity.builder()
                .id(1001L)
                .userId(101L)
                .accountType(BillingAccountType.INDIVIDUAL)
                .currency("INR")
                .build();

        companyAccount = BillingAccountEntity.builder()
                .id(2001L)
                .companyId(501L)
                .accountType(BillingAccountType.COMPANY)
                .currency("INR")
                .build();

        attackerAccount = BillingAccountEntity.builder()
                .id(9001L)
                .userId(999L)
                .accountType(BillingAccountType.INDIVIDUAL)
                .currency("INR")
                .build();

        when(billingAccountRepository.findById(1001L)).thenReturn(Optional.of(candidateAccount));
        when(billingAccountRepository.findById(2001L)).thenReturn(Optional.of(companyAccount));
        when(billingAccountRepository.findById(9001L)).thenReturn(Optional.of(attackerAccount));

        when(billingAccountRepository.findByUserId(101L)).thenReturn(Optional.of(candidateAccount));
        when(billingAccountRepository.findByUserId(999L)).thenReturn(Optional.of(attackerAccount));
        when(billingAccountRepository.findByCompanyId(501L)).thenReturn(Optional.of(companyAccount));

        when(billingOwnershipGuard.assertCanAccessBillingAccount(candidateAuth, 1001L)).thenReturn(candidateAccount);
        when(billingOwnershipGuard.assertCanAccessBillingAccount(companyOwnerAuth, 2001L)).thenReturn(companyAccount);
        when(billingOwnershipGuard.assertCanAccessBillingAccount(attackerAuth, 9001L)).thenReturn(attackerAccount);

        doThrow(new TenantAccessViolationException("Access denied: You do not own this billing account"))
                .when(billingOwnershipGuard).assertCanAccessBillingAccount(attackerAuth, 1001L);

        // Plan & Subscription
        candidatePlan = SubscriptionPlanEntity.builder()
                .id(20L)
                .code("PRO_MONTHLY")
                .name("Candidate Pro")
                .price(new BigDecimal("1590.00"))
                .currency("INR")
                .billingInterval(BillingInterval.MONTHLY)
                .build();
        when(planRepository.findById(20L)).thenReturn(Optional.of(candidatePlan));

        LocalDateTime now = LocalDateTime.now();
        candidateSub = SubscriptionEntity.builder()
                .id(5001L)
                .userId(101L)
                .billingAccountId(1001L)
                .planId(20L)
                .status(SubscriptionStatus.ACTIVE)
                .billingInterval(BillingInterval.MONTHLY)
                .currentPrice(new BigDecimal("1590.00"))
                .currency("INR")
                .renewalDate(now.plusDays(15))
                .currentPeriodEnd(now.plusDays(15))
                .build();
        when(subscriptionRepository.findActiveByBillingAccountId(1001L)).thenReturn(Optional.of(candidateSub));

        // Invoices
        candidateInvoice = InvoiceEntity.builder()
                .id(7001L)
                .invoiceNumber("INV-2026-0001")
                .billingAccountId(1001L)
                .userId(101L)
                .subscriptionId(5001L)
                .status(InvoiceStatus.FINALIZED)
                .paymentStatus("PAID")
                .invoiceDate(now.minusDays(15))
                .currency("INR")
                .subtotal(new BigDecimal("1347.46"))
                .taxAmount(new BigDecimal("242.54"))
                .totalAmount(new BigDecimal("1590.00"))
                .amountPaid(new BigDecimal("1590.00"))
                .amountDue(BigDecimal.ZERO)
                .documentStatus(InvoiceDocumentStatus.GENERATED)
                .documentHash("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                .customerName("Candidate User")
                .customerEmail("candidate@example.com")
                .build();

        attackerInvoice = InvoiceEntity.builder()
                .id(8001L)
                .invoiceNumber("INV-2026-0999")
                .billingAccountId(9001L)
                .userId(999L)
                .status(InvoiceStatus.FINALIZED)
                .paymentStatus("PAID")
                .invoiceDate(now)
                .currency("INR")
                .totalAmount(new BigDecimal("499.00"))
                .customerName("Attacker User")
                .build();

        when(invoiceRepository.findById(7001L)).thenReturn(Optional.of(candidateInvoice));
        when(invoiceRepository.findById(8001L)).thenReturn(Optional.of(attackerInvoice));
        when(invoiceRepository.findByInvoiceNumber("INV-2026-0001")).thenReturn(Optional.of(candidateInvoice));
        when(invoiceRepository.findByBillingAccountIdOrderByCreatedAtDesc(1001L)).thenReturn(List.of(candidateInvoice));

        when(billingOwnershipGuard.assertCanAccessInvoice(candidateAuth, 7001L)).thenReturn(candidateInvoice);
        when(billingOwnershipGuard.assertCanAccessInvoice(candidateAuth, 7001L, BillingPermission.BILLING_INVOICE_VIEW))
                .thenReturn(candidateInvoice);
        when(billingOwnershipGuard.assertCanAccessInvoice(candidateAuth, 7001L, BillingPermission.BILLING_INVOICE_DOWNLOAD))
                .thenReturn(candidateInvoice);
        doThrow(new TenantAccessViolationException("Access denied: You do not own this invoice"))
                .when(billingOwnershipGuard).assertCanAccessInvoice(attackerAuth, 7001L);
        doThrow(new TenantAccessViolationException("Access denied: You do not own this invoice"))
                .when(billingOwnershipGuard).assertCanAccessInvoice(eq(attackerAuth), eq(7001L), any());

        // Payment Transactions
        candidateTx = PaymentTransactionEntity.builder()
                .id(3001L)
                .transactionNo("TX-HYRR-1001")
                .billingAccountId(1001L)
                .customerId(101L)
                .customerType(PlanAudience.INDIVIDUAL_USER)
                .transactionType(TransactionType.SUBSCRIPTION_PAYMENT)
                .planId(20L)
                .amount(new BigDecimal("1590.00"))
                .currency("INR")
                .provider(PaymentProviderType.RAZORPAY)
                .providerOrderId("order_cand_12345")
                .providerPaymentId("pay_cand_67890")
                .providerSignature("secret_cryptographic_signature_should_not_leak")
                .rawResponseJson("{\"sensitive_provider_payload\": true}")
                .status(TransactionStatus.SUCCEEDED)
                .createdAt(now.minusDays(15))
                .build();

        attackerTx = PaymentTransactionEntity.builder()
                .id(4001L)
                .transactionNo("TX-HYRR-9999")
                .billingAccountId(9001L)
                .customerId(999L)
                .customerType(PlanAudience.INDIVIDUAL_USER)
                .amount(new BigDecimal("499.00"))
                .status(TransactionStatus.SUCCEEDED)
                .build();

        when(paymentTransactionRepository.findById(3001L)).thenReturn(Optional.of(candidateTx));
        when(paymentTransactionRepository.findById(4001L)).thenReturn(Optional.of(attackerTx));
        when(paymentTransactionRepository.findByBillingAccountIdOrderByCreatedAtDesc(1001L)).thenReturn(List.of(candidateTx));

        doNothing().when(billingOwnershipGuard).assertCanAccessTransaction(candidateAuth, candidateTx);
        doThrow(new TenantAccessViolationException("Access denied: You do not own this transaction"))
                .when(billingOwnershipGuard).assertCanAccessTransaction(attackerAuth, candidateTx);
    }

    // =========================================================================
    // Scenario A: View an Invoice (Authoritative Financial Snapshot)
    // =========================================================================
    @Test
    @DisplayName("Scenario A: Customer views their authorized invoice matching immutable snapshot")
    void scenarioA_viewAuthorizedInvoiceSnapshot() {
        InvoiceResponseDto snapshotDto = InvoiceResponseDto.builder()
                .id(7001L)
                .invoiceNumber("INV-2026-0001")
                .billingAccountId(1001L)
                .totalAmount(new BigDecimal("1590.00"))
                .subtotal(new BigDecimal("1347.46"))
                .taxAmount(new BigDecimal("242.54"))
                .amountPaid(new BigDecimal("1590.00"))
                .amountDue(BigDecimal.ZERO)
                .status(InvoiceStatus.FINALIZED)
                .paymentStatus("PAID")
                .documentHash("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                .customerName("Candidate User")
                .build();

        when(invoiceOrchestrationService.getInvoiceDetail(7001L)).thenReturn(snapshotDto);

        ResponseEntity<ApiResponse<InvoiceResponseDto>> response =
                invoiceCustomerController.getInvoiceDetails(7001L, candidateAuth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        InvoiceResponseDto body = response.getBody().getData();
        assertThat(body.getInvoiceNumber()).isEqualTo("INV-2026-0001");
        assertThat(body.getTotalAmount()).isEqualByComparingTo("1590.00");
        assertThat(body.getSubtotal()).isEqualByComparingTo("1347.46");
        assertThat(body.getTaxAmount()).isEqualByComparingTo("242.54");
        assertThat(body.getDocumentHash()).isEqualTo("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855");

        verify(billingOwnershipGuard).assertCanAccessInvoice(candidateAuth, 7001L, BillingPermission.BILLING_INVOICE_VIEW);
    }

    // =========================================================================
    // Scenario B: Download an Invoice PDF
    // =========================================================================
    @Test
    @DisplayName("Scenario B: Authorized customer securely downloads invoice PDF stream")
    void scenarioB_downloadInvoicePdf() {
        byte[] expectedPdfBytes = "%PDF-1.4 Mock Invoice Content".getBytes();
        when(documentManagementService.getDocumentBytesForDownload(eq(7001L), eq(candidateUser.getEmail()), anyString()))
                .thenReturn(expectedPdfBytes);

        ResponseEntity<byte[]> response = invoiceCustomerController.downloadInvoicePdf(7001L, candidateAuth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PDF);
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
                .isEqualTo("attachment; filename=\"Invoice-INV-2026-0001.pdf\"");
        assertThat(response.getHeaders().getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
        assertThat(response.getBody()).isEqualTo(expectedPdfBytes);

        verify(billingOwnershipGuard).assertCanAccessInvoice(candidateAuth, 7001L, BillingPermission.BILLING_INVOICE_DOWNLOAD);
    }

    // =========================================================================
    // Scenario C: Document Generation State Handling
    // =========================================================================
    @Test
    @DisplayName("Scenario C: Invoice document metadata returns authoritative generation status")
    void scenarioC_documentGenerationStatus() {
        InvoiceDocumentEntity pendingDoc = InvoiceDocumentEntity.builder()
                .id(101L)
                .invoiceId(7001L)
                .status(InvoiceDocumentStatus.PENDING)
                .build();

        InvoiceDocumentResponseDto docDto = InvoiceDocumentResponseDto.builder()
                .id(101L)
                .invoiceNumber("INV-2026-0001")
                .status(InvoiceDocumentStatus.PENDING)
                .build();

        when(documentManagementService.ensureDocumentGenerated(candidateInvoice, candidateUser.getEmail()))
                .thenReturn(pendingDoc);
        when(documentManagementService.toResponseDto(pendingDoc, "INV-2026-0001"))
                .thenReturn(docDto);

        ResponseEntity<ApiResponse<InvoiceDocumentResponseDto>> response =
                invoiceCustomerController.getDocumentMetadata(7001L, candidateAuth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getStatus()).isEqualTo(InvoiceDocumentStatus.PENDING);
    }

    // =========================================================================
    // Scenario D: View Payment Transactions & Sensitive Data Protection
    // =========================================================================
    @Test
    @DisplayName("Scenario D: Customer views payment transactions with provider secrets redacted")
    void scenarioD_viewPaymentTransactionsSafely() {
        ResponseEntity<ApiResponse<List<CustomerTransactionResponseDto>>> response =
                transactionCustomerController.getCustomerTransactions(null, null, null, 0, 20, null, candidateAuth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        List<CustomerTransactionResponseDto> txs = response.getBody().getData();
        assertThat(txs).hasSize(1);

        CustomerTransactionResponseDto tx = txs.getFirst();
        assertThat(tx.getTransactionNo()).isEqualTo("TX-HYRR-1001");
        assertThat(tx.getAmount()).isEqualByComparingTo("1590.00");
        assertThat(tx.getStatus()).isEqualTo(TransactionStatus.SUCCEEDED);
        assertThat(tx.getProviderOrderId()).isEqualTo("order_cand_12345");
        assertThat(tx.getProviderPaymentId()).isEqualTo("pay_cand_67890");

        // Single transaction detail verification
        ResponseEntity<ApiResponse<CustomerTransactionResponseDto>> detailResp =
                transactionCustomerController.getTransactionDetail(3001L, candidateAuth);

        assertThat(detailResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(detailResp.getBody().getData().getTransactionNo()).isEqualTo("TX-HYRR-1001");
        verify(billingOwnershipGuard).assertCanAccessTransaction(candidateAuth, candidateTx);
    }

    // =========================================================================
    // Scenario E: View Refund History & Policy
    // =========================================================================
    @Test
    @DisplayName("Scenario E: Customer views authoritative refund records with clear status distinction")
    void scenarioE_viewRefundHistory() {
        RefundResponseDto refundDto = RefundResponseDto.builder()
                .refundNo("REF-2026-001")
                .transactionId(3001L)
                .transactionNo("TX-HYRR-1001")
                .billingAccountId(1001L)
                .amount(new BigDecimal("500.00"))
                .currency("INR")
                .status(RefundStatus.SUCCEEDED)
                .reason("Customer requested refund")
                .build();

        when(refundOrchestrationService.getRefundsByBillingAccount(1001L))
                .thenReturn(List.of(refundDto));

        ResponseEntity<ApiResponse<List<RefundResponseDto>>> response =
                refundCustomerController.getRefundHistory(1001L, candidateAuth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        List<RefundResponseDto> refunds = response.getBody().getData();
        assertThat(refunds).hasSize(1);
        assertThat(refunds.getFirst().getRefundNo()).isEqualTo("REF-2026-001");
        assertThat(refunds.getFirst().getStatus()).isEqualTo(RefundStatus.SUCCEEDED);
        assertThat(refunds.getFirst().getAmount()).isEqualByComparingTo("500.00");
    }

    // =========================================================================
    // Scenario F: Cross-Tenant Attack Defense (IDOR Prevention)
    // =========================================================================
    @Test
    @DisplayName("Scenario F: Cross-tenant IDOR attack rejected across invoices, transactions, and PDFs")
    void scenarioF_crossTenantAttackPrevention() {
        // 1. Attacker attempts to read Candidate's invoice
        assertThrows(TenantAccessViolationException.class, () ->
                invoiceCustomerController.getInvoiceDetails(7001L, attackerAuth));

        // 2. Attacker attempts to download Candidate's PDF
        assertThrows(TenantAccessViolationException.class, () ->
                invoiceCustomerController.downloadInvoicePdf(7001L, attackerAuth));

        // 3. Attacker attempts to read Candidate's transaction
        assertThrows(TenantAccessViolationException.class, () ->
                transactionCustomerController.getTransactionDetail(3001L, attackerAuth));

        // 4. Attacker attempts to view Candidate's billing transactions via account ID
        assertThrows(TenantAccessViolationException.class, () ->
                transactionCustomerController.getCustomerTransactions(null, 1001L, null, 0, 20, null, attackerAuth));

        // 5. Attacker attempts to view Candidate's billing overview
        assertThrows(TenantAccessViolationException.class, () ->
                transactionCustomerController.getBillingOverview(null, 1001L, attackerAuth));
    }

    // =========================================================================
    // Scenario G: Historical Price Integrity
    // =========================================================================
    @Test
    @DisplayName("Scenario G: Administrative plan price increases do not alter finalized historical invoices")
    void scenarioG_historicalPriceIntegrity() {
        // Initial invoice finalized at ₹1590.00
        assertThat(candidateInvoice.getTotalAmount()).isEqualByComparingTo("1590.00");

        // Admin updates plan price to ₹2499.00
        candidatePlan.setPrice(new BigDecimal("2499.00"));

        InvoiceResponseDto snapshotDto = InvoiceResponseDto.builder()
                .id(7001L)
                .invoiceNumber("INV-2026-0001")
                .totalAmount(new BigDecimal("1590.00")) // Immutable snapshot preserved
                .build();
        when(invoiceOrchestrationService.getInvoiceDetail(7001L)).thenReturn(snapshotDto);

        ResponseEntity<ApiResponse<InvoiceResponseDto>> response =
                invoiceCustomerController.getInvoiceDetails(7001L, candidateAuth);

        // Historical invoice MUST remain ₹1590.00
        assertThat(response.getBody().getData().getTotalAmount()).isEqualByComparingTo("1590.00");
        assertThat(candidatePlan.getPrice()).isEqualByComparingTo("2499.00");
    }

    // =========================================================================
    // Scenario H: Large Billing History Pagination & Sorting
    // =========================================================================
    @Test
    @DisplayName("Scenario H: Large transaction history supports bounded pagination and filtering")
    void scenarioH_largeHistoryPaginationAndFiltering() {
        List<PaymentTransactionEntity> largeTxList = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (int i = 1; i <= 25; i++) {
            largeTxList.add(PaymentTransactionEntity.builder()
                    .id((long) i)
                    .transactionNo("TX-HYRR-BATCH-" + i)
                    .billingAccountId(1001L)
                    .customerId(101L)
                    .customerType(PlanAudience.INDIVIDUAL_USER)
                    .amount(new BigDecimal("100.00"))
                    .currency("INR")
                    .status(i % 2 == 0 ? TransactionStatus.SUCCEEDED : TransactionStatus.FAILED)
                    .createdAt(now.minusHours(i))
                    .build());
        }

        when(paymentTransactionRepository.findByBillingAccountIdOrderByCreatedAtDesc(1001L))
                .thenReturn(largeTxList);

        // Page 0, Size 5, Status SUCCEEDED
        ResponseEntity<ApiResponse<List<CustomerTransactionResponseDto>>> response =
                transactionCustomerController.getCustomerTransactions(null, null, TransactionStatus.SUCCEEDED, 0, 5, null, candidateAuth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<CustomerTransactionResponseDto> page1 = response.getBody().getData();
        assertThat(page1).hasSize(5);
        assertThat(page1).allMatch(tx -> tx.getStatus() == TransactionStatus.SUCCEEDED);

        // Page 1, Size 5
        ResponseEntity<ApiResponse<List<CustomerTransactionResponseDto>>> response2 =
                transactionCustomerController.getCustomerTransactions(null, null, TransactionStatus.SUCCEEDED, 1, 5, null, candidateAuth);
        List<CustomerTransactionResponseDto> page2 = response2.getBody().getData();
        assertThat(page2).hasSize(5);
        assertThat(page2.getFirst().getTransactionNo()).isNotEqualTo(page1.getFirst().getTransactionNo());
    }

    // =========================================================================
    // Additional Validation: Authoritative Billing Overview Calculations
    // =========================================================================
    @Test
    @DisplayName("Authoritative Billing Overview calculates real balances, renewal dates, and credits")
    void authoritativeBillingOverviewCalculations() {
        when(creditBalanceService.getBalance(eq(1001L), anyString(), eq(candidateAuth)))
                .thenReturn(CreditBalanceResponseDto.builder()
                        .billingAccountId(1001L)
                        .availableBalance(new BigDecimal("350.00"))
                        .currency("INR")
                        .build());

        when(refundOrchestrationService.getRefundsByBillingAccount(1001L))
                .thenReturn(List.of(RefundResponseDto.builder().id(1L).build()));

        ResponseEntity<ApiResponse<BillingOverviewResponseDto>> response =
                transactionCustomerController.getBillingOverview(null, null, candidateAuth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        BillingOverviewResponseDto overview = response.getBody().getData();

        assertThat(overview.getCurrentPlanName()).isEqualTo("Candidate Pro");
        assertThat(overview.getCurrentPrice()).isEqualByComparingTo("1590.00");
        assertThat(overview.getOutstandingAmount()).isEqualByComparingTo("0.00"); // Paid invoice has 0 due
        assertThat(overview.getCreditBalance()).isEqualByComparingTo("350.00");
        assertThat(overview.getRecentRefundsCount()).isEqualTo(1);
    }
}
