package com.hyrrapp.modules.referral.ledger.repository;

import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerEntryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface ReferralLedgerEntryRepository extends JpaRepository<ReferralLedgerEntryEntity, Long> {

    List<ReferralLedgerEntryEntity> findByJournalIdOrderByEntrySequenceAsc(Long journalId);

    boolean existsByAccountCode(String accountCode);

    interface AccountBalanceProjection {
        String getAccountCode();
        String getAccountName();
        String getCurrency();
        BigDecimal getTotalDebit();
        BigDecimal getTotalCredit();
    }

    @Query("SELECT e.accountCode AS accountCode, e.accountName AS accountName, e.currency AS currency, " +
            "SUM(CASE WHEN e.direction = com.hyrrapp.modules.referral.ledger.enums.EntryDirection.DEBIT THEN e.amount ELSE 0 END) AS totalDebit, " +
            "SUM(CASE WHEN e.direction = com.hyrrapp.modules.referral.ledger.enums.EntryDirection.CREDIT THEN e.amount ELSE 0 END) AS totalCredit " +
            "FROM ReferralLedgerEntryEntity e JOIN e.journal j " +
            "WHERE e.companyId = :companyId AND j.postingStatus IN (com.hyrrapp.modules.referral.ledger.enums.PostingStatus.POSTED, com.hyrrapp.modules.referral.ledger.enums.PostingStatus.COMPENSATED) " +
            "GROUP BY e.accountCode, e.accountName, e.currency")
    List<AccountBalanceProjection> calculatePostedBalancesByCompany(@Param("companyId") Long companyId);

    @Query("SELECT e.accountCode AS accountCode, e.accountName AS accountName, e.currency AS currency, " +
            "SUM(CASE WHEN e.direction = com.hyrrapp.modules.referral.ledger.enums.EntryDirection.DEBIT THEN e.amount ELSE 0 END) AS totalDebit, " +
            "SUM(CASE WHEN e.direction = com.hyrrapp.modules.referral.ledger.enums.EntryDirection.CREDIT THEN e.amount ELSE 0 END) AS totalCredit " +
            "FROM ReferralLedgerEntryEntity e JOIN e.journal j " +
            "WHERE j.postingStatus IN (com.hyrrapp.modules.referral.ledger.enums.PostingStatus.POSTED, com.hyrrapp.modules.referral.ledger.enums.PostingStatus.COMPENSATED) " +
            "GROUP BY e.accountCode, e.accountName, e.currency")
    List<AccountBalanceProjection> calculatePostedBalancesAll();

    @Query("SELECT e.accountCode AS accountCode, e.accountName AS accountName, e.currency AS currency, " +
            "SUM(CASE WHEN e.direction = com.hyrrapp.modules.referral.ledger.enums.EntryDirection.DEBIT THEN e.amount ELSE 0 END) AS totalDebit, " +
            "SUM(CASE WHEN e.direction = com.hyrrapp.modules.referral.ledger.enums.EntryDirection.CREDIT THEN e.amount ELSE 0 END) AS totalCredit " +
            "FROM ReferralLedgerEntryEntity e JOIN e.journal j " +
            "WHERE e.companyId = :companyId AND e.accountCode = :accountCode AND e.currency = :currency AND j.postingStatus IN (com.hyrrapp.modules.referral.ledger.enums.PostingStatus.POSTED, com.hyrrapp.modules.referral.ledger.enums.PostingStatus.COMPENSATED) " +
            "GROUP BY e.accountCode, e.accountName, e.currency")
    List<AccountBalanceProjection> calculatePostedBalanceForAccount(
            @Param("companyId") Long companyId,
            @Param("accountCode") String accountCode,
            @Param("currency") String currency
    );
}

