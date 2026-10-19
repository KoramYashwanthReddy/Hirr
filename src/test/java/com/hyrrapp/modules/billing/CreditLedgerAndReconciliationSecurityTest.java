package com.hyrrapp.modules.billing;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.domain.exception.DuplicateFinancialPostingException;
import com.hyrrapp.modules.billing.domain.exception.InsufficientCreditBalanceException;
import com.hyrrapp.modules.billing.domain.exception.InvalidFinancialAdjustmentException;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.dto.ledger.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.ledger.service.*;
import com.hyrrapp.modules.billing.reconciliation.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class CreditLedgerAndReconciliationSecurityTest {

    @Mock
    private FinancialLedgerEntryRepository ledgerEntryRepository;

    @Mock
    private AccountCreditBalanceRepository creditBalanceRepository;

    @Mock
    private BillingAccountRepository billingAccountRepository;

    @Mock
    private FinancialAdjustmentRepository adjustmentRepository;

    @Mock
    private PaymentTransactionRepository paymentTransactionRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private RefundRepository refundRepository;

    @Mock
    private ReconciliationDiscrepancyRepository discrepancyRepository;

    @Mock
    private BillingOwnershipGuard billingOwnershipGuard;

    @Mock
    private Authentication authentication;

    private FinancialLedgerPostingServiceImpl postingService;
    private CreditBalanceServiceImpl creditBalanceService;
    private FinancialAdjustmentServiceImpl adjustmentService;
    private FinancialReconciliationServiceImpl reconciliationService;

    private BillingAccountEntity testAccount;
    private AccountCreditBalanceEntity testBalance;
    private User testUser;

    @BeforeEach
    void setUp() {
        postingService = new FinancialLedgerPostingServiceImpl(
                ledgerEntryRepository,
                creditBalanceRepository,
                billingAccountRepository
        );

        creditBalanceService = new CreditBalanceServiceImpl(
                creditBalanceRepository,
                ledgerEntryRepository,
                postingService,
                billingOwnershipGuard
        );

        adjustmentService = new FinancialAdjustmentServiceImpl(
                adjustmentRepository,
                postingService
        );

        reconciliationService = new FinancialReconciliationServiceImpl(
                ledgerEntryRepository,
                creditBalanceRepository,
                adjustmentRepository,
                paymentTransactionRepository,
                invoiceRepository,
                refundRepository,
                discrepancyRepository,
                postingService
        );

        testUser = new User();
        testUser.setId(101L);
        testUser.setEmail("developer@hyrrapp.com");

        testAccount = BillingAccountEntity.builder()
                .id(1L)
                .userId(101L)
                .companyId(201L)
                .currency("USD")
                .status(BillingAccountStatus.ACTIVE)
                .accountType(BillingAccountType.INDIVIDUAL)
                .build();

        testBalance = AccountCreditBalanceEntity.builder()
                .id(10L)
                .billingAccountId(1L)
                .currency("USD")
                .availableBalance(new BigDecimal("100.00"))
                .pendingBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .lifetimeGranted(new BigDecimal("150.00"))
                .lifetimeConsumed(new BigDecimal("50.00"))
                .lifetimeRefunded(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .lastEntryReference("ENT-TEST-001")
                .updatedAt(LocalDateTime.now())
                .build();
    }

    // =========================================================================
    // 1. FINANCIAL LEDGER POSTING & AUTHORITATIVE BALANCES
    // =========================================================================

    @Test
    @DisplayName("Should post credit entry and authoritatively update customer credit balance")
    void testPostCreditEntry_AuthoritativeBalanceUpdated() {
        when(ledgerEntryRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
        when(billingAccountRepository.findById(1L)).thenReturn(Optional.of(testAccount));
        when(creditBalanceRepository.findByBillingAccountIdAndCurrencyForUpdate(1L, "USD"))
                .thenReturn(Optional.of(testBalance));
        when(ledgerEntryRepository.save(any(FinancialLedgerEntryEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        FinancialLedgerEntryEntity entry = postingService.postEntry(
                1L,
                FinancialLedgerAccountCategory.CUSTOMER_CREDIT,
                FinancialLedgerEntryType.CREDIT_GRANTED,
                FinancialLedgerDirection.CREDIT,
                new BigDecimal("50.00"),
                "USD",
                "IDEMP-CREDIT-001",
                "MANUAL",
                "REF-001",
                "Goodwill loyalty bonus",
                null,
                null,
                "admin@hyrrapp.com"
        );

        assertNotNull(entry);
        assertEquals(FinancialLedgerDirection.CREDIT, entry.getDirection());
        assertEquals(new BigDecimal("50.00"), entry.getAmount());
        assertEquals(new BigDecimal("50.00"), entry.getSignedAmount());
        assertEquals(new BigDecimal("150.00"), entry.getBalanceAfter());
        assertEquals("USD", entry.getCurrency());
        assertEquals(101L, entry.getUserId());
        assertEquals(201L, entry.getCompanyId());

        // Verify balance projection updated
        assertEquals(new BigDecimal("150.00"), testBalance.getAvailableBalance());
        assertEquals(new BigDecimal("200.00"), testBalance.getLifetimeGranted());
        verify(creditBalanceRepository, times(1)).save(testBalance);
    }

    @Test
    @DisplayName("Should post debit entry and deduct authoritative credit balance")
    void testPostDebitEntry_AuthoritativeBalanceDeducted() {
        when(ledgerEntryRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
        when(billingAccountRepository.findById(1L)).thenReturn(Optional.of(testAccount));
        when(creditBalanceRepository.findByBillingAccountIdAndCurrencyForUpdate(1L, "USD"))
                .thenReturn(Optional.of(testBalance));
        when(ledgerEntryRepository.save(any(FinancialLedgerEntryEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        FinancialLedgerEntryEntity entry = postingService.postEntry(
                1L,
                FinancialLedgerAccountCategory.CUSTOMER_CREDIT,
                FinancialLedgerEntryType.CREDIT_APPLIED,
                FinancialLedgerDirection.DEBIT,
                new BigDecimal("30.00"),
                "USD",
                "IDEMP-DEBIT-001",
                "INVOICE",
                "INV-999",
                "Applied to invoice INV-999",
                null,
                null,
                "customer@hyrrapp.com"
        );

        assertNotNull(entry);
        assertEquals(FinancialLedgerDirection.DEBIT, entry.getDirection());
        assertEquals(new BigDecimal("30.00"), entry.getAmount());
        assertEquals(new BigDecimal("-30.00"), entry.getSignedAmount());
        assertEquals(new BigDecimal("70.00"), entry.getBalanceAfter());

        // Verify balance projection deducted
        assertEquals(new BigDecimal("70.00"), testBalance.getAvailableBalance());
        assertEquals(new BigDecimal("80.00"), testBalance.getLifetimeConsumed());
        verify(creditBalanceRepository, times(1)).save(testBalance);
    }

    @Test
    @DisplayName("Should enforce idempotency and return existing financial entry on retry")
    void testPostEntry_IdempotencyProtection() {
        FinancialLedgerEntryEntity existing = FinancialLedgerEntryEntity.builder()
                .id(55L)
                .entryReference("FLE-202610-000055")
                .billingAccountId(1L)
                .accountCategory(FinancialLedgerAccountCategory.CUSTOMER_CREDIT)
                .entryType(FinancialLedgerEntryType.CREDIT_GRANTED)
                .direction(FinancialLedgerDirection.CREDIT)
                .amount(new BigDecimal("100.00"))
                .signedAmount(new BigDecimal("100.00"))
                .currency("USD")
                .idempotencyKey("DUPLICATE-KEY-XYZ")
                .build();

        when(ledgerEntryRepository.findByIdempotencyKey("DUPLICATE-KEY-XYZ"))
                .thenReturn(Optional.of(existing));

        FinancialLedgerEntryEntity result = postingService.postEntry(
                1L,
                FinancialLedgerAccountCategory.CUSTOMER_CREDIT,
                FinancialLedgerEntryType.CREDIT_GRANTED,
                FinancialLedgerDirection.CREDIT,
                new BigDecimal("100.00"),
                "USD",
                "DUPLICATE-KEY-XYZ",
                "PAYMENT",
                "PAY-1",
                "Duplicate payment retry",
                null,
                null,
                "system"
        );

        assertSame(existing, result);
        verify(ledgerEntryRepository, never()).save(any());
        verify(creditBalanceRepository, never()).findByBillingAccountIdAndCurrencyForUpdate(anyLong(), anyString());
    }

    @Test
    @DisplayName("Should reject posting with zero or negative financial amount")
    void testPostEntry_RejectsNegativeAmount() {
        assertThrows(IllegalArgumentException.class, () ->
                postingService.postEntry(
                        1L,
                        FinancialLedgerAccountCategory.CUSTOMER_CREDIT,
                        FinancialLedgerEntryType.CREDIT_GRANTED,
                        FinancialLedgerDirection.CREDIT,
                        new BigDecimal("-15.00"),
                        "USD",
                        "KEY-NEG",
                        "PAYMENT",
                        "PAY-2",
                        "Invalid negative",
                        null,
                        null,
                        "system"
                )
        );
    }

    // =========================================================================
    // 2. CREDIT APPLICATION & CONCURRENCY CONTROLS
    // =========================================================================

    @Test
    @DisplayName("Should successfully apply customer credit when balance is sufficient")
    void testApplyCredit_Success() {
        when(creditBalanceRepository.findByBillingAccountIdAndCurrencyForUpdate(1L, "USD"))
                .thenReturn(Optional.of(testBalance));
        when(billingAccountRepository.findById(1L)).thenReturn(Optional.of(testAccount));
        when(ledgerEntryRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
        when(ledgerEntryRepository.save(any(FinancialLedgerEntryEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ApplyCreditRequestDto request = ApplyCreditRequestDto.builder()
                .billingAccountId(1L)
                .amountToApply(new BigDecimal("40.00"))
                .currency("USD")
                .targetInvoiceNumber("INV-2026-100")
                .idempotencyKey("IDEMP-APPLY-40")
                .businessReason("Applied at checkout")
                .build();

        ApplyCreditResultDto result = creditBalanceService.applyCredit(request, authentication);

        assertNotNull(result);
        assertEquals(new BigDecimal("40.00"), result.getAmountApplied());
        assertEquals(new BigDecimal("60.00"), result.getBalanceAfter());
        assertEquals("USD", result.getCurrency());
        verify(billingOwnershipGuard, times(1)).assertCanManageBillingAccount(authentication, 1L);
    }

    @Test
    @DisplayName("Should reject credit application when balance is insufficient")
    void testApplyCredit_InsufficientBalance_ThrowsException() {
        when(billingAccountRepository.findById(1L)).thenReturn(Optional.of(testAccount));
        when(creditBalanceRepository.findByBillingAccountIdAndCurrencyForUpdate(1L, "USD"))
                .thenReturn(Optional.of(testBalance)); // Available is 100.00

        ApplyCreditRequestDto request = ApplyCreditRequestDto.builder()
                .billingAccountId(1L)
                .amountToApply(new BigDecimal("150.00")) // Exceeds 100.00
                .currency("USD")
                .targetInvoiceNumber("INV-2026-101")
                .idempotencyKey("IDEMP-APPLY-150")
                .build();

        InsufficientCreditBalanceException ex = assertThrows(
                InsufficientCreditBalanceException.class,
                () -> creditBalanceService.applyCredit(request, authentication)
        );

        assertTrue(ex.getMessage().contains("Insufficient credit balance"));
    }

    @Test
    @DisplayName("Should reject credit application with currency mismatch")
    void testApplyCredit_CurrencyMismatch_ThrowsException() {
        testAccount.setCurrency("EUR");
        when(billingAccountRepository.findById(1L)).thenReturn(Optional.of(testAccount));

        ApplyCreditRequestDto request = ApplyCreditRequestDto.builder()
                .billingAccountId(1L)
                .amountToApply(new BigDecimal("20.00"))
                .currency("USD") // Mismatched from EUR
                .build();

        assertThrows(IllegalArgumentException.class, () ->
                creditBalanceService.applyCredit(request, authentication)
        );
    }

    @Test
    @DisplayName("Should reject credit access for cross-tenant IDOR attack")
    void testApplyCredit_UnauthorizedAccess_ThrowsTenantException() {
        doThrow(new TenantAccessViolationException("Cross-tenant access denied"))
                .when(billingOwnershipGuard).assertCanManageBillingAccount(authentication, 999L);

        ApplyCreditRequestDto request = ApplyCreditRequestDto.builder()
                .billingAccountId(999L)
                .amountToApply(new BigDecimal("10.00"))
                .currency("USD")
                .build();

        assertThrows(TenantAccessViolationException.class, () ->
                creditBalanceService.applyCredit(request, authentication)
        );
    }

    // =========================================================================
    // 3. FINANCIAL ADJUSTMENT ENGINE & SEGREGATION OF DUTIES
    // =========================================================================

    @Test
    @DisplayName("Should request financial adjustment and put into PENDING_APPROVAL status")
    void testRequestAdjustment_CreatesPendingApproval() {
        when(adjustmentRepository.save(any(FinancialAdjustmentEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        FinancialAdjustmentRequestDto req = FinancialAdjustmentRequestDto.builder()
                .billingAccountId(1L)
                .adjustmentType(FinancialAdjustmentType.GOODWILL_CREDIT)
                .amount(new BigDecimal("75.00"))
                .currency("USD")
                .reason("Platform downtime compensation")
                .build();

        FinancialAdjustmentResponseDto response = adjustmentService.requestAdjustment(req, "support_agent@hyrrapp.com");

        assertNotNull(response);
        assertEquals(FinancialAdjustmentStatus.PENDING_APPROVAL, response.getStatus());
        assertEquals("support_agent@hyrrapp.com", response.getRequestedBy());
        assertEquals(new BigDecimal("75.00"), response.getAmount());
        assertNotNull(response.getAdjustmentReference());
    }

    @Test
    @DisplayName("Should enforce segregation of duties: Requestor cannot approve their own adjustment")
    void testApproveAdjustment_SegregationOfDuties_ThrowsException() {
        FinancialAdjustmentEntity adj = FinancialAdjustmentEntity.builder()
                .id(20L)
                .adjustmentReference("ADJ-202610-000020")
                .billingAccountId(1L)
                .adjustmentType(FinancialAdjustmentType.GOODWILL_CREDIT)
                .amount(new BigDecimal("100.00"))
                .currency("USD")
                .status(FinancialAdjustmentStatus.PENDING_APPROVAL)
                .requestedBy("rogue_operator@hyrrapp.com")
                .build();

        when(adjustmentRepository.findById(20L)).thenReturn(Optional.of(adj));

        FinancialAdjustmentApprovalDto approval = FinancialAdjustmentApprovalDto.builder()
                .approved(true)
                .approvalNotes("Self approval attempt")
                .build();

        InvalidFinancialAdjustmentException ex = assertThrows(
                InvalidFinancialAdjustmentException.class,
                () -> adjustmentService.approveAdjustment(20L, approval, "rogue_operator@hyrrapp.com")
        );

        assertTrue(ex.getMessage().contains("Segregation of duties violation"));
        assertEquals(FinancialAdjustmentStatus.PENDING_APPROVAL, adj.getStatus());
    }

    @Test
    @DisplayName("Should approve adjustment by distinct senior operator and post ledger entry")
    void testApproveAdjustment_Success_PostsLedgerEntry() {
        FinancialAdjustmentEntity adj = FinancialAdjustmentEntity.builder()
                .id(21L)
                .adjustmentReference("ADJ-202610-000021")
                .billingAccountId(1L)
                .adjustmentType(FinancialAdjustmentType.GOODWILL_CREDIT)
                .amount(new BigDecimal("50.00"))
                .currency("USD")
                .status(FinancialAdjustmentStatus.PENDING_APPROVAL)
                .requestedBy("support_agent@hyrrapp.com")
                .build();

        when(adjustmentRepository.findById(21L)).thenReturn(Optional.of(adj));
        when(billingAccountRepository.findById(1L)).thenReturn(Optional.of(testAccount));
        when(creditBalanceRepository.findByBillingAccountIdAndCurrencyForUpdate(1L, "USD"))
                .thenReturn(Optional.of(testBalance));
        when(ledgerEntryRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
        when(ledgerEntryRepository.save(any(FinancialLedgerEntryEntity.class)))
                .thenAnswer(inv -> {
                    FinancialLedgerEntryEntity e = inv.getArgument(0);
                    e.setId(888L);
                    return e;
                });
        when(adjustmentRepository.save(any(FinancialAdjustmentEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        FinancialAdjustmentApprovalDto approval = FinancialAdjustmentApprovalDto.builder()
                .approved(true)
                .approvalNotes("Approved by finance director")
                .build();

        FinancialAdjustmentResponseDto response = adjustmentService.approveAdjustment(21L, approval, "finance_director@hyrrapp.com");

        assertNotNull(response);
        assertEquals(FinancialAdjustmentStatus.POSTED, response.getStatus());
        assertEquals("finance_director@hyrrapp.com", response.getApprovedBy());
        assertEquals(888L, response.getLedgerEntryId());
        assertNotNull(response.getApprovedAt());
        assertNotNull(response.getPostedAt());
    }

    @Test
    @DisplayName("Should reject adjustment and not post financial ledger entry")
    void testApproveAdjustment_Rejected_DoesNotPost() {
        FinancialAdjustmentEntity adj = FinancialAdjustmentEntity.builder()
                .id(22L)
                .adjustmentReference("ADJ-202610-000022")
                .billingAccountId(1L)
                .adjustmentType(FinancialAdjustmentType.MANUAL_CREDIT)
                .amount(new BigDecimal("500.00"))
                .currency("USD")
                .status(FinancialAdjustmentStatus.PENDING_APPROVAL)
                .requestedBy("support_agent@hyrrapp.com")
                .build();

        when(adjustmentRepository.findById(22L)).thenReturn(Optional.of(adj));
        when(adjustmentRepository.save(any(FinancialAdjustmentEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        FinancialAdjustmentApprovalDto approval = FinancialAdjustmentApprovalDto.builder()
                .approved(false)
                .approvalNotes("Insufficient documentation for large credit")
                .build();

        FinancialAdjustmentResponseDto response = adjustmentService.approveAdjustment(22L, approval, "finance_admin@hyrrapp.com");

        assertNotNull(response);
        assertEquals(FinancialAdjustmentStatus.REJECTED, response.getStatus());
        assertNull(response.getLedgerEntryId());
        verify(ledgerEntryRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should reverse posted adjustment via compensating reversal entry without mutating original")
    void testReverseAdjustment_CreatesCompensatingReversal() {
        FinancialAdjustmentEntity postedAdj = FinancialAdjustmentEntity.builder()
                .id(23L)
                .adjustmentReference("ADJ-202610-000023")
                .billingAccountId(1L)
                .adjustmentType(FinancialAdjustmentType.GOODWILL_CREDIT)
                .amount(new BigDecimal("50.00"))
                .currency("USD")
                .status(FinancialAdjustmentStatus.POSTED)
                .ledgerEntryId(123L)
                .requestedBy("agent@hyrrapp.com")
                .approvedBy("lead@hyrrapp.com")
                .build();

        FinancialLedgerEntryEntity originalEntry = FinancialLedgerEntryEntity.builder()
                .id(123L)
                .entryReference("FLE-202610-000123")
                .billingAccountId(1L)
                .accountCategory(FinancialLedgerAccountCategory.CUSTOMER_CREDIT)
                .entryType(FinancialLedgerEntryType.ADJUSTMENT_POSTED)
                .direction(FinancialLedgerDirection.CREDIT)
                .amount(new BigDecimal("50.00"))
                .signedAmount(new BigDecimal("50.00"))
                .currency("USD")
                .build();

        when(adjustmentRepository.findById(23L)).thenReturn(Optional.of(postedAdj));
        when(ledgerEntryRepository.findById(123L)).thenReturn(Optional.of(originalEntry));
        when(billingAccountRepository.findById(1L)).thenReturn(Optional.of(testAccount));
        when(creditBalanceRepository.findByBillingAccountIdAndCurrencyForUpdate(1L, "USD"))
                .thenReturn(Optional.of(testBalance));
        when(ledgerEntryRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
        when(ledgerEntryRepository.save(any(FinancialLedgerEntryEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(adjustmentRepository.save(any(FinancialAdjustmentEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        FinancialAdjustmentResponseDto result = adjustmentService.reverseAdjustment(
                23L,
                "Erroneous credit issued",
                "superadmin@hyrrapp.com"
        );

        assertNotNull(result);
        assertEquals(FinancialAdjustmentStatus.REVERSED, result.getStatus());

        // Verify original entry was never mutated
        assertEquals(FinancialLedgerDirection.CREDIT, originalEntry.getDirection());
        assertEquals(new BigDecimal("50.00"), originalEntry.getAmount());

        // Verify a new compensating reversal entry was saved
        verify(ledgerEntryRepository, times(1)).save(argThat(entry ->
                entry.getEntryType() == FinancialLedgerEntryType.REVERSAL &&
                entry.getReversalOfEntryId().equals(123L) &&
                entry.getDirection() == FinancialLedgerDirection.DEBIT &&
                entry.getAmount().equals(new BigDecimal("50.00"))
        ));
    }

    // =========================================================================
    // 4. FINANCIAL RECONCILIATION ENGINE & SAFE REMEDIATION
    // =========================================================================

    @Test
    @DisplayName("Should detect confirmed payment missing ledger posting during reconciliation scan")
    void testReconciliationScan_DetectsUnpostedPayment() {
        PaymentTransactionEntity payment = PaymentTransactionEntity.builder()
                .id(501L)
                .transactionNo("TXN-PAY-501")
                .billingAccountId(1L)
                .amount(new BigDecimal("199.00"))
                .currency("USD")
                .status(TransactionStatus.SUCCEEDED)
                .createdAt(LocalDateTime.now())
                .build();

        when(paymentTransactionRepository.findByBillingAccountId(1L))
                .thenReturn(List.of(payment));
        when(ledgerEntryRepository.findBySourceTransactionTypeAndSourceTransactionId("PAYMENT", "TXN-PAY-501"))
                .thenReturn(Collections.emptyList());
        when(creditBalanceRepository.findByBillingAccountId(1L)).thenReturn(Collections.emptyList());
        when(discrepancyRepository.findOpenDiscrepancy(anyString(), anyLong(), anyString())).thenReturn(Optional.empty());
        when(discrepancyRepository.save(any(ReconciliationDiscrepancyEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        List<ReconciliationDiscrepancyEntity> discrepancies = reconciliationService.scanFinancialDiscrepancies(1L);

        assertFalse(discrepancies.isEmpty());
        ReconciliationDiscrepancyEntity disc = discrepancies.get(0);
        assertEquals(DiscrepancyCategory.FINANCIAL_LEDGER, disc.getCategory());
        assertEquals("RULE_UNPOSTED_CONFIRMED_PAYMENT", disc.getDetectionRule());
        assertEquals(DiscrepancySeverity.HIGH, disc.getSeverity());
        assertEquals("PAYMENT", disc.getEntityType());
        assertEquals(501L, disc.getEntityId());
        assertTrue(disc.getEvidenceSummary().contains("lacks a financial ledger posting"));
    }

    @Test
    @DisplayName("Should detect credit balance entity mismatch vs authoritative sum of ledger entries")
    void testReconciliationScan_DetectsBalanceMismatch() {
        when(paymentTransactionRepository.findByBillingAccountId(1L)).thenReturn(Collections.emptyList());
        when(refundRepository.findByBillingAccountIdOrderByCreatedAtDesc(1L)).thenReturn(Collections.emptyList());
        when(creditBalanceRepository.findByBillingAccountId(1L)).thenReturn(List.of(testBalance));
        // Authoritative ledger sum says 80.00, but testBalance is 100.00
        when(ledgerEntryRepository.sumSignedAmount(1L, "USD", FinancialLedgerAccountCategory.CUSTOMER_CREDIT))
                .thenReturn(new BigDecimal("80.00"));
        when(discrepancyRepository.findOpenDiscrepancy(anyString(), anyLong(), anyString())).thenReturn(Optional.empty());
        when(discrepancyRepository.save(any(ReconciliationDiscrepancyEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        List<ReconciliationDiscrepancyEntity> discrepancies = reconciliationService.scanFinancialDiscrepancies(1L);

        assertEquals(1, discrepancies.size());
        ReconciliationDiscrepancyEntity disc = discrepancies.get(0);
        assertEquals("RULE_CREDIT_BALANCE_PROJECTION_MISMATCH", disc.getDetectionRule());
        assertEquals(DiscrepancySeverity.CRITICAL, disc.getSeverity());
        assertTrue(disc.getEvidenceSummary().contains("100.00"));
        assertTrue(disc.getEvidenceSummary().contains("80.00"));
    }

    @Test
    @DisplayName("Should detect negative credit balance as CRITICAL discrepancy")
    void testReconciliationScan_DetectsNegativeBalance() {
        testBalance.setAvailableBalance(new BigDecimal("-25.00"));

        when(paymentTransactionRepository.findByBillingAccountId(1L)).thenReturn(Collections.emptyList());
        when(refundRepository.findByBillingAccountIdOrderByCreatedAtDesc(1L)).thenReturn(Collections.emptyList());
        when(creditBalanceRepository.findByBillingAccountId(1L)).thenReturn(List.of(testBalance));
        when(ledgerEntryRepository.sumSignedAmount(1L, "USD", FinancialLedgerAccountCategory.CUSTOMER_CREDIT))
                .thenReturn(new BigDecimal("-25.00"));
        when(discrepancyRepository.findOpenDiscrepancy(anyString(), anyLong(), anyString())).thenReturn(Optional.empty());
        when(discrepancyRepository.save(any(ReconciliationDiscrepancyEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        List<ReconciliationDiscrepancyEntity> discrepancies = reconciliationService.scanFinancialDiscrepancies(1L);

        assertTrue(discrepancies.stream().anyMatch(d ->
                "RULE_NEGATIVE_CREDIT_BALANCE".equals(d.getDetectionRule()) &&
                d.getSeverity() == DiscrepancySeverity.CRITICAL &&
                d.getEvidenceSummary().contains("Negative credit balance")
        ));
    }

    @Test
    @DisplayName("Should execute automated remediation for unposted payment discrepancy")
    void testReconciliationRepair_UnpostedPayment_ResolvesDiscrepancy() {
        ReconciliationDiscrepancyEntity discrepancy = ReconciliationDiscrepancyEntity.builder()
                .id(777L)
                .discrepancyRef("DISC-PAY-777")
                .category(DiscrepancyCategory.FINANCIAL_LEDGER)
                .detectionRule("RULE_UNPOSTED_CONFIRMED_PAYMENT")
                .status(DiscrepancyStatus.DETECTED)
                .entityType("PAYMENT")
                .entityId(777L)
                .build();

        PaymentTransactionEntity payment = PaymentTransactionEntity.builder()
                .id(777L)
                .transactionNo("TXN-PAY-777")
                .billingAccountId(1L)
                .amount(new BigDecimal("250.00"))
                .currency("USD")
                .status(TransactionStatus.SUCCEEDED)
                .provider(PaymentProviderType.STRIPE)
                .build();

        when(discrepancyRepository.findById(777L)).thenReturn(Optional.of(discrepancy));
        when(paymentTransactionRepository.findById(777L)).thenReturn(Optional.of(payment));
        when(ledgerEntryRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
        when(billingAccountRepository.findById(1L)).thenReturn(Optional.of(testAccount));
        when(ledgerEntryRepository.save(any(FinancialLedgerEntryEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(discrepancyRepository.save(any(ReconciliationDiscrepancyEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ReconciliationRepairResultDto result = reconciliationService.repairFinancialDiscrepancy(777L, "superadmin@hyrrapp.com");

        assertNotNull(result);
        assertTrue(result.isRepaired());
        assertEquals(DiscrepancyStatus.RESOLVED, discrepancy.getStatus());
        assertEquals("superadmin@hyrrapp.com", discrepancy.getResolvedBy());
        assertTrue(result.getActionTaken().contains("POSTED_MISSING_PAYMENT_ENTRY"));
    }

    // =========================================================================
    // 5. METRICS AGGREGATION & AUDITABILITY
    // =========================================================================

    @Test
    @DisplayName("Should accurately aggregate operational financial metrics")
    void testMetrics_GathersAccurateAggregates() {
        when(ledgerEntryRepository.count()).thenReturn(142L);
        when(creditBalanceRepository.findAll()).thenReturn(List.of(testBalance));
        when(adjustmentRepository.findByStatus(FinancialAdjustmentStatus.PENDING_APPROVAL))
                .thenReturn(List.of(new FinancialAdjustmentEntity(), new FinancialAdjustmentEntity(), new FinancialAdjustmentEntity()));
        when(discrepancyRepository.findByCategoryAndStatus(DiscrepancyCategory.FINANCIAL_LEDGER, DiscrepancyStatus.DETECTED))
                .thenReturn(List.of(new ReconciliationDiscrepancyEntity(), new ReconciliationDiscrepancyEntity()));

        FinancialLedgerMetricsDto metrics = reconciliationService.getMetrics();

        assertNotNull(metrics);
        assertEquals(142L, metrics.getTotalLedgerEntries());
        assertEquals(3L, metrics.getPendingAdjustmentsCount());
        assertEquals(2L, metrics.getOpenReconciliationDiscrepancies());
        assertEquals(new BigDecimal("100.00"), metrics.getTotalOutstandingBalancesByCurrency().get("USD"));
    }
}
