package com.hyrrapp.modules.referral.ledger.service;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService;
import com.hyrrapp.modules.referral.ledger.dto.*;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerAccountEntity;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerEntryEntity;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerJournalEntity;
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

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReferralLedgerServiceTest {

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
    @DisplayName("Invariant 1 & 2: Post balanced two-entry journal succeeds")
    void testPostBalancedTwoEntryJournal_Success() {
        PostJournalRequest request = PostJournalRequest.builder()
                .companyId(companyId)
                .sourceModule("REFERRAL_FUNDING")
                .sourceEventReference("DEP-1001")
                .idempotencyKey("IDEMP-DEP-1001")
                .currency("USD")
                .description("Initial funding deposit")
                .entries(List.of(
                        PostJournalEntryRequest.builder()
                                .accountCode("1010-CASH-ESCROW")
                                .direction(EntryDirection.DEBIT)
                                .amount(new BigDecimal("5000.00"))
                                .build(),
                        PostJournalEntryRequest.builder()
                                .accountCode("2010-COMPANY-REFERRAL-FUNDS")
                                .direction(EntryDirection.CREDIT)
                                .amount(new BigDecimal("5000.00"))
                                .build()
                ))
                .build();

        when(journalRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
        when(journalRepository.save(any(ReferralLedgerJournalEntity.class))).thenAnswer(invocation -> {
            ReferralLedgerJournalEntity j = invocation.getArgument(0);
            j.setId(10L);
            return j;
        });

        JournalDto result = ledgerService.postJournal(request, actorUserId);

        assertNotNull(result);
        assertEquals(PostingStatus.POSTED, result.getPostingStatus());
        assertEquals(new BigDecimal("5000.00"), result.getTotalDebitAmount());
        assertEquals(new BigDecimal("5000.00"), result.getTotalCreditAmount());
        assertEquals(2, result.getEntryCount());
        verify(journalRepository, times(1)).save(any(ReferralLedgerJournalEntity.class));
    }

    @Test
    @DisplayName("Invariant 1 & 2: Post balanced multi-entry journal succeeds (1 Debit, 3 Credits)")
    void testPostBalancedMultiEntryJournal_Success() {
        PostJournalRequest request = PostJournalRequest.builder()
                .companyId(companyId)
                .sourceModule("REWARD_CLASSIFICATION")
                .sourceEventReference("OBL-1001")
                .idempotencyKey("IDEMP-OBL-1001")
                .currency("USD")
                .description("Reward settlement with withholding and commission")
                .entries(List.of(
                        PostJournalEntryRequest.builder()
                                .accountCode("2010-COMPANY-REFERRAL-FUNDS")
                                .direction(EntryDirection.DEBIT)
                                .amount(new BigDecimal("1000.00"))
                                .build(),
                        PostJournalEntryRequest.builder()
                                .accountCode("2020-REWARD-PAYABLE")
                                .direction(EntryDirection.CREDIT)
                                .amount(new BigDecimal("720.00"))
                                .build(),
                        PostJournalEntryRequest.builder()
                                .accountCode("2030-WITHHOLDING-TAX-PAYABLE")
                                .direction(EntryDirection.CREDIT)
                                .amount(new BigDecimal("180.00"))
                                .build(),
                        PostJournalEntryRequest.builder()
                                .accountCode("4010-COMMISSION-REVENUE")
                                .direction(EntryDirection.CREDIT)
                                .amount(new BigDecimal("100.00"))
                                .build()
                ))
                .build();

        when(journalRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
        when(journalRepository.save(any(ReferralLedgerJournalEntity.class))).thenAnswer(invocation -> {
            ReferralLedgerJournalEntity j = invocation.getArgument(0);
            j.setId(11L);
            return j;
        });

        JournalDto result = ledgerService.postJournal(request, actorUserId);

        assertNotNull(result);
        assertEquals(PostingStatus.POSTED, result.getPostingStatus());
        assertEquals(new BigDecimal("1000.00"), result.getTotalDebitAmount());
        assertEquals(new BigDecimal("1000.00"), result.getTotalCreditAmount());
        assertEquals(4, result.getEntryCount());
    }

    @Test
    @DisplayName("Invariant 2: Reject unbalanced journal")
    void testPostUnbalancedJournal_ThrowsException() {
        PostJournalRequest request = PostJournalRequest.builder()
                .companyId(companyId)
                .sourceModule("MANUAL")
                .sourceEventReference("EVT-1")
                .idempotencyKey("IDEMP-UNBAL")
                .currency("USD")
                .entries(List.of(
                        PostJournalEntryRequest.builder()
                                .accountCode("1010-CASH")
                                .direction(EntryDirection.DEBIT)
                                .amount(new BigDecimal("500.00"))
                                .build(),
                        PostJournalEntryRequest.builder()
                                .accountCode("2010-FUNDS")
                                .direction(EntryDirection.CREDIT)
                                .amount(new BigDecimal("400.00"))
                                .build()
                ))
                .build();

        when(journalRepository.findByIdempotencyKey("IDEMP-UNBAL")).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class, () -> ledgerService.postJournal(request, actorUserId));
        assertEquals(ErrorCode.UNBALANCED_JOURNAL_ENTRY, ex.getErrorCode());
    }

    @Test
    @DisplayName("Invariant 1: Reject journal with fewer than 2 entries")
    void testPostSingleEntryJournal_ThrowsException() {
        PostJournalRequest request = PostJournalRequest.builder()
                .companyId(companyId)
                .sourceModule("MANUAL")
                .sourceEventReference("EVT-2")
                .idempotencyKey("IDEMP-SINGLE")
                .currency("USD")
                .entries(List.of(
                        PostJournalEntryRequest.builder()
                                .accountCode("1010-CASH")
                                .direction(EntryDirection.DEBIT)
                                .amount(new BigDecimal("500.00"))
                                .build()
                ))
                .build();

        BusinessException ex = assertThrows(BusinessException.class, () -> ledgerService.postJournal(request, actorUserId));
        assertEquals(ErrorCode.INVALID_JOURNAL_ENTRY_COUNT, ex.getErrorCode());
    }

    @Test
    @DisplayName("Module 47: Reject posting to inactive account")
    void testPostJournal_InactiveAccount_ThrowsException() {
        PostJournalRequest request = PostJournalRequest.builder()
                .companyId(companyId)
                .sourceModule("MANUAL")
                .sourceEventReference("EVT-INACTIVE")
                .idempotencyKey("IDEMP-INACTIVE")
                .currency("USD")
                .entries(List.of(
                        PostJournalEntryRequest.builder().accountCode("1010-CASH").direction(EntryDirection.DEBIT).amount(new BigDecimal("100.00")).build(),
                        PostJournalEntryRequest.builder().accountCode("2010-LIABILITY").direction(EntryDirection.CREDIT).amount(new BigDecimal("100.00")).build()
                ))
                .build();

        ReferralLedgerAccountEntity inactiveAcct = ReferralLedgerAccountEntity.builder()
                .id(1L)
                .accountCode("1010-CASH")
                .status(com.hyrrapp.modules.referral.ledger.enums.AccountStatus.INACTIVE)
                .isPostingAllowed(true)
                .build();

        when(accountRepository.findResolvableAccounts("1010-CASH", companyId)).thenReturn(List.of(inactiveAcct));

        BusinessException ex = assertThrows(BusinessException.class, () -> ledgerService.postJournal(request, actorUserId));
        assertEquals(ErrorCode.ACCOUNT_INACTIVE, ex.getErrorCode());
    }

    @Test
    @DisplayName("Module 47: Reject posting to non-posting grouping account")
    void testPostJournal_GroupingAccount_ThrowsException() {
        PostJournalRequest request = PostJournalRequest.builder()
                .companyId(companyId)
                .sourceModule("MANUAL")
                .sourceEventReference("EVT-GROUP")
                .idempotencyKey("IDEMP-GROUP")
                .currency("USD")
                .entries(List.of(
                        PostJournalEntryRequest.builder().accountCode("1000-ASSETS").direction(EntryDirection.DEBIT).amount(new BigDecimal("100.00")).build(),
                        PostJournalEntryRequest.builder().accountCode("2010-LIABILITY").direction(EntryDirection.CREDIT).amount(new BigDecimal("100.00")).build()
                ))
                .build();

        ReferralLedgerAccountEntity groupingAcct = ReferralLedgerAccountEntity.builder()
                .id(1L)
                .accountCode("1000-ASSETS")
                .status(com.hyrrapp.modules.referral.ledger.enums.AccountStatus.ACTIVE)
                .isPostingAllowed(false)
                .build();

        when(accountRepository.findResolvableAccounts("1000-ASSETS", companyId)).thenReturn(List.of(groupingAcct));

        BusinessException ex = assertThrows(BusinessException.class, () -> ledgerService.postJournal(request, actorUserId));
        assertEquals(ErrorCode.ACCOUNT_POSTING_NOT_ALLOWED, ex.getErrorCode());
    }

    @Test
    @DisplayName("Idempotency: Replaying identical request returns existing journal")
    void testIdempotentPosting_ReturnsExistingJournal() {
        PostJournalRequest request = PostJournalRequest.builder()
                .companyId(companyId)
                .sourceModule("REFERRAL_FUNDING")
                .sourceEventReference("DEP-1001")
                .idempotencyKey("IDEMP-DEP-1001")
                .currency("USD")
                .entries(List.of(
                        PostJournalEntryRequest.builder().accountCode("1010").direction(EntryDirection.DEBIT).amount(new BigDecimal("100.00")).build(),
                        PostJournalEntryRequest.builder().accountCode("2010").direction(EntryDirection.CREDIT).amount(new BigDecimal("100.00")).build()
                ))
                .build();

        ReferralLedgerJournalEntity existing = ReferralLedgerJournalEntity.builder()
                .id(99L)
                .journalNumber("JRN-EXISTING-1")
                .companyId(companyId)
                .postingStatus(PostingStatus.POSTED)
                .sourceModule("REFERRAL_FUNDING")
                .sourceEventReference("DEP-1001")
                .idempotencyKey("IDEMP-DEP-1001")
                .currency("USD")
                .totalDebitAmount(new BigDecimal("100.00"))
                .totalCreditAmount(new BigDecimal("100.00"))
                .entryCount(2)
                .build();

        when(journalRepository.findByIdempotencyKey("IDEMP-DEP-1001")).thenReturn(Optional.of(existing));

        JournalDto result = ledgerService.postJournal(request, actorUserId);

        assertNotNull(result);
        assertEquals(99L, result.getId());
        assertEquals("JRN-EXISTING-1", result.getJournalNumber());
        verify(journalRepository, never()).save(any());
    }

    @Test
    @DisplayName("Idempotency: Key reused with different financial content throws IDEMPOTENCY_CONFLICT")
    void testIdempotencyConflict_ThrowsException() {
        PostJournalRequest request = PostJournalRequest.builder()
                .companyId(companyId)
                .sourceModule("REFERRAL_FUNDING")
                .sourceEventReference("DEP-DIFF")
                .idempotencyKey("IDEMP-KEY-REUSED")
                .currency("USD")
                .entries(List.of(
                        PostJournalEntryRequest.builder().accountCode("1010").direction(EntryDirection.DEBIT).amount(new BigDecimal("100.00")).build(),
                        PostJournalEntryRequest.builder().accountCode("2010").direction(EntryDirection.CREDIT).amount(new BigDecimal("100.00")).build()
                ))
                .build();

        ReferralLedgerJournalEntity existing = ReferralLedgerJournalEntity.builder()
                .id(99L)
                .companyId(companyId)
                .sourceEventReference("DEP-ORIGINAL") // Mismatch!
                .currency("USD")
                .totalDebitAmount(new BigDecimal("100.00"))
                .entryCount(2)
                .build();

        when(journalRepository.findByIdempotencyKey("IDEMP-KEY-REUSED")).thenReturn(Optional.of(existing));

        BusinessException ex = assertThrows(BusinessException.class, () -> ledgerService.postJournal(request, actorUserId));
        assertEquals(ErrorCode.IDEMPOTENCY_CONFLICT, ex.getErrorCode());
    }

    @Test
    @DisplayName("Immutability & Compensation: Full reversal journal inverts entries and marks original COMPENSATED")
    void testCompensateJournal_Success() {
        Long originalId = 50L;
        ReferralLedgerJournalEntity original = ReferralLedgerJournalEntity.builder()
                .id(originalId)
                .journalNumber("JRN-ORIG-100")
                .companyId(companyId)
                .postingStatus(PostingStatus.POSTED)
                .idempotencyKey("IDEMP-ORIG-100")
                .currency("USD")
                .totalDebitAmount(new BigDecimal("300.00"))
                .totalCreditAmount(new BigDecimal("300.00"))
                .entryCount(2)
                .build();

        ReferralLedgerEntryEntity entry1 = ReferralLedgerEntryEntity.builder()
                .id(1L)
                .entrySequence(1)
                .accountCode("1010")
                .accountName("Cash")
                .direction(EntryDirection.DEBIT)
                .amount(new BigDecimal("300.00"))
                .currency("USD")
                .companyId(companyId)
                .build();

        ReferralLedgerEntryEntity entry2 = ReferralLedgerEntryEntity.builder()
                .id(2L)
                .entrySequence(2)
                .accountCode("2010")
                .accountName("Liability")
                .direction(EntryDirection.CREDIT)
                .amount(new BigDecimal("300.00"))
                .currency("USD")
                .companyId(companyId)
                .build();

        when(journalRepository.findById(originalId)).thenReturn(Optional.of(original));
        when(entryRepository.findByJournalIdOrderByEntrySequenceAsc(originalId)).thenReturn(List.of(entry1, entry2));
        when(journalRepository.save(any(ReferralLedgerJournalEntity.class))).thenAnswer(i -> {
            ReferralLedgerJournalEntity j = i.getArgument(0);
            if (j.getId() == null) j.setId(51L);
            return j;
        });

        CompensateJournalRequest req = new CompensateJournalRequest("Erroneous deposit cancelled");
        JournalDto reversal = ledgerService.compensateJournal(companyId, originalId, req, actorUserId);

        assertNotNull(reversal);
        assertEquals(originalId, reversal.getReversalOfJournalId());
        assertEquals("COMPENSATION", reversal.getSourceModule());
        assertEquals(PostingStatus.COMPENSATED, original.getPostingStatus());
        assertEquals(reversal.getId(), original.getReversedByJournalId());
    }

    @Test
    @DisplayName("Immutability: Double compensation is strictly rejected")
    void testCompensateJournal_AlreadyReversed_ThrowsException() {
        Long originalId = 50L;
        ReferralLedgerJournalEntity original = ReferralLedgerJournalEntity.builder()
                .id(originalId)
                .postingStatus(PostingStatus.POSTED)
                .companyId(companyId)
                .reversedByJournalId(999L) // Already compensated!
                .build();

        when(journalRepository.findById(originalId)).thenReturn(Optional.of(original));

        CompensateJournalRequest req = new CompensateJournalRequest("Second attempt");
        BusinessException ex = assertThrows(BusinessException.class, () -> ledgerService.compensateJournal(companyId, originalId, req, actorUserId));
        assertEquals(ErrorCode.JOURNAL_ALREADY_REVERSED, ex.getErrorCode());
    }

    @Test
    @DisplayName("Domain Integration: Post funding deposit journal (Module 37)")
    void testPostFundingDepositJournal() {
        PostFundingJournalRequest req = PostFundingJournalRequest.builder()
                .companyId(companyId)
                .transactionReference("TXN-FND-777")
                .amount(new BigDecimal("2500.00"))
                .currency("USD")
                .build();

        when(journalRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
        when(journalRepository.save(any())).thenAnswer(i -> {
            ReferralLedgerJournalEntity j = i.getArgument(0);
            j.setId(70L);
            return j;
        });

        JournalDto result = ledgerService.postFundingDepositJournal(req, actorUserId);

        assertNotNull(result);
        assertEquals("REFERRAL_FUNDING", result.getSourceModule());
        assertEquals(new BigDecimal("2500.00"), result.getTotalDebitAmount());
        assertEquals(new BigDecimal("2500.00"), result.getTotalCreditAmount());
    }

    @Test
    @DisplayName("Domain Integration: Post reward clearance journal (Module 45)")
    void testPostRewardClearanceJournal() {
        PostRewardJournalRequest req = PostRewardJournalRequest.builder()
                .companyId(companyId)
                .rewardObligationReference("OBL-999")
                .classificationReference("CLS-999")
                .grossRewardAmount(new BigDecimal("1000.00"))
                .netPayableRewardAmount(new BigDecimal("720.00"))
                .withholdingTaxAmount(new BigDecimal("180.00"))
                .platformCommissionAmount(new BigDecimal("100.00"))
                .currency("USD")
                .recipientUserId(200L)
                .build();

        // 1000 != 720 + 180 + 100 (which is 1000)
        when(journalRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
        when(journalRepository.save(any())).thenAnswer(i -> {
            ReferralLedgerJournalEntity j = i.getArgument(0);
            j.setId(80L);
            return j;
        });

        JournalDto result = ledgerService.postRewardClearanceJournal(req, actorUserId);

        assertNotNull(result);
        assertEquals("REWARD_CLASSIFICATION", result.getSourceModule());
        assertEquals(new BigDecimal("1000.00"), result.getTotalDebitAmount());
        assertEquals(new BigDecimal("1000.00"), result.getTotalCreditAmount());
    }
}

