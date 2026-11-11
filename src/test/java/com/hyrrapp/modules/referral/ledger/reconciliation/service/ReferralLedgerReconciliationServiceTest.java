package com.hyrrapp.modules.referral.ledger.reconciliation.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.budget.repository.CampaignReferralBudgetRepository;
import com.hyrrapp.modules.referral.compensation.repository.ReferralRewardCompensationRecordRepository;
import com.hyrrapp.modules.referral.escrow.entity.ReferralPendingPayableEntity;
import com.hyrrapp.modules.referral.escrow.entity.ReferralRewardEscrowAllocationEntity;
import com.hyrrapp.modules.referral.escrow.enums.EscrowAllocationStatus;
import com.hyrrapp.modules.referral.escrow.enums.PendingPayableStatus;
import com.hyrrapp.modules.referral.escrow.repository.ReferralPendingPayableRepository;
import com.hyrrapp.modules.referral.escrow.repository.ReferralRewardEscrowAllocationRepository;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerAccountEntity;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerEntryEntity;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerJournalEntity;
import com.hyrrapp.modules.referral.ledger.enums.AccountType;
import com.hyrrapp.modules.referral.ledger.enums.EntryDirection;
import com.hyrrapp.modules.referral.ledger.enums.PostingStatus;
import com.hyrrapp.modules.referral.ledger.reconciliation.dto.InitiateLedgerReconciliationRequest;
import com.hyrrapp.modules.referral.ledger.reconciliation.dto.InvestigateDiscrepancyRequest;
import com.hyrrapp.modules.referral.ledger.reconciliation.dto.LedgerDiscrepancyDto;
import com.hyrrapp.modules.referral.ledger.reconciliation.dto.LedgerReconciliationRunDto;
import com.hyrrapp.modules.referral.ledger.reconciliation.dto.TrialBalanceReportDto;
import com.hyrrapp.modules.referral.ledger.reconciliation.dto.VerifyResolutionRequest;
import com.hyrrapp.modules.referral.ledger.reconciliation.entity.ReferralLedgerDiscrepancyEntity;
import com.hyrrapp.modules.referral.ledger.reconciliation.entity.ReferralLedgerReconciliationRunEntity;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.*;
import com.hyrrapp.modules.referral.ledger.reconciliation.repository.ReferralLedgerDiscrepancyAuditLogRepository;
import com.hyrrapp.modules.referral.ledger.reconciliation.repository.ReferralLedgerDiscrepancyRepository;
import com.hyrrapp.modules.referral.ledger.reconciliation.repository.ReferralLedgerReconciliationRunRepository;
import com.hyrrapp.modules.referral.ledger.reconciliation.service.impl.ReferralLedgerReconciliationServiceImpl;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerAccountRepository;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerEntryRepository;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerJournalRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReferralLedgerReconciliationServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private ReferralLedgerJournalRepository journalRepository;
    @Mock
    private ReferralLedgerEntryRepository entryRepository;
    @Mock
    private ReferralLedgerAccountRepository accountRepository;
    @Mock
    private ReferralRewardEscrowAllocationRepository escrowAllocationRepository;
    @Mock
    private ReferralPendingPayableRepository pendingPayableRepository;
    @Mock
    private ReferralRewardCompensationRecordRepository compensationRecordRepository;
    @Mock
    private CampaignReferralBudgetRepository budgetRepository;
    @Mock
    private ReferralLedgerReconciliationRunRepository runRepository;
    @Mock
    private ReferralLedgerDiscrepancyRepository discrepancyRepository;
    @Mock
    private ReferralLedgerDiscrepancyAuditLogRepository discrepancyAuditLogRepository;

    @InjectMocks
    private ReferralLedgerReconciliationServiceImpl reconciliationService;

    private Authentication companyAdminAuth;
    private User companyAdminUser;
    private CompanyMember companyMember;
    private final Long companyId = 100L;

    @BeforeEach
    void setUp() {
        companyAdminUser = User.builder()
                .id(1L)
                .email("admin@company.com")
                .role(Role.COMPANY_ADMIN)
                .build();

        companyMember = CompanyMember.builder()
                .id(10L)
                .companyId(companyId)
                .userId(1L)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        companyAdminAuth = new UsernamePasswordAuthenticationToken(
                "admin@company.com",
                "password",
                List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN"))
        );
    }

    private void mockAuthSuccess() {
        when(userRepository.findByEmail("admin@company.com")).thenReturn(Optional.of(companyAdminUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(companyId, 1L)).thenReturn(Optional.of(companyMember));
    }

    @Test
    @DisplayName("15.1: Balanced journals pass integrity checks without discrepancies")
    void test15_1_BalancedJournals_PassIntegrityCheck() {
        mockAuthSuccess();

        InitiateLedgerReconciliationRequest request = InitiateLedgerReconciliationRequest.builder()
                .companyId(companyId)
                .scope(LedgerReconciliationScope.COMPANY_SPECIFIC)
                .reconciliationType(LedgerReconciliationType.FULL_END_TO_END)
                .idempotencyKey("IDEM-BALANCED-1")
                .build();

        ReferralLedgerJournalEntity journal = ReferralLedgerJournalEntity.builder()
                .id(1L)
                .journalNumber("JRN-1001")
                .companyId(companyId)
                .currency("USD")
                .totalDebitAmount(new BigDecimal("1000.0000"))
                .totalCreditAmount(new BigDecimal("1000.0000"))
                .postingStatus(PostingStatus.POSTED)
                .sourceModule("REFERRAL_ESCROW")
                .sourceEventReference("ESCROW-EVT-1")
                .build();

        ReferralLedgerEntryEntity entry1 = ReferralLedgerEntryEntity.builder()
                .id(10L)
                .journal(journal)
                .accountCode("2010")
                .direction(EntryDirection.DEBIT)
                .amount(new BigDecimal("1000.0000"))
                .currency("USD")
                .build();

        ReferralLedgerEntryEntity entry2 = ReferralLedgerEntryEntity.builder()
                .id(11L)
                .journal(journal)
                .accountCode("2020")
                .direction(EntryDirection.CREDIT)
                .amount(new BigDecimal("1000.0000"))
                .currency("USD")
                .build();

        ReferralRewardEscrowAllocationEntity allocation = ReferralRewardEscrowAllocationEntity.builder()
                .id(50L)
                .allocationReference("ESCROW-ALLOC-1")
                .companyId(companyId)
                .currency("USD")
                .grossAmount(new BigDecimal("1000.0000"))
                .netPayableAmount(new BigDecimal("1000.0000"))
                .status(EscrowAllocationStatus.ALLOCATED)
                .ledgerJournalId(1L)
                .ledgerJournalNumber("JRN-1001")
                .build();

        ReferralPendingPayableEntity payable = ReferralPendingPayableEntity.builder()
                .id(60L)
                .payableReference("PAY-1001")
                .allocationId(50L)
                .companyId(companyId)
                .currency("USD")
                .grossAmount(new BigDecimal("1000.0000"))
                .netPayableAmount(new BigDecimal("1000.0000"))
                .status(PendingPayableStatus.PENDING_MATURATION)
                .build();

        when(runRepository.existsByCompanyIdAndStatusIn(eq(companyId), any())).thenReturn(false);
        when(runRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        when(journalRepository.findByCompanyId(companyId)).thenReturn(List.of(journal));
        when(entryRepository.findByJournalIdOrderByEntrySequenceAsc(1L)).thenReturn(List.of(entry1, entry2));
        when(accountRepository.existsByAccountCode(anyString())).thenReturn(true);

        when(escrowAllocationRepository.findByCompanyId(companyId)).thenReturn(List.of(allocation));
        when(journalRepository.findById(1L)).thenReturn(Optional.of(journal));

        when(pendingPayableRepository.findByCompanyId(companyId)).thenReturn(List.of(payable));
        when(escrowAllocationRepository.findById(50L)).thenReturn(Optional.of(allocation));

        when(compensationRecordRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());
        when(budgetRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());
        when(entryRepository.calculatePostedBalancesByCompany(companyId)).thenReturn(Collections.emptyList());

        LedgerReconciliationRunDto result = reconciliationService.initiateReconciliation(request, companyAdminAuth);

        assertNotNull(result);
        assertEquals(LedgerReconciliationRunStatus.COMPLETED, result.getStatus());
        assertEquals(0, result.getDiscrepanciesDetected());
        assertTrue(result.getChecksPassed() > 0);
        assertEquals(0, result.getChecksFailed());
    }

    @Test
    @DisplayName("15.2: Unbalanced journal is detected and flags JOURNAL_IMBALANCE discrepancy")
    void test15_2_UnbalancedJournal_FlagsJournalImbalance() {
        mockAuthSuccess();

        InitiateLedgerReconciliationRequest request = InitiateLedgerReconciliationRequest.builder()
                .companyId(companyId)
                .scope(LedgerReconciliationScope.COMPANY_SPECIFIC)
                .reconciliationType(LedgerReconciliationType.LEDGER_INTEGRITY_ONLY)
                .build();

        // Total debit 1000 != total credit 800
        ReferralLedgerJournalEntity unbalancedJournal = ReferralLedgerJournalEntity.builder()
                .id(2L)
                .journalNumber("JRN-UNBALANCED")
                .companyId(companyId)
                .currency("USD")
                .totalDebitAmount(new BigDecimal("1000.0000"))
                .totalCreditAmount(new BigDecimal("800.0000"))
                .postingStatus(PostingStatus.POSTED)
                .sourceModule("REFERRAL_ESCROW")
                .sourceEventReference("ESCROW-EVT-2")
                .build();

        when(runRepository.existsByCompanyIdAndStatusIn(eq(companyId), any())).thenReturn(false);
        when(runRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(journalRepository.findByCompanyId(companyId)).thenReturn(List.of(unbalancedJournal));
        when(entryRepository.findByJournalIdOrderByEntrySequenceAsc(2L)).thenReturn(Collections.emptyList());
        when(discrepancyRepository.findByFingerprintAndStatusNotIn(anyString(), any())).thenReturn(Optional.empty());
        when(discrepancyRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        LedgerReconciliationRunDto result = reconciliationService.initiateReconciliation(request, companyAdminAuth);

        assertNotNull(result);
        assertEquals(LedgerReconciliationRunStatus.COMPLETED, result.getStatus());
        assertTrue(result.getDiscrepanciesDetected() >= 1);
        assertTrue(result.getChecksFailed() >= 1);

        verify(discrepancyRepository, atLeastOnce()).save(argThat(d ->
                d.getCategory() == LedgerDiscrepancyCategory.JOURNAL_IMBALANCE
        ));
    }

    @Test
    @DisplayName("15.2b: Entries sum mismatch flags SUSPECTED_IMMUTABLE_ALTERATION")
    void test15_2b_AlteredEntries_FlagsSuspectedImmutableAlteration() {
        mockAuthSuccess();

        InitiateLedgerReconciliationRequest request = InitiateLedgerReconciliationRequest.builder()
                .companyId(companyId)
                .scope(LedgerReconciliationScope.COMPANY_SPECIFIC)
                .reconciliationType(LedgerReconciliationType.LEDGER_INTEGRITY_ONLY)
                .build();

        // Header says 1000 debit / 1000 credit, but entries only sum to 500
        ReferralLedgerJournalEntity journal = ReferralLedgerJournalEntity.builder()
                .id(3L)
                .journalNumber("JRN-ALTERED")
                .companyId(companyId)
                .currency("USD")
                .totalDebitAmount(new BigDecimal("1000.0000"))
                .totalCreditAmount(new BigDecimal("1000.0000"))
                .postingStatus(PostingStatus.POSTED)
                .sourceModule("REFERRAL_ESCROW")
                .sourceEventReference("ESCROW-EVT-3")
                .build();

        ReferralLedgerEntryEntity entry1 = ReferralLedgerEntryEntity.builder()
                .id(31L)
                .journal(journal)
                .accountCode("2010")
                .direction(EntryDirection.DEBIT)
                .amount(new BigDecimal("500.0000"))
                .currency("USD")
                .build();

        ReferralLedgerEntryEntity entry2 = ReferralLedgerEntryEntity.builder()
                .id(32L)
                .journal(journal)
                .accountCode("2020")
                .direction(EntryDirection.CREDIT)
                .amount(new BigDecimal("500.0000"))
                .currency("USD")
                .build();

        when(runRepository.existsByCompanyIdAndStatusIn(eq(companyId), any())).thenReturn(false);
        when(runRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(journalRepository.findByCompanyId(companyId)).thenReturn(List.of(journal));
        when(entryRepository.findByJournalIdOrderByEntrySequenceAsc(3L)).thenReturn(List.of(entry1, entry2));
        when(accountRepository.existsByAccountCode(anyString())).thenReturn(true);
        when(discrepancyRepository.findByFingerprintAndStatusNotIn(anyString(), any())).thenReturn(Optional.empty());
        when(discrepancyRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        LedgerReconciliationRunDto result = reconciliationService.initiateReconciliation(request, companyAdminAuth);

        assertNotNull(result);
        verify(discrepancyRepository, atLeastOnce()).save(argThat(d ->
                d.getCategory() == LedgerDiscrepancyCategory.SUSPECTED_IMMUTABLE_ALTERATION
        ));
    }

    @Test
    @DisplayName("15.3: Duplicate postings for the same event flag DUPLICATE_POSTING")
    void test15_3_DuplicatePosting_FlagsDuplicateJournals() {
        mockAuthSuccess();

        InitiateLedgerReconciliationRequest request = InitiateLedgerReconciliationRequest.builder()
                .companyId(companyId)
                .scope(LedgerReconciliationScope.COMPANY_SPECIFIC)
                .reconciliationType(LedgerReconciliationType.LEDGER_INTEGRITY_ONLY)
                .build();

        ReferralLedgerJournalEntity j1 = ReferralLedgerJournalEntity.builder()
                .id(4L)
                .journalNumber("JRN-DUP-1")
                .companyId(companyId)
                .currency("USD")
                .totalDebitAmount(new BigDecimal("500.0000"))
                .totalCreditAmount(new BigDecimal("500.0000"))
                .postingStatus(PostingStatus.POSTED)
                .sourceModule("REFERRAL_ESCROW")
                .sourceEventReference("SHARED-EVT-REF")
                .build();

        ReferralLedgerJournalEntity j2 = ReferralLedgerJournalEntity.builder()
                .id(5L)
                .journalNumber("JRN-DUP-2")
                .companyId(companyId)
                .currency("USD")
                .totalDebitAmount(new BigDecimal("500.0000"))
                .totalCreditAmount(new BigDecimal("500.0000"))
                .postingStatus(PostingStatus.POSTED)
                .sourceModule("REFERRAL_ESCROW")
                .sourceEventReference("SHARED-EVT-REF")
                .build();

        when(runRepository.existsByCompanyIdAndStatusIn(eq(companyId), any())).thenReturn(false);
        when(runRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(journalRepository.findByCompanyId(companyId)).thenReturn(List.of(j1, j2));
        when(entryRepository.findByJournalIdOrderByEntrySequenceAsc(anyLong())).thenReturn(Collections.emptyList());
        when(discrepancyRepository.findByFingerprintAndStatusNotIn(anyString(), any())).thenReturn(Optional.empty());
        when(discrepancyRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        LedgerReconciliationRunDto result = reconciliationService.initiateReconciliation(request, companyAdminAuth);

        assertNotNull(result);
        verify(discrepancyRepository, atLeastOnce()).save(argThat(d ->
                d.getCategory() == LedgerDiscrepancyCategory.DUPLICATE_POSTING
        ));
    }

    @Test
    @DisplayName("15.4: Missing journal for operational escrow allocation flags MISSING_REQUIRED_JOURNAL")
    void test15_4_MissingRequiredJournal_FlagsEscrowAllocation() {
        mockAuthSuccess();

        InitiateLedgerReconciliationRequest request = InitiateLedgerReconciliationRequest.builder()
                .companyId(companyId)
                .scope(LedgerReconciliationScope.COMPANY_SPECIFIC)
                .reconciliationType(LedgerReconciliationType.OPERATIONAL_RECONCILIATION_ONLY)
                .build();

        ReferralRewardEscrowAllocationEntity allocWithoutJournal = ReferralRewardEscrowAllocationEntity.builder()
                .id(60L)
                .allocationReference("ESCROW-NO-JRN")
                .companyId(companyId)
                .currency("USD")
                .grossAmount(new BigDecimal("1500.0000"))
                .netPayableAmount(new BigDecimal("1500.0000"))
                .status(EscrowAllocationStatus.ALLOCATED)
                .ledgerJournalId(null)
                .ledgerJournalNumber(null)
                .build();

        when(runRepository.existsByCompanyIdAndStatusIn(eq(companyId), any())).thenReturn(false);
        when(runRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(escrowAllocationRepository.findByCompanyId(companyId)).thenReturn(List.of(allocWithoutJournal));
        when(pendingPayableRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());
        when(compensationRecordRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());
        when(budgetRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());
        when(discrepancyRepository.findByFingerprintAndStatusNotIn(anyString(), any())).thenReturn(Optional.empty());
        when(discrepancyRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        LedgerReconciliationRunDto result = reconciliationService.initiateReconciliation(request, companyAdminAuth);

        assertNotNull(result);
        verify(discrepancyRepository, atLeastOnce()).save(argThat(d ->
                d.getCategory() == LedgerDiscrepancyCategory.MISSING_REQUIRED_JOURNAL &&
                        d.getFinancialRecordType() == FinancialRecordType.ESCROW_ALLOCATION
        ));
    }

    @Test
    @DisplayName("15.5: Escrow and payable amount mismatch flags AMOUNT_MISMATCH")
    void test15_5_EscrowPayableAmountMismatch_FlagsAmountMismatch() {
        mockAuthSuccess();

        InitiateLedgerReconciliationRequest request = InitiateLedgerReconciliationRequest.builder()
                .companyId(companyId)
                .scope(LedgerReconciliationScope.COMPANY_SPECIFIC)
                .reconciliationType(LedgerReconciliationType.OPERATIONAL_RECONCILIATION_ONLY)
                .build();

        ReferralRewardEscrowAllocationEntity alloc = ReferralRewardEscrowAllocationEntity.builder()
                .id(70L)
                .allocationReference("ESCROW-70")
                .companyId(companyId)
                .currency("USD")
                .grossAmount(new BigDecimal("1000.0000"))
                .netPayableAmount(new BigDecimal("850.0000"))
                .status(EscrowAllocationStatus.ALLOCATED)
                .ledgerJournalId(10L)
                .build();

        ReferralLedgerJournalEntity journal = ReferralLedgerJournalEntity.builder()
                .id(10L)
                .journalNumber("JRN-10")
                .companyId(companyId)
                .currency("USD")
                .totalDebitAmount(new BigDecimal("1000.0000"))
                .totalCreditAmount(new BigDecimal("1000.0000"))
                .postingStatus(PostingStatus.POSTED)
                .build();

        // Payable has wrong gross amount (900 instead of 1000)
        ReferralPendingPayableEntity payable = ReferralPendingPayableEntity.builder()
                .id(80L)
                .payableReference("PAY-80")
                .allocationId(70L)
                .companyId(companyId)
                .currency("USD")
                .grossAmount(new BigDecimal("900.0000"))
                .netPayableAmount(new BigDecimal("850.0000"))
                .status(PendingPayableStatus.PENDING_MATURATION)
                .build();

        when(runRepository.existsByCompanyIdAndStatusIn(eq(companyId), any())).thenReturn(false);
        when(runRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(escrowAllocationRepository.findByCompanyId(companyId)).thenReturn(List.of(alloc));
        when(journalRepository.findById(10L)).thenReturn(Optional.of(journal));
        when(pendingPayableRepository.findByCompanyId(companyId)).thenReturn(List.of(payable));
        when(escrowAllocationRepository.findById(70L)).thenReturn(Optional.of(alloc));
        when(compensationRecordRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());
        when(budgetRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());
        when(discrepancyRepository.findByFingerprintAndStatusNotIn(anyString(), any())).thenReturn(Optional.empty());
        when(discrepancyRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        LedgerReconciliationRunDto result = reconciliationService.initiateReconciliation(request, companyAdminAuth);

        assertNotNull(result);
        verify(discrepancyRepository, atLeastOnce()).save(argThat(d ->
                d.getCategory() == LedgerDiscrepancyCategory.AMOUNT_MISMATCH &&
                        d.getFinancialRecordType() == FinancialRecordType.PENDING_PAYABLE
        ));
    }

    @Test
    @DisplayName("15.6: Broken compensating transaction linkage flags INVALID_COMPENSATING_TRANSACTION")
    void test15_6_InvalidCompensatingTransaction_FlagsBrokenLinkage() {
        mockAuthSuccess();

        InitiateLedgerReconciliationRequest request = InitiateLedgerReconciliationRequest.builder()
                .companyId(companyId)
                .scope(LedgerReconciliationScope.COMPANY_SPECIFIC)
                .reconciliationType(LedgerReconciliationType.LEDGER_INTEGRITY_ONLY)
                .build();

        // Compensating journal references original journal 999 which does NOT exist
        ReferralLedgerJournalEntity brokenCompJournal = ReferralLedgerJournalEntity.builder()
                .id(20L)
                .journalNumber("JRN-COMP-BROKEN")
                .companyId(companyId)
                .currency("USD")
                .totalDebitAmount(new BigDecimal("1000.0000"))
                .totalCreditAmount(new BigDecimal("1000.0000"))
                .postingStatus(PostingStatus.POSTED)
                .reversalOfJournalId(999L)
                .sourceModule("REFERRAL_COMPENSATION")
                .sourceEventReference("COMP-EVT-1")
                .build();

        when(runRepository.existsByCompanyIdAndStatusIn(eq(companyId), any())).thenReturn(false);
        when(runRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(journalRepository.findByCompanyId(companyId)).thenReturn(List.of(brokenCompJournal));
        when(entryRepository.findByJournalIdOrderByEntrySequenceAsc(20L)).thenReturn(Collections.emptyList());
        when(journalRepository.findById(999L)).thenReturn(Optional.empty());
        when(discrepancyRepository.findByFingerprintAndStatusNotIn(anyString(), any())).thenReturn(Optional.empty());
        when(discrepancyRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        LedgerReconciliationRunDto result = reconciliationService.initiateReconciliation(request, companyAdminAuth);

        assertNotNull(result);
        verify(discrepancyRepository, atLeastOnce()).save(argThat(d ->
                d.getCategory() == LedgerDiscrepancyCategory.INVALID_COMPENSATING_TRANSACTION
        ));
    }

    @Test
    @DisplayName("15.7: Currency mismatch between journal and entries flags CURRENCY_MISMATCH")
    void test15_7_CurrencyMismatch_FlagsEntriesWithDifferentCurrency() {
        mockAuthSuccess();

        InitiateLedgerReconciliationRequest request = InitiateLedgerReconciliationRequest.builder()
                .companyId(companyId)
                .scope(LedgerReconciliationScope.COMPANY_SPECIFIC)
                .reconciliationType(LedgerReconciliationType.LEDGER_INTEGRITY_ONLY)
                .build();

        ReferralLedgerJournalEntity journal = ReferralLedgerJournalEntity.builder()
                .id(30L)
                .journalNumber("JRN-USD")
                .companyId(companyId)
                .currency("USD")
                .totalDebitAmount(new BigDecimal("1000.0000"))
                .totalCreditAmount(new BigDecimal("1000.0000"))
                .postingStatus(PostingStatus.POSTED)
                .sourceModule("ESCROW")
                .sourceEventReference("EVT-1")
                .build();

        ReferralLedgerEntryEntity entry1 = ReferralLedgerEntryEntity.builder()
                .id(301L)
                .journal(journal)
                .accountCode("2010")
                .direction(EntryDirection.DEBIT)
                .amount(new BigDecimal("1000.0000"))
                .currency("EUR") // Mismatched currency
                .build();

        ReferralLedgerEntryEntity entry2 = ReferralLedgerEntryEntity.builder()
                .id(302L)
                .journal(journal)
                .accountCode("2020")
                .direction(EntryDirection.CREDIT)
                .amount(new BigDecimal("1000.0000"))
                .currency("USD")
                .build();

        when(runRepository.existsByCompanyIdAndStatusIn(eq(companyId), any())).thenReturn(false);
        when(runRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(journalRepository.findByCompanyId(companyId)).thenReturn(List.of(journal));
        when(entryRepository.findByJournalIdOrderByEntrySequenceAsc(30L)).thenReturn(List.of(entry1, entry2));
        when(accountRepository.existsByAccountCode(anyString())).thenReturn(true);
        when(discrepancyRepository.findByFingerprintAndStatusNotIn(anyString(), any())).thenReturn(Optional.empty());
        when(discrepancyRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        LedgerReconciliationRunDto result = reconciliationService.initiateReconciliation(request, companyAdminAuth);

        assertNotNull(result);
        verify(discrepancyRepository, atLeastOnce()).save(argThat(d ->
                d.getCategory() == LedgerDiscrepancyCategory.CURRENCY_MISMATCH
        ));
    }

    @Test
    @DisplayName("15.8: Trial balance calculates debits vs credits accurately")
    void test15_8_TrialBalance_GeneratesAccurateReport() {
        mockAuthSuccess();

        ReferralLedgerEntryRepository.AccountBalanceProjection proj1 = mock(ReferralLedgerEntryRepository.AccountBalanceProjection.class);
        when(proj1.getAccountCode()).thenReturn("1010");
        when(proj1.getAccountName()).thenReturn("Operating Cash");
        when(proj1.getCurrency()).thenReturn("USD");
        when(proj1.getTotalDebit()).thenReturn(new BigDecimal("5000.0000"));
        when(proj1.getTotalCredit()).thenReturn(BigDecimal.ZERO);

        ReferralLedgerEntryRepository.AccountBalanceProjection proj2 = mock(ReferralLedgerEntryRepository.AccountBalanceProjection.class);
        when(proj2.getAccountCode()).thenReturn("2010");
        when(proj2.getAccountName()).thenReturn("Company Liabilities");
        when(proj2.getCurrency()).thenReturn("USD");
        when(proj2.getTotalDebit()).thenReturn(BigDecimal.ZERO);
        when(proj2.getTotalCredit()).thenReturn(new BigDecimal("5000.0000"));

        when(entryRepository.calculatePostedBalancesByCompany(companyId)).thenReturn(List.of(proj1, proj2));
        when(accountRepository.findFirstByAccountCode("1010")).thenReturn(Optional.of(
                ReferralLedgerAccountEntity.builder().accountType(AccountType.ASSET).build()
        ));
        when(accountRepository.findFirstByAccountCode("2010")).thenReturn(Optional.of(
                ReferralLedgerAccountEntity.builder().accountType(AccountType.LIABILITY).build()
        ));

        TrialBalanceReportDto report = reconciliationService.generateTrialBalance(companyId, "USD", companyAdminAuth);

        assertNotNull(report);
        assertTrue(report.isBalanced());
        assertEquals(0, new BigDecimal("5000.0000").compareTo(report.getTotalDebits()));
        assertEquals(0, new BigDecimal("5000.0000").compareTo(report.getTotalCredits()));
        assertEquals(0, BigDecimal.ZERO.compareTo(report.getDifference()));
        assertEquals(2, report.getAccounts().size());
    }

    @Test
    @DisplayName("15.9: Idempotency returns existing run; subsequent runs deduplicate unresolved discrepancies")
    void test15_9_IdempotencyAndDeduping() {
        mockAuthSuccess();

        ReferralLedgerReconciliationRunEntity existingRun = ReferralLedgerReconciliationRunEntity.builder()
                .id(100L)
                .runReference("LRUN-EXISTING")
                .status(LedgerReconciliationRunStatus.COMPLETED)
                .idempotencyKey("SAME-IDEM")
                .build();

        when(runRepository.findByIdempotencyKey("SAME-IDEM")).thenReturn(Optional.of(existingRun));

        InitiateLedgerReconciliationRequest request = InitiateLedgerReconciliationRequest.builder()
                .companyId(companyId)
                .idempotencyKey("SAME-IDEM")
                .build();

        LedgerReconciliationRunDto result = reconciliationService.initiateReconciliation(request, companyAdminAuth);

        assertEquals("LRUN-EXISTING", result.getRunReference());
        verify(runRepository, never()).save(any());
    }

    @Test
    @DisplayName("15.10: Concurrent reconciliation throws IllegalStateException")
    void test15_10_ConcurrentRun_ThrowsIllegalStateException() {
        mockAuthSuccess();

        when(runRepository.existsByCompanyIdAndStatusIn(eq(companyId), any())).thenReturn(true);

        InitiateLedgerReconciliationRequest request = InitiateLedgerReconciliationRequest.builder()
                .companyId(companyId)
                .build();

        assertThrows(IllegalStateException.class, () ->
                reconciliationService.initiateReconciliation(request, companyAdminAuth)
        );
    }

    @Test
    @DisplayName("15.11: Investigation update cannot mark discrepancy RESOLVED directly")
    void test15_11_InvestigateDiscrepancy_CannotDirectlyMarkResolved() {
        mockAuthSuccess();

        ReferralLedgerDiscrepancyEntity discrepancy = ReferralLedgerDiscrepancyEntity.builder()
                .id(99L)
                .discrepancyReference("LDSC-99")
                .companyId(companyId)
                .status(LedgerDiscrepancyStatus.NEWLY_DETECTED)
                .build();

        when(discrepancyRepository.findByDiscrepancyReference("LDSC-99")).thenReturn(Optional.of(discrepancy));

        InvestigateDiscrepancyRequest invalidReq = InvestigateDiscrepancyRequest.builder()
                .status(LedgerDiscrepancyStatus.RESOLVED)
                .build();

        assertThrows(BadRequestException.class, () ->
                reconciliationService.investigateDiscrepancy("LDSC-99", invalidReq, companyAdminAuth)
        );

        InvestigateDiscrepancyRequest validReq = InvestigateDiscrepancyRequest.builder()
                .status(LedgerDiscrepancyStatus.UNDER_INVESTIGATION)
                .investigationNotes("Investigating source journal")
                .build();

        when(discrepancyRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        LedgerDiscrepancyDto result = reconciliationService.investigateDiscrepancy("LDSC-99", validReq, companyAdminAuth);
        assertEquals(LedgerDiscrepancyStatus.UNDER_INVESTIGATION, result.getStatus());
        verify(discrepancyAuditLogRepository, times(1)).save(any());
    }

    @Test
    @DisplayName("15.12: Tenant isolation forbids non-members from running reconciliation")
    void test15_12_TenantIsolation_EnforcesCompanyAccess() {
        when(userRepository.findByEmail("admin@company.com")).thenReturn(Optional.of(companyAdminUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(999L, 1L)).thenReturn(Optional.empty());

        InitiateLedgerReconciliationRequest request = InitiateLedgerReconciliationRequest.builder()
                .companyId(999L)
                .build();

        assertThrows(AccessDeniedException.class, () ->
                reconciliationService.initiateReconciliation(request, companyAdminAuth)
        );
    }

    @Test
    @DisplayName("15.13: Resolution verification fails when discrepancy condition is still present, succeeds when resolved")
    void test15_13_ResolutionVerification() {
        mockAuthSuccess();

        ReferralLedgerDiscrepancyEntity discrepancy = ReferralLedgerDiscrepancyEntity.builder()
                .id(88L)
                .discrepancyReference("LDSC-88")
                .companyId(companyId)
                .category(LedgerDiscrepancyCategory.JOURNAL_IMBALANCE)
                .financialRecordType(FinancialRecordType.JOURNAL)
                .financialRecordId("JRN-88")
                .status(LedgerDiscrepancyStatus.UNDER_INVESTIGATION)
                .build();

        when(discrepancyRepository.findByDiscrepancyReference("LDSC-88")).thenReturn(Optional.of(discrepancy));

        // Case 1: Journal still unbalanced -> verification fails
        ReferralLedgerJournalEntity unbalancedJournal = ReferralLedgerJournalEntity.builder()
                .id(880L)
                .journalNumber("JRN-88")
                .totalDebitAmount(new BigDecimal("1000.0000"))
                .totalCreditAmount(new BigDecimal("900.0000"))
                .build();

        when(journalRepository.findByJournalNumber("JRN-88")).thenReturn(Optional.of(unbalancedJournal));

        assertThrows(BadRequestException.class, () ->
                reconciliationService.verifyAndResolveDiscrepancy("LDSC-88", new VerifyResolutionRequest("recheck"), companyAdminAuth)
        );

        // Case 2: Journal has now been balanced and has matching entries -> verification succeeds
        ReferralLedgerJournalEntity balancedJournal = ReferralLedgerJournalEntity.builder()
                .id(880L)
                .journalNumber("JRN-88")
                .totalDebitAmount(new BigDecimal("1000.0000"))
                .totalCreditAmount(new BigDecimal("1000.0000"))
                .build();

        ReferralLedgerEntryEntity e1 = ReferralLedgerEntryEntity.builder()
                .direction(EntryDirection.DEBIT)
                .amount(new BigDecimal("1000.0000"))
                .build();
        ReferralLedgerEntryEntity e2 = ReferralLedgerEntryEntity.builder()
                .direction(EntryDirection.CREDIT)
                .amount(new BigDecimal("1000.0000"))
                .build();

        when(journalRepository.findByJournalNumber("JRN-88")).thenReturn(Optional.of(balancedJournal));
        when(entryRepository.findByJournalIdOrderByEntrySequenceAsc(880L)).thenReturn(List.of(e1, e2));
        when(discrepancyRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        LedgerDiscrepancyDto resolved = reconciliationService.verifyAndResolveDiscrepancy("LDSC-88", new VerifyResolutionRequest("balanced properly"), companyAdminAuth);
        assertEquals(LedgerDiscrepancyStatus.RESOLVED, resolved.getStatus());
        assertNotNull(resolved.getResolvedAt());
        verify(discrepancyAuditLogRepository, atLeastOnce()).save(any());
    }
}

