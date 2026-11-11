package com.hyrrapp.modules.referral.ledger.service;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService;
import com.hyrrapp.modules.referral.ledger.dto.*;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerAccountEntity;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerEntryEntity;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerJournalEntity;
import com.hyrrapp.modules.referral.ledger.enums.AccountStatus;
import com.hyrrapp.modules.referral.ledger.enums.AccountType;
import com.hyrrapp.modules.referral.ledger.enums.EntryDirection;
import com.hyrrapp.modules.referral.ledger.enums.PostingStatus;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerAccountRepository;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerAuditLogRepository;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerEntryRepository;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerJournalRepository;
import com.hyrrapp.modules.referral.ledger.service.impl.ReferralLedgerServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@org.mockito.junit.jupiter.MockitoSettings(strictness = org.mockito.quality.Strictness.LENIENT)
class ReferralLedgerPostingInvariantsTest {

    @Mock
    private ReferralLedgerJournalRepository journalRepository;

    @Mock
    private ReferralLedgerEntryRepository entryRepository;

    @Mock
    private ReferralLedgerAccountRepository accountRepository;

    @Mock
    private ReferralLedgerAuditLogRepository auditLogRepository;

    @Mock
    private CurrencyPrecisionService currencyPrecisionService;

    @Mock
    private DomainEventPublisher eventPublisher;

    @Mock
    private ReferralLedgerAccountService accountService;

    @InjectMocks
    private ReferralLedgerServiceImpl ledgerService;

    private Long companyId = 100L;
    private Long actorUserId = 1L;

    @BeforeEach
    void setUp() {
        lenient().doNothing().when(currencyPrecisionService).validateSupportedCurrency(anyString());
        lenient().doNothing().when(currencyPrecisionService).validateInputPrecision(any(), anyString());
        lenient().doNothing().when(currencyPrecisionService).assertSameCurrency(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Invariant 1: Balanced journal posting with exact monetary arithmetic succeeds")
    void testBalancedJournalPosting_ExactMonetaryArithmetic_Success() {
        PostJournalRequest request = PostJournalRequest.builder()
                .companyId(companyId)
                .sourceModule("REFERRAL_FUNDING")
                .sourceEventReference("FUND-100")
                .idempotencyKey("IDEMP-F100")
                .currency("USD")
                .description("Funding deposit")
                .entries(List.of(
                        PostJournalEntryRequest.builder().accountCode("1010-CASH-ESCROW").direction(EntryDirection.DEBIT).amount(new BigDecimal("1250.75")).build(),
                        PostJournalEntryRequest.builder().accountCode("2010-COMPANY-REFERRAL-FUNDS").direction(EntryDirection.CREDIT).amount(new BigDecimal("1250.75")).build()
                ))
                .build();

        when(journalRepository.findByIdempotencyKey("IDEMP-F100")).thenReturn(Optional.empty());
        when(journalRepository.save(any(ReferralLedgerJournalEntity.class))).thenAnswer(inv -> {
            ReferralLedgerJournalEntity j = inv.getArgument(0);
            j.setId(1L);
            return j;
        });

        JournalDto result = ledgerService.postJournal(request, actorUserId);

        assertNotNull(result);
        assertEquals(PostingStatus.POSTED, result.getPostingStatus());
        assertEquals(new BigDecimal("1250.75"), result.getTotalDebitAmount());
        assertEquals(new BigDecimal("1250.75"), result.getTotalCreditAmount());
        assertEquals(2, result.getEntryCount());
        verify(journalRepository).save(any(ReferralLedgerJournalEntity.class));
    }

    @Test
    @DisplayName("Invariant 2: Reject unbalanced journal where total debits != total credits")
    void testUnbalancedJournal_Rejected() {
        PostJournalRequest request = PostJournalRequest.builder()
                .companyId(companyId)
                .sourceModule("REFERRAL_FUNDING")
                .sourceEventReference("FUND-UNBAL")
                .idempotencyKey("IDEMP-UNBAL")
                .currency("USD")
                .entries(List.of(
                        PostJournalEntryRequest.builder().accountCode("1010-CASH-ESCROW").direction(EntryDirection.DEBIT).amount(new BigDecimal("100.00")).build(),
                        PostJournalEntryRequest.builder().accountCode("2010-COMPANY-REFERRAL-FUNDS").direction(EntryDirection.CREDIT).amount(new BigDecimal("99.99")).build()
                ))
                .build();

        when(journalRepository.findByIdempotencyKey("IDEMP-UNBAL")).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class, () -> ledgerService.postJournal(request, actorUserId));
        assertEquals(ErrorCode.UNBALANCED_JOURNAL_ENTRY, ex.getErrorCode());
    }

    @Test
    @DisplayName("Invariant 3: Reject journal with fewer than 2 entries")
    void testFewerThanTwoEntries_Rejected() {
        PostJournalRequest request = PostJournalRequest.builder()
                .companyId(companyId)
                .sourceModule("TEST")
                .sourceEventReference("EVT-1")
                .idempotencyKey("IDEMP-1")
                .currency("USD")
                .entries(List.of(
                        PostJournalEntryRequest.builder().accountCode("1010-CASH-ESCROW").direction(EntryDirection.DEBIT).amount(new BigDecimal("100.00")).build()
                ))
                .build();

        BusinessException ex = assertThrows(BusinessException.class, () -> ledgerService.postJournal(request, actorUserId));
        assertEquals(ErrorCode.INVALID_JOURNAL_ENTRY_COUNT, ex.getErrorCode());
    }

    @Test
    @DisplayName("Invariant 4: Reject non-existent account code")
    void testNonExistentAccount_Rejected() {
        PostJournalRequest request = PostJournalRequest.builder()
                .companyId(companyId)
                .sourceModule("TEST")
                .sourceEventReference("EVT-2")
                .idempotencyKey("IDEMP-2")
                .currency("USD")
                .entries(List.of(
                        PostJournalEntryRequest.builder().accountCode("9999-NON-EXISTENT").direction(EntryDirection.DEBIT).amount(new BigDecimal("100.00")).build(),
                        PostJournalEntryRequest.builder().accountCode("2010-COMPANY-REFERRAL-FUNDS").direction(EntryDirection.CREDIT).amount(new BigDecimal("100.00")).build()
                ))
                .build();

        when(accountRepository.findResolvableAccounts("9999-NON-EXISTENT", companyId)).thenReturn(List.of());

        BusinessException ex = assertThrows(BusinessException.class, () -> ledgerService.postJournal(request, actorUserId));
        assertEquals(ErrorCode.LEDGER_ACCOUNT_NOT_FOUND, ex.getErrorCode());
    }

    @Test
    @DisplayName("Invariant 5: Reject inactive account")
    void testInactiveAccount_Rejected() {
        ReferralLedgerAccountEntity inactive = ReferralLedgerAccountEntity.builder()
                .id(50L)
                .accountCode("1050-INACTIVE")
                .status(AccountStatus.INACTIVE)
                .isPostingAllowed(true)
                .build();

        PostJournalRequest request = PostJournalRequest.builder()
                .companyId(companyId)
                .sourceModule("TEST")
                .sourceEventReference("EVT-3")
                .idempotencyKey("IDEMP-3")
                .currency("USD")
                .entries(List.of(
                        PostJournalEntryRequest.builder().accountCode("1050-INACTIVE").direction(EntryDirection.DEBIT).amount(new BigDecimal("100.00")).build(),
                        PostJournalEntryRequest.builder().accountCode("2010-COMPANY-REFERRAL-FUNDS").direction(EntryDirection.CREDIT).amount(new BigDecimal("100.00")).build()
                ))
                .build();

        when(accountRepository.findResolvableAccounts("1050-INACTIVE", companyId)).thenReturn(List.of(inactive));

        BusinessException ex = assertThrows(BusinessException.class, () -> ledgerService.postJournal(request, actorUserId));
        assertEquals(ErrorCode.ACCOUNT_INACTIVE, ex.getErrorCode());
    }

    @Test
    @DisplayName("Invariant 6: Reject grouping / non-posting account")
    void testGroupingAccount_Rejected() {
        ReferralLedgerAccountEntity grouping = ReferralLedgerAccountEntity.builder()
                .id(1L)
                .accountCode("1000-ASSETS")
                .status(AccountStatus.ACTIVE)
                .isPostingAllowed(false) // Grouping header
                .build();

        PostJournalRequest request = PostJournalRequest.builder()
                .companyId(companyId)
                .sourceModule("TEST")
                .sourceEventReference("EVT-4")
                .idempotencyKey("IDEMP-4")
                .currency("USD")
                .entries(List.of(
                        PostJournalEntryRequest.builder().accountCode("1000-ASSETS").direction(EntryDirection.DEBIT).amount(new BigDecimal("100.00")).build(),
                        PostJournalEntryRequest.builder().accountCode("2010-COMPANY-REFERRAL-FUNDS").direction(EntryDirection.CREDIT).amount(new BigDecimal("100.00")).build()
                ))
                .build();

        when(accountRepository.findResolvableAccounts("1000-ASSETS", companyId)).thenReturn(List.of(grouping));

        BusinessException ex = assertThrows(BusinessException.class, () -> ledgerService.postJournal(request, actorUserId));
        assertEquals(ErrorCode.ACCOUNT_POSTING_NOT_ALLOWED, ex.getErrorCode());
    }

    @Test
    @DisplayName("Invariant 7: Reject account currency restriction violation")
    void testAccountCurrencyRestrictionViolation_Rejected() {
        ReferralLedgerAccountEntity eurAccount = ReferralLedgerAccountEntity.builder()
                .id(20L)
                .accountCode("1020-EUR-CASH")
                .status(AccountStatus.ACTIVE)
                .isPostingAllowed(true)
                .currency("EUR") // Restricted to EUR
                .build();

        PostJournalRequest request = PostJournalRequest.builder()
                .companyId(companyId)
                .sourceModule("TEST")
                .sourceEventReference("EVT-5")
                .idempotencyKey("IDEMP-5")
                .currency("USD") // Post in USD
                .entries(List.of(
                        PostJournalEntryRequest.builder().accountCode("1020-EUR-CASH").direction(EntryDirection.DEBIT).amount(new BigDecimal("100.00")).build(),
                        PostJournalEntryRequest.builder().accountCode("2010-COMPANY-REFERRAL-FUNDS").direction(EntryDirection.CREDIT).amount(new BigDecimal("100.00")).build()
                ))
                .build();

        when(accountRepository.findResolvableAccounts("1020-EUR-CASH", companyId)).thenReturn(List.of(eurAccount));

        BusinessException ex = assertThrows(BusinessException.class, () -> ledgerService.postJournal(request, actorUserId));
        assertEquals(ErrorCode.ACCOUNT_CURRENCY_RESTRICTION_VIOLATION, ex.getErrorCode());
    }

    @Test
    @DisplayName("Invariant 8: Reject cross-tenant account usage")
    void testCrossTenantAccount_Rejected() {
        ReferralLedgerAccountEntity tenantAccount = ReferralLedgerAccountEntity.builder()
                .id(30L)
                .companyId(999L) // Belongs to company 999
                .accountCode("2099-CUSTOM-LIABILITY")
                .status(AccountStatus.ACTIVE)
                .isPostingAllowed(true)
                .build();

        PostJournalRequest request = PostJournalRequest.builder()
                .companyId(companyId) // Current company is 100
                .sourceModule("TEST")
                .sourceEventReference("EVT-6")
                .idempotencyKey("IDEMP-6")
                .currency("USD")
                .entries(List.of(
                        PostJournalEntryRequest.builder().accountCode("1010-CASH-ESCROW").direction(EntryDirection.DEBIT).amount(new BigDecimal("100.00")).build(),
                        PostJournalEntryRequest.builder().accountCode("2099-CUSTOM-LIABILITY").direction(EntryDirection.CREDIT).amount(new BigDecimal("100.00")).build()
                ))
                .build();

        when(accountRepository.findResolvableAccounts("2099-CUSTOM-LIABILITY", companyId)).thenReturn(List.of(tenantAccount));

        BusinessException ex = assertThrows(BusinessException.class, () -> ledgerService.postJournal(request, actorUserId));
        assertEquals(ErrorCode.UNAUTHORIZED_LEDGER_OPERATION, ex.getErrorCode());
    }

    @Test
    @DisplayName("Idempotency 1: Identical request returns committed journal replay")
    void testIdempotentReplay_Success() {
        ReferralLedgerJournalEntity existing = ReferralLedgerJournalEntity.builder()
                .id(99L)
                .journalNumber("JRN-EXISTING-1")
                .companyId(companyId)
                .postingStatus(PostingStatus.POSTED)
                .sourceModule("REFERRAL_FUNDING")
                .sourceEventReference("DEP-99")
                .idempotencyKey("IDEMP-DEP-99")
                .currency("USD")
                .totalDebitAmount(new BigDecimal("500.00"))
                .totalCreditAmount(new BigDecimal("500.00"))
                .entryCount(2)
                .build();

        PostJournalRequest request = PostJournalRequest.builder()
                .companyId(companyId)
                .sourceModule("REFERRAL_FUNDING")
                .sourceEventReference("DEP-99")
                .idempotencyKey("IDEMP-DEP-99")
                .currency("USD")
                .entries(List.of(
                        PostJournalEntryRequest.builder().accountCode("1010-CASH-ESCROW").direction(EntryDirection.DEBIT).amount(new BigDecimal("500.00")).build(),
                        PostJournalEntryRequest.builder().accountCode("2010-COMPANY-REFERRAL-FUNDS").direction(EntryDirection.CREDIT).amount(new BigDecimal("500.00")).build()
                ))
                .build();

        when(journalRepository.findByIdempotencyKey("IDEMP-DEP-99")).thenReturn(Optional.of(existing));

        JournalDto result = ledgerService.postJournal(request, actorUserId);

        assertNotNull(result);
        assertEquals("JRN-EXISTING-1", result.getJournalNumber());
        verify(journalRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Idempotency 2: Reusing idempotency key with differing financial details throws conflict")
    void testIdempotencyConflict_ThrowsException() {
        ReferralLedgerJournalEntity existing = ReferralLedgerJournalEntity.builder()
                .id(99L)
                .journalNumber("JRN-EXISTING-1")
                .companyId(companyId)
                .postingStatus(PostingStatus.POSTED)
                .sourceModule("REFERRAL_FUNDING")
                .sourceEventReference("DEP-99")
                .idempotencyKey("IDEMP-CONFLICT")
                .currency("USD")
                .totalDebitAmount(new BigDecimal("500.00"))
                .totalCreditAmount(new BigDecimal("500.00"))
                .entryCount(2)
                .build();

        // Request with different amount (750.00 instead of 500.00)
        PostJournalRequest request = PostJournalRequest.builder()
                .companyId(companyId)
                .sourceModule("REFERRAL_FUNDING")
                .sourceEventReference("DEP-99")
                .idempotencyKey("IDEMP-CONFLICT")
                .currency("USD")
                .entries(List.of(
                        PostJournalEntryRequest.builder().accountCode("1010-CASH-ESCROW").direction(EntryDirection.DEBIT).amount(new BigDecimal("750.00")).build(),
                        PostJournalEntryRequest.builder().accountCode("2010-COMPANY-REFERRAL-FUNDS").direction(EntryDirection.CREDIT).amount(new BigDecimal("750.00")).build()
                ))
                .build();

        when(journalRepository.findByIdempotencyKey("IDEMP-CONFLICT")).thenReturn(Optional.of(existing));

        BusinessException ex = assertThrows(BusinessException.class, () -> ledgerService.postJournal(request, actorUserId));
        assertEquals(ErrorCode.IDEMPOTENCY_CONFLICT, ex.getErrorCode());
    }

    @Test
    @DisplayName("Concurrency: Data integrity race condition recovers committed duplicate gracefully")
    void testConcurrentRaceCondition_ResolvedViaConstraintRecovery() {
        ReferralLedgerJournalEntity concurrent = ReferralLedgerJournalEntity.builder()
                .id(101L)
                .journalNumber("JRN-RACE-WINNER")
                .companyId(companyId)
                .postingStatus(PostingStatus.POSTED)
                .sourceModule("REFERRAL_FUNDING")
                .sourceEventReference("DEP-RACE")
                .idempotencyKey("IDEMP-RACE")
                .currency("USD")
                .totalDebitAmount(new BigDecimal("200.00"))
                .totalCreditAmount(new BigDecimal("200.00"))
                .entryCount(2)
                .build();

        PostJournalRequest request = PostJournalRequest.builder()
                .companyId(companyId)
                .sourceModule("REFERRAL_FUNDING")
                .sourceEventReference("DEP-RACE")
                .idempotencyKey("IDEMP-RACE")
                .currency("USD")
                .entries(List.of(
                        PostJournalEntryRequest.builder().accountCode("1010-CASH-ESCROW").direction(EntryDirection.DEBIT).amount(new BigDecimal("200.00")).build(),
                        PostJournalEntryRequest.builder().accountCode("2010-COMPANY-REFERRAL-FUNDS").direction(EntryDirection.CREDIT).amount(new BigDecimal("200.00")).build()
                ))
                .build();

        // 1st lookup: empty (race window)
        // 2nd lookup inside catch: committed entity present
        when(journalRepository.findByIdempotencyKey("IDEMP-RACE"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(concurrent));

        when(journalRepository.save(any())).thenThrow(new DataIntegrityViolationException("Unique key violation"));

        JournalDto result = ledgerService.postJournal(request, actorUserId);

        assertNotNull(result);
        assertEquals("JRN-RACE-WINNER", result.getJournalNumber());
    }

    @Test
    @DisplayName("Validation: Dry-run validateProposedJournal returns valid=true for balanced request")
    void testValidateProposedJournal_Valid() {
        PostJournalRequest request = PostJournalRequest.builder()
                .companyId(companyId)
                .sourceModule("TEST")
                .sourceEventReference("DRY-1")
                .idempotencyKey("DRY-1")
                .currency("USD")
                .entries(List.of(
                        PostJournalEntryRequest.builder().accountCode("1010-CASH-ESCROW").direction(EntryDirection.DEBIT).amount(new BigDecimal("300.00")).build(),
                        PostJournalEntryRequest.builder().accountCode("2010-COMPANY-REFERRAL-FUNDS").direction(EntryDirection.CREDIT).amount(new BigDecimal("300.00")).build()
                ))
                .build();

        ValidateJournalResultDto result = ledgerService.validateProposedJournal(request);

        assertNotNull(result);
        assertTrue(result.isValid());
        assertEquals(0, result.getErrors().size());
        assertEquals(new BigDecimal("300.00"), result.getTotalDebitAmount());
        assertEquals(new BigDecimal("300.00"), result.getTotalCreditAmount());
    }

    @Test
    @DisplayName("Validation: Dry-run validateProposedJournal returns valid=false with error messages on imbalance")
    void testValidateProposedJournal_Invalid() {
        PostJournalRequest request = PostJournalRequest.builder()
                .companyId(companyId)
                .sourceModule("TEST")
                .sourceEventReference("DRY-2")
                .idempotencyKey("DRY-2")
                .currency("USD")
                .entries(List.of(
                        PostJournalEntryRequest.builder().accountCode("1010-CASH-ESCROW").direction(EntryDirection.DEBIT).amount(new BigDecimal("300.00")).build(),
                        PostJournalEntryRequest.builder().accountCode("2010-COMPANY-REFERRAL-FUNDS").direction(EntryDirection.CREDIT).amount(new BigDecimal("250.00")).build()
                ))
                .build();

        ValidateJournalResultDto result = ledgerService.validateProposedJournal(request);

        assertNotNull(result);
        assertFalse(result.isValid());
        assertFalse(result.getErrors().isEmpty());
    }

    @Test
    @DisplayName("Integration: Post classified transaction resolves account mapping and balances journal")
    void testPostClassifiedTransaction_Success() {
        PostClassifiedTransactionRequest request = PostClassifiedTransactionRequest.builder()
                .companyId(companyId)
                .classificationCode("BOUNTY_RESERVATION")
                .sourceModule("CAMPAIGN_BUDGET")
                .sourceEventReference("RES-882")
                .idempotencyKey("IDEMP-RES-882")
                .amount(new BigDecimal("800.00"))
                .currency("USD")
                .description("Bounty reservation for engineering campaign")
                .build();

        ResolvedAccountMappingDto resolvedMapping = ResolvedAccountMappingDto.builder()
                .classificationCode("BOUNTY_RESERVATION")
                .classificationName("Campaign Bounty Reservation")
                .sourceModule("RESERVATION")
                .debitAccountCode("2010-COMPANY-REFERRAL-FUNDS")
                .debitAccountName("Company Referral Funds Liability")
                .creditAccountCode("1010-CASH-ESCROW")
                .creditAccountName("Cash & Escrow Clearing Account")
                .currency("USD")
                .build();

        when(accountService.resolveMapping(eq(companyId), eq("BOUNTY_RESERVATION"), eq("USD"))).thenReturn(resolvedMapping);
        when(journalRepository.findByIdempotencyKey("IDEMP-RES-882")).thenReturn(Optional.empty());
        when(journalRepository.save(any(ReferralLedgerJournalEntity.class))).thenAnswer(inv -> {
            ReferralLedgerJournalEntity j = inv.getArgument(0);
            j.setId(882L);
            return j;
        });

        JournalDto result = ledgerService.postClassifiedTransaction(request, actorUserId);

        assertNotNull(result);
        assertEquals(PostingStatus.POSTED, result.getPostingStatus());
        assertEquals("BOUNTY_RESERVATION", result.getClassificationCode());
        assertEquals(new BigDecimal("800.00"), result.getTotalDebitAmount());
        assertEquals(new BigDecimal("800.00"), result.getTotalCreditAmount());
    }
}
