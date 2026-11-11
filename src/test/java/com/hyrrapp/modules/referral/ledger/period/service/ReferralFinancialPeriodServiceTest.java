package com.hyrrapp.modules.referral.ledger.period.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.compensation.repository.ReferralRewardCompensationRecordRepository;
import com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService;
import com.hyrrapp.modules.referral.escrow.entity.ReferralPendingPayableEntity;
import com.hyrrapp.modules.referral.escrow.entity.ReferralRewardEscrowAllocationEntity;
import com.hyrrapp.modules.referral.escrow.enums.EscrowAllocationStatus;
import com.hyrrapp.modules.referral.escrow.enums.PendingPayableStatus;
import com.hyrrapp.modules.referral.escrow.repository.ReferralPendingPayableRepository;
import com.hyrrapp.modules.referral.escrow.repository.ReferralRewardEscrowAllocationRepository;
import com.hyrrapp.modules.referral.ledger.dto.PostJournalEntryRequest;
import com.hyrrapp.modules.referral.ledger.dto.PostJournalRequest;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerAccountEntity;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerEntryEntity;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerJournalEntity;
import com.hyrrapp.modules.referral.ledger.enums.AccountStatus;
import com.hyrrapp.modules.referral.ledger.enums.AccountType;
import com.hyrrapp.modules.referral.ledger.enums.EntryDirection;
import com.hyrrapp.modules.referral.ledger.enums.PostingStatus;
import com.hyrrapp.modules.referral.ledger.period.dto.*;
import com.hyrrapp.modules.referral.ledger.period.entity.ReferralFinancialPeriodEntity;
import com.hyrrapp.modules.referral.ledger.period.entity.ReferralLedgerPeriodSnapshotEntity;
import com.hyrrapp.modules.referral.ledger.period.enums.FinancialPeriodStatus;
import com.hyrrapp.modules.referral.ledger.period.enums.FinancialPeriodType;
import com.hyrrapp.modules.referral.ledger.period.enums.HistoricalVerificationOutcome;
import com.hyrrapp.modules.referral.ledger.period.enums.LedgerSnapshotStatus;
import com.hyrrapp.modules.referral.ledger.period.repository.*;
import com.hyrrapp.modules.referral.ledger.period.service.impl.ReferralFinancialPeriodServiceImpl;
import com.hyrrapp.modules.referral.ledger.reconciliation.entity.ReferralLedgerDiscrepancyEntity;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerDiscrepancyCategory;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerDiscrepancySeverity;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerDiscrepancyStatus;
import com.hyrrapp.modules.referral.ledger.reconciliation.repository.ReferralLedgerDiscrepancyRepository;
import com.hyrrapp.modules.referral.ledger.reconciliation.service.ReferralLedgerReconciliationService;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerAccountRepository;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerAuditLogRepository;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerEntryRepository;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerJournalRepository;
import com.hyrrapp.modules.referral.ledger.service.ReferralLedgerAccountService;
import com.hyrrapp.modules.referral.ledger.service.impl.ReferralLedgerServiceImpl;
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
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReferralFinancialPeriodServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private ReferralFinancialPeriodRepository periodRepository;
    @Mock
    private ReferralLedgerPeriodSnapshotRepository snapshotRepository;
    @Mock
    private ReferralLedgerAccountBalanceSnapshotRepository accountSnapshotRepository;
    @Mock
    private ReferralHistoricalBalanceVerificationRepository verificationRepository;
    @Mock
    private ReferralFinancialPeriodAuditLogRepository auditLogRepository;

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
    private ReferralLedgerDiscrepancyRepository discrepancyRepository;
    @Mock
    private ReferralLedgerReconciliationService reconciliationService;

    @InjectMocks
    private ReferralFinancialPeriodServiceImpl periodService;

    private Authentication companyAdminAuth;
    private Authentication superAdminAuth;
    private User companyAdminUser;
    private User superAdminUser;
    private CompanyMember companyMember;
    private final Long companyId = 100L;
    private final LocalDateTime periodStart = LocalDateTime.of(2026, 11, 1, 0, 0);
    private final LocalDateTime periodEnd = LocalDateTime.of(2026, 11, 30, 23, 59, 59);

    @BeforeEach
    void setUp() {
        companyAdminUser = User.builder()
                .id(1L)
                .email("admin@company.com")
                .role(Role.COMPANY_ADMIN)
                .build();

        superAdminUser = User.builder()
                .id(99L)
                .email("super@hirrapp.com")
                .role(Role.SUPER_ADMIN)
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

        superAdminAuth = new UsernamePasswordAuthenticationToken(
                "super@hirrapp.com",
                "password",
                List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))
        );
    }

    private void mockCompanyAdminAccess() {
        lenient().when(userRepository.findByEmail("admin@company.com")).thenReturn(Optional.of(companyAdminUser));
        lenient().when(companyMemberRepository.findByCompanyIdAndUserId(companyId, 1L)).thenReturn(Optional.of(companyMember));
    }

    @Test
    @DisplayName("13.1: Create financial period validates dates, prevents overlaps, and handles idempotency")
    void test13_1_CreateFinancialPeriod_SuccessAndOverlappingPrevention() {
        mockCompanyAdminAccess();

        CreateFinancialPeriodRequest request = CreateFinancialPeriodRequest.builder()
                .companyId(companyId)
                .periodName("November 2026")
                .periodType(FinancialPeriodType.MONTHLY)
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .currency("USD")
                .idempotencyKey("IDEM-PER-11")
                .build();

        when(periodRepository.findByIdempotencyKey("IDEM-PER-11")).thenReturn(Optional.empty());
        when(periodRepository.existsOverlappingPeriod(companyId, "USD", periodStart, periodEnd)).thenReturn(false);
        when(periodRepository.save(any())).thenAnswer(inv -> {
            ReferralFinancialPeriodEntity e = inv.getArgument(0);
            e.setId(500L);
            return e;
        });

        FinancialPeriodDto created = periodService.createFinancialPeriod(request, companyAdminAuth);

        assertNotNull(created);
        assertEquals(FinancialPeriodStatus.OPEN, created.getStatus());
        assertEquals("November 2026", created.getPeriodName());
        assertEquals("USD", created.getCurrency());
        verify(auditLogRepository, times(1)).save(any());

        // Overlapping period should be rejected
        when(periodRepository.existsOverlappingPeriod(companyId, "USD", periodStart, periodEnd)).thenReturn(true);
        CreateFinancialPeriodRequest overlapReq = CreateFinancialPeriodRequest.builder()
                .companyId(companyId)
                .periodName("Nov Overlap")
                .periodType(FinancialPeriodType.MONTHLY)
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .currency("USD")
                .idempotencyKey("IDEM-PER-12")
                .build();

        assertThrows(BadRequestException.class, () -> periodService.createFinancialPeriod(overlapReq, companyAdminAuth));
    }

    @Test
    @DisplayName("13.2: Close financial period calculates opening, period, and closing balances and persists immutable snapshot")
    void test13_2_CloseFinancialPeriod_CalculatesOpeningPeriodClosingAndAccountSnapshots() {
        mockCompanyAdminAccess();

        ReferralFinancialPeriodEntity period = ReferralFinancialPeriodEntity.builder()
                .id(500L)
                .periodReference("FPER-2026-11")
                .companyId(companyId)
                .periodName("November 2026")
                .periodType(FinancialPeriodType.MONTHLY)
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .currency("USD")
                .status(FinancialPeriodStatus.OPEN)
                .latestSnapshotVersion(0)
                .build();

        // Opening journal (Oct 15, 2026 - before periodStart): 2000 USD
        ReferralLedgerJournalEntity openingJournal = ReferralLedgerJournalEntity.builder()
                .id(1L)
                .journalNumber("JRN-OPEN-1")
                .companyId(companyId)
                .currency("USD")
                .postingStatus(PostingStatus.POSTED)
                .totalDebitAmount(new BigDecimal("2000.0000"))
                .totalCreditAmount(new BigDecimal("2000.0000"))
                .postedAt(LocalDateTime.of(2026, 10, 15, 12, 0))
                .build();

        ReferralLedgerEntryEntity openE1 = ReferralLedgerEntryEntity.builder()
                .id(10L).journal(openingJournal).accountCode("1010").accountName("Operating Cash")
                .direction(EntryDirection.DEBIT).amount(new BigDecimal("2000.0000")).currency("USD").build();
        ReferralLedgerEntryEntity openE2 = ReferralLedgerEntryEntity.builder()
                .id(11L).journal(openingJournal).accountCode("2010").accountName("Company Liability")
                .direction(EntryDirection.CREDIT).amount(new BigDecimal("2000.0000")).currency("USD").build();

        // Period journal (Nov 10, 2026 - inside period): 1000 USD
        ReferralLedgerJournalEntity periodJournal = ReferralLedgerJournalEntity.builder()
                .id(2L)
                .journalNumber("JRN-PER-2")
                .companyId(companyId)
                .currency("USD")
                .postingStatus(PostingStatus.POSTED)
                .totalDebitAmount(new BigDecimal("1000.0000"))
                .totalCreditAmount(new BigDecimal("1000.0000"))
                .postedAt(LocalDateTime.of(2026, 11, 10, 14, 30))
                .build();

        ReferralLedgerEntryEntity perE1 = ReferralLedgerEntryEntity.builder()
                .id(20L).journal(periodJournal).accountCode("2010").accountName("Company Liability")
                .direction(EntryDirection.DEBIT).amount(new BigDecimal("1000.0000")).currency("USD").build();
        ReferralLedgerEntryEntity perE2 = ReferralLedgerEntryEntity.builder()
                .id(21L).journal(periodJournal).accountCode("2020").accountName("Reward Payable")
                .direction(EntryDirection.CREDIT).amount(new BigDecimal("1000.0000")).currency("USD").build();

        when(periodRepository.findWithLockByPeriodReference("FPER-2026-11")).thenReturn(Optional.of(period));
        when(periodRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(journalRepository.findByCompanyId(companyId)).thenReturn(List.of(openingJournal, periodJournal));
        when(entryRepository.findByJournalIdOrderByEntrySequenceAsc(1L)).thenReturn(List.of(openE1, openE2));
        when(entryRepository.findByJournalIdOrderByEntrySequenceAsc(2L)).thenReturn(List.of(perE1, perE2));
        when(accountRepository.existsByAccountCode(anyString())).thenReturn(true);
        when(accountRepository.findFirstByAccountCode("1010")).thenReturn(Optional.of(
                ReferralLedgerAccountEntity.builder().accountCode("1010").accountName("Operating Cash").accountType(AccountType.ASSET).build()));
        when(accountRepository.findFirstByAccountCode("2010")).thenReturn(Optional.of(
                ReferralLedgerAccountEntity.builder().accountCode("2010").accountName("Company Liability").accountType(AccountType.LIABILITY).build()));
        when(accountRepository.findFirstByAccountCode("2020")).thenReturn(Optional.of(
                ReferralLedgerAccountEntity.builder().accountCode("2020").accountName("Reward Payable").accountType(AccountType.LIABILITY).build()));

        when(discrepancyRepository.findByCompanyIdAndStatus(companyId, LedgerDiscrepancyStatus.NEWLY_DETECTED)).thenReturn(Collections.emptyList());
        when(snapshotRepository.findByFinancialPeriodIdAndStatus(500L, LedgerSnapshotStatus.FINALIZED)).thenReturn(Optional.empty());
        when(snapshotRepository.save(any())).thenAnswer(inv -> {
            ReferralLedgerPeriodSnapshotEntity s = inv.getArgument(0);
            s.setId(700L);
            return s;
        });

        ReferralRewardEscrowAllocationEntity activeEscrow = ReferralRewardEscrowAllocationEntity.builder()
                .companyId(companyId).currency("USD").grossAmount(new BigDecimal("1000.0000"))
                .status(EscrowAllocationStatus.ALLOCATED).allocatedAt(LocalDateTime.of(2026, 11, 10, 14, 30)).build();
        when(escrowAllocationRepository.findByCompanyId(companyId)).thenReturn(List.of(activeEscrow));

        ReferralPendingPayableEntity activePayable = ReferralPendingPayableEntity.builder()
                .companyId(companyId).currency("USD").netPayableAmount(new BigDecimal("1000.0000"))
                .status(PendingPayableStatus.PENDING_MATURATION).createdAt(LocalDateTime.of(2026, 11, 10, 14, 30)).build();
        when(pendingPayableRepository.findByCompanyId(companyId)).thenReturn(List.of(activePayable));
        when(compensationRecordRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());

        LedgerPeriodSnapshotDto snapshot = periodService.closeFinancialPeriod(
                "FPER-2026-11", new CloseFinancialPeriodRequest("Month-end close", false, null, "CLOSE-1"), companyAdminAuth);

        assertNotNull(snapshot);
        assertEquals(1, snapshot.getSnapshotVersion());
        assertEquals(LedgerSnapshotStatus.FINALIZED, snapshot.getStatus());
        assertEquals(0, new BigDecimal("2000.0000").compareTo(snapshot.getOpeningTotalDebit()));
        assertEquals(0, new BigDecimal("1000.0000").compareTo(snapshot.getPeriodTotalDebit()));
        assertEquals(0, new BigDecimal("3000.0000").compareTo(snapshot.getClosingTotalDebit()));
        assertEquals(0, new BigDecimal("3000.0000").compareTo(snapshot.getClosingTotalCredit()));
        assertEquals(1, snapshot.getJournalCount());
        assertEquals(2, snapshot.getEntryCount());
        assertEquals(3, snapshot.getAccountBalances().size());
        assertNotNull(snapshot.getIntegrityHash());
        assertEquals(FinancialPeriodStatus.CLOSED, period.getStatus());
    }

    @Test
    @DisplayName("13.3: Repeated close requests on CLOSED period are idempotent and return existing finalized snapshot")
    void test13_3_CloseFinancialPeriod_IdempotentWhenAlreadyClosed() {
        mockCompanyAdminAccess();

        ReferralFinancialPeriodEntity closedPeriod = ReferralFinancialPeriodEntity.builder()
                .id(500L)
                .periodReference("FPER-2026-11")
                .companyId(companyId)
                .status(FinancialPeriodStatus.CLOSED)
                .latestSnapshotId(700L)
                .latestSnapshotVersion(1)
                .build();

        ReferralLedgerPeriodSnapshotEntity existingSnap = ReferralLedgerPeriodSnapshotEntity.builder()
                .id(700L)
                .snapshotReference("LSNAP-EXISTING")
                .financialPeriodId(500L)
                .companyId(companyId)
                .snapshotVersion(1)
                .status(LedgerSnapshotStatus.FINALIZED)
                .integrityHash("abc123hash")
                .build();

        when(periodRepository.findWithLockByPeriodReference("FPER-2026-11")).thenReturn(Optional.of(closedPeriod));
        when(snapshotRepository.findByFinancialPeriodIdAndStatus(500L, LedgerSnapshotStatus.FINALIZED)).thenReturn(Optional.of(existingSnap));

        LedgerPeriodSnapshotDto result = periodService.closeFinancialPeriod("FPER-2026-11", null, companyAdminAuth);

        assertEquals("LSNAP-EXISTING", result.getSnapshotReference());
        verify(snapshotRepository, never()).save(any());
    }

    @Test
    @DisplayName("13.4: Period closing fails when unresolved CRITICAL discrepancy or imbalanced journal exists")
    void test13_4_CloseFinancialPeriod_FailsWhenCriticalDiscrepancyExists() {
        mockCompanyAdminAccess();

        ReferralFinancialPeriodEntity period = ReferralFinancialPeriodEntity.builder()
                .id(500L)
                .periodReference("FPER-2026-11")
                .companyId(companyId)
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .currency("USD")
                .status(FinancialPeriodStatus.OPEN)
                .build();

        ReferralLedgerDiscrepancyEntity criticalDisc = ReferralLedgerDiscrepancyEntity.builder()
                .discrepancyReference("LDSC-CRIT-1")
                .companyId(companyId)
                .category(LedgerDiscrepancyCategory.JOURNAL_IMBALANCE)
                .severity(LedgerDiscrepancySeverity.CRITICAL)
                .status(LedgerDiscrepancyStatus.NEWLY_DETECTED)
                .build();

        when(periodRepository.findWithLockByPeriodReference("FPER-2026-11")).thenReturn(Optional.of(period));
        when(periodRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(journalRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());
        when(discrepancyRepository.findByCompanyIdAndStatus(companyId, LedgerDiscrepancyStatus.NEWLY_DETECTED))
                .thenReturn(List.of(criticalDisc));

        assertThrows(BadRequestException.class, () ->
                periodService.closeFinancialPeriod("FPER-2026-11", new CloseFinancialPeriodRequest(), companyAdminAuth)
        );

        assertEquals(FinancialPeriodStatus.CLOSE_FAILED, period.getStatus());
        assertNotNull(period.getFailureReason());
        verify(snapshotRepository, never()).save(any());
    }

    @Test
    @DisplayName("13.6 & 13.7: Reopen and re-close supersedes v1 snapshot and creates v2 snapshot")
    void test13_7_ReopenAndReclose_SupersedesOldSnapshotAndCreatesVersion2() {
        lenient().when(userRepository.findByEmail("super@hirrapp.com")).thenReturn(Optional.of(superAdminUser));

        ReferralFinancialPeriodEntity period = ReferralFinancialPeriodEntity.builder()
                .id(500L)
                .periodReference("FPER-2026-11")
                .companyId(companyId)
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .currency("USD")
                .status(FinancialPeriodStatus.CLOSED)
                .latestSnapshotId(700L)
                .latestSnapshotVersion(1)
                .build();

        ReferralLedgerPeriodSnapshotEntity snapV1 = ReferralLedgerPeriodSnapshotEntity.builder()
                .id(700L)
                .snapshotReference("LSNAP-V1")
                .financialPeriodId(500L)
                .companyId(companyId)
                .snapshotVersion(1)
                .status(LedgerSnapshotStatus.FINALIZED)
                .build();

        when(periodRepository.findWithLockByPeriodReference("FPER-2026-11")).thenReturn(Optional.of(period));
        when(periodRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // 1. Reopen by Super Admin
        FinancialPeriodDto reopened = periodService.reopenFinancialPeriod(
                "FPER-2026-11", new ReopenFinancialPeriodRequest("Late adjustment required", "AUTH-99"), superAdminAuth);
        assertEquals(FinancialPeriodStatus.REOPENED, reopened.getStatus());

        // 2. Re-close creates v2 and marks v1 SUPERSEDED
        when(snapshotRepository.findByFinancialPeriodIdAndStatus(500L, LedgerSnapshotStatus.FINALIZED)).thenReturn(Optional.of(snapV1));
        when(journalRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());
        when(discrepancyRepository.findByCompanyIdAndStatus(companyId, LedgerDiscrepancyStatus.NEWLY_DETECTED)).thenReturn(Collections.emptyList());
        when(escrowAllocationRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());
        when(pendingPayableRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());
        when(compensationRecordRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());
        when(snapshotRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        LedgerPeriodSnapshotDto snapV2 = periodService.closeFinancialPeriod("FPER-2026-11", null, superAdminAuth);

        assertEquals(LedgerSnapshotStatus.SUPERSEDED, snapV1.getStatus());
        assertEquals(2, snapV2.getSnapshotVersion());
        assertEquals(LedgerSnapshotStatus.FINALIZED, snapV2.getStatus());
        assertEquals(FinancialPeriodStatus.CLOSED, period.getStatus());
    }

    @Test
    @DisplayName("13.8 & 13.9: Historical balance verification passes when unchanged and detects discrepancy if ledger altered")
    void test13_8_And_13_9_HistoricalBalanceVerification() {
        mockCompanyAdminAccess();

        ReferralFinancialPeriodEntity period = ReferralFinancialPeriodEntity.builder()
                .id(500L)
                .periodReference("FPER-2026-11")
                .companyId(companyId)
                .periodName("November 2026")
                .periodType(FinancialPeriodType.MONTHLY)
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .currency("USD")
                .status(FinancialPeriodStatus.OPEN)
                .latestSnapshotVersion(0)
                .build();

        ReferralLedgerJournalEntity periodJournal = ReferralLedgerJournalEntity.builder()
                .id(2L)
                .journalNumber("JRN-PER-2")
                .companyId(companyId)
                .currency("USD")
                .postingStatus(PostingStatus.POSTED)
                .totalDebitAmount(new BigDecimal("1000.0000"))
                .totalCreditAmount(new BigDecimal("1000.0000"))
                .postedAt(LocalDateTime.of(2026, 11, 10, 14, 30))
                .build();

        ReferralLedgerEntryEntity perE1 = ReferralLedgerEntryEntity.builder()
                .id(20L).journal(periodJournal).accountCode("2010").accountName("Company Liability")
                .direction(EntryDirection.DEBIT).amount(new BigDecimal("1000.0000")).currency("USD").build();
        ReferralLedgerEntryEntity perE2 = ReferralLedgerEntryEntity.builder()
                .id(21L).journal(periodJournal).accountCode("2020").accountName("Reward Payable")
                .direction(EntryDirection.CREDIT).amount(new BigDecimal("1000.0000")).currency("USD").build();

        when(periodRepository.findWithLockByPeriodReference("FPER-2026-11")).thenReturn(Optional.of(period));
        when(periodRepository.findByPeriodReference("FPER-2026-11")).thenReturn(Optional.of(period));
        when(periodRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(journalRepository.findByCompanyId(companyId)).thenReturn(List.of(periodJournal));
        when(entryRepository.findByJournalIdOrderByEntrySequenceAsc(2L)).thenReturn(List.of(perE1, perE2));
        when(accountRepository.existsByAccountCode(anyString())).thenReturn(true);
        when(accountRepository.findFirstByAccountCode("2010")).thenReturn(Optional.of(
                ReferralLedgerAccountEntity.builder().accountCode("2010").accountName("Company Liability").accountType(AccountType.LIABILITY).build()));
        when(accountRepository.findFirstByAccountCode("2020")).thenReturn(Optional.of(
                ReferralLedgerAccountEntity.builder().accountCode("2020").accountName("Reward Payable").accountType(AccountType.LIABILITY).build()));
        when(discrepancyRepository.findByCompanyIdAndStatus(companyId, LedgerDiscrepancyStatus.NEWLY_DETECTED)).thenReturn(Collections.emptyList());
        when(escrowAllocationRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());
        when(pendingPayableRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());
        when(compensationRecordRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());

        final ReferralLedgerPeriodSnapshotEntity[] savedSnapHolder = new ReferralLedgerPeriodSnapshotEntity[1];
        when(snapshotRepository.save(any())).thenAnswer(inv -> {
            ReferralLedgerPeriodSnapshotEntity s = inv.getArgument(0);
            s.setId(700L);
            savedSnapHolder[0] = s;
            return s;
        });

        // Close period to produce authentic snapshot
        periodService.closeFinancialPeriod("FPER-2026-11", null, companyAdminAuth);

        when(snapshotRepository.findByFinancialPeriodIdOrderBySnapshotVersionDesc(500L))
                .thenReturn(List.of(savedSnapHolder[0]));
        when(accountSnapshotRepository.findByPeriodSnapshotIdOrderByAccountCodeAsc(700L))
                .thenReturn(savedSnapHolder[0].getAccountBalances());
        when(verificationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // 1. Verify when ledger is intact -> VERIFIED
        HistoricalBalanceVerificationDto verifiedResult = periodService.verifyHistoricalBalance("FPER-2026-11", null, companyAdminAuth);
        assertEquals(HistoricalVerificationOutcome.VERIFIED, verifiedResult.getOutcome());
        assertTrue(verifiedResult.getHashMatches());
        assertTrue(verifiedResult.getBalancesMatch());
        assertEquals(0, verifiedResult.getAccountsMismatched());

        // 2. Simulate unauthorized post-close tampering on entry amount (e.g. changed from 1000 to 800)
        perE1.setAmount(new BigDecimal("800.0000"));
        HistoricalBalanceVerificationDto tamperedResult = periodService.verifyHistoricalBalance("FPER-2026-11", null, companyAdminAuth);
        assertEquals(HistoricalVerificationOutcome.DISCREPANCY_FOUND, tamperedResult.getOutcome());
        assertFalse(tamperedResult.getHashMatches());
        assertFalse(tamperedResult.getBalancesMatch());
        assertNotNull(tamperedResult.getDiscrepancyDetails());
    }

    @Test
    @DisplayName("13.10: Posting a journal into a CLOSED or CLOSING financial period is rejected")
    void test13_10_ClosedPeriodBlocksNewJournalPosting() {
        ReferralLedgerAuditLogRepository ledgerAuditRepo = mock(ReferralLedgerAuditLogRepository.class);
        CurrencyPrecisionService precisionService = mock(CurrencyPrecisionService.class);
        ReferralLedgerAccountService acctService = mock(ReferralLedgerAccountService.class);

        ReferralLedgerServiceImpl ledgerService = new ReferralLedgerServiceImpl(
                journalRepository, entryRepository, accountRepository, ledgerAuditRepo, precisionService, null, acctService
        );
        ReflectionTestUtils.setField(ledgerService, "financialPeriodRepository", periodRepository);

        when(journalRepository.findByIdempotencyKey("IDEM-JRN-CLOSED")).thenReturn(Optional.empty());

        ReferralLedgerAccountEntity acct1 = ReferralLedgerAccountEntity.builder()
                .id(1L).accountCode("1010").accountName("Cash").currency("USD")
                .status(AccountStatus.ACTIVE).isPostingAllowed(true).build();
        ReferralLedgerAccountEntity acct2 = ReferralLedgerAccountEntity.builder()
                .id(2L).accountCode("2010").accountName("Liability").currency("USD")
                .status(AccountStatus.ACTIVE).isPostingAllowed(true).build();
        when(accountRepository.findResolvableAccounts(eq("1010"), any())).thenReturn(List.of(acct1));
        when(accountRepository.findResolvableAccounts(eq("2010"), any())).thenReturn(List.of(acct2));

        when(periodRepository.existsPeriodInStatusCoveringTimestamp(eq(companyId), eq("USD"), any(), any()))
                .thenReturn(true);

        PostJournalRequest postReq = PostJournalRequest.builder()
                .companyId(companyId)
                .sourceModule("REFERRAL_ESCROW")
                .sourceEventReference("EVT-100")
                .idempotencyKey("IDEM-JRN-CLOSED")
                .currency("USD")
                .entries(List.of(
                        PostJournalEntryRequest.builder().accountCode("1010").direction(EntryDirection.DEBIT).amount(new BigDecimal("500.00")).currency("USD").build(),
                        PostJournalEntryRequest.builder().accountCode("2010").direction(EntryDirection.CREDIT).amount(new BigDecimal("500.00")).currency("USD").build()
                ))
                .build();

        assertThrows(BusinessException.class, () -> ledgerService.postJournal(postReq, 1L));
        verify(journalRepository, never()).save(any());
    }

    @Test
    @DisplayName("13.11: Tenant isolation and administrative role restrictions are enforced")
    void test13_11_TenantIsolationAndAuthorization() {
        when(userRepository.findByEmail("admin@company.com")).thenReturn(Optional.of(companyAdminUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(999L, 1L)).thenReturn(Optional.empty());

        CreateFinancialPeriodRequest foreignReq = CreateFinancialPeriodRequest.builder()
                .companyId(999L)
                .periodName("Foreign Period")
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .build();

        assertThrows(AccessDeniedException.class, () -> periodService.createFinancialPeriod(foreignReq, companyAdminAuth));

        // Company admin cannot reopen a closed period (requires platform admin)
        assertThrows(AccessDeniedException.class, () ->
                periodService.reopenFinancialPeriod("FPER-2026-11", new ReopenFinancialPeriodRequest("Reason", null), companyAdminAuth)
        );
    }
}

