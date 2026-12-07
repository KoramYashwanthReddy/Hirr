package com.hyrrapp.modules.referral.ledger.repository;

import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerJournalEntity;
import com.hyrrapp.modules.referral.ledger.enums.PostingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface ReferralLedgerJournalRepository extends JpaRepository<ReferralLedgerJournalEntity, Long>, JpaSpecificationExecutor<ReferralLedgerJournalEntity> {

    Optional<ReferralLedgerJournalEntity> findByJournalNumber(String journalNumber);

    Optional<ReferralLedgerJournalEntity> findByIdempotencyKey(String idempotencyKey);

    Page<ReferralLedgerJournalEntity> findByCompanyId(Long companyId, Pageable pageable);

    java.util.List<ReferralLedgerJournalEntity> findByCompanyId(Long companyId);

    java.util.List<ReferralLedgerJournalEntity> findBySourceModuleAndSourceEventReference(String sourceModule, String sourceEventReference);

    java.util.List<ReferralLedgerJournalEntity> findByReversalOfJournalId(Long reversalOfJournalId);

    Page<ReferralLedgerJournalEntity> findByCompanyIdAndPostingStatus(Long companyId, PostingStatus postingStatus, Pageable pageable);

    @Query("SELECT j FROM ReferralLedgerJournalEntity j WHERE j.companyId = :companyId " +
            "AND (:status IS NULL OR j.postingStatus = :status) " +
            "AND (:sourceModule IS NULL OR j.sourceModule = :sourceModule) " +
            "AND (:fromDate IS NULL OR j.postedAt >= :fromDate) " +
            "AND (:toDate IS NULL OR j.postedAt <= :toDate)")
    Page<ReferralLedgerJournalEntity> searchJournals(
            @Param("companyId") Long companyId,
            @Param("status") PostingStatus status,
            @Param("sourceModule") String sourceModule,
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate,
            Pageable pageable
    );

    boolean existsByIdempotencyKey(String idempotencyKey);
}

