package com.hyrrapp.modules.referral.ledger.service;

import com.hyrrapp.modules.referral.ledger.dto.*;
import com.hyrrapp.modules.referral.ledger.enums.PostingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

public interface ReferralLedgerService {

    /**
     * Validates a proposed journal against accounting invariants without persisting.
     */
    ValidateJournalResultDto validateProposedJournal(PostJournalRequest request);

    /**
     * Authoritative atomic journal posting service.
     */
    JournalDto postJournal(PostJournalRequest request, Long actorUserId);

    /**
     * Post a classified business event by resolving its account mapping and generating balanced entries.
     */
    JournalDto postClassifiedTransaction(PostClassifiedTransactionRequest request, Long actorUserId);

    /**
     * Compensate an existing posted journal with an inverted compensating journal.
     */
    JournalDto compensateJournal(Long companyId, Long journalId, CompensateJournalRequest request, Long actorUserId);

    JournalDto getJournalById(Long companyId, Long journalId);

    JournalDto getJournalByNumber(Long companyId, String journalNumber);

    Page<JournalDto> searchJournals(
            Long companyId,
            PostingStatus status,
            String sourceModule,
            LocalDateTime fromDate,
            LocalDateTime toDate,
            Pageable pageable
    );

    List<AccountBalanceSummaryDto> getCompanyAccountBalances(Long companyId);

    AccountBalanceSummaryDto getAccountBalance(Long companyId, String accountCode, String currency);

    // ── Dedicated Business Event Posting Integrations ──

    JournalDto postFundingDepositJournal(PostFundingJournalRequest request, Long actorUserId);

    JournalDto postRewardClearanceJournal(PostRewardJournalRequest request, Long actorUserId);

    JournalDto postCampaignReservationJournal(PostClassifiedTransactionRequest request, Long actorUserId);

    JournalDto postBountyConsumptionJournal(PostClassifiedTransactionRequest request, Long actorUserId);

    JournalDto postReservationReleaseJournal(PostClassifiedTransactionRequest request, Long actorUserId);

    JournalDto postUnusedRecoveryJournal(PostClassifiedTransactionRequest request, Long actorUserId);
}
