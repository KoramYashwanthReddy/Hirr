package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralAuditEventEntity;
import com.hyrrapp.modules.referral.model.ReferralAuditEventCategory;
import com.hyrrapp.modules.referral.model.ReferralAuditOutcome;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Append-only repository for ReferralAuditEventEntity with tenant-scoped and referral-scoped finders (Module 07).
 */
@Repository
public interface ReferralAuditEventRepository extends JpaRepository<ReferralAuditEventEntity, Long>, JpaSpecificationExecutor<ReferralAuditEventEntity> {

    Optional<ReferralAuditEventEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<ReferralAuditEventEntity> findByEventUuid(String eventUuid);

    Optional<ReferralAuditEventEntity> findByIdAndReferralId(Long id, Long referralId);

    Optional<ReferralAuditEventEntity> findByIdAndReferralIdAndCompanyId(Long id, Long referralId, Long companyId);

    Page<ReferralAuditEventEntity> findByReferralIdOrderByOccurredAtDescIdDesc(Long referralId, Pageable pageable);

    Page<ReferralAuditEventEntity> findByReferralIdAndCompanyIdOrderByOccurredAtDescIdDesc(Long referralId, Long companyId, Pageable pageable);

    List<ReferralAuditEventEntity> findByReferralIdOrderByOccurredAtDescIdDesc(Long referralId);

    List<ReferralAuditEventEntity> findByReferralIdOrderByOccurredAtAscIdAsc(Long referralId);

    List<ReferralAuditEventEntity> findByLedgerTransactionReferenceOrderByOccurredAtAscIdAsc(String ledgerTransactionReference);

    List<ReferralAuditEventEntity> findByRewardIdOrderByOccurredAtAscIdAsc(Long rewardId);

    List<ReferralAuditEventEntity> findByDisputeIdOrderByOccurredAtAscIdAsc(Long disputeId);

    Page<ReferralAuditEventEntity> findByCompanyIdOrderByOccurredAtDescIdDesc(Long companyId, Pageable pageable);

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndActionCategory(Long companyId, ReferralAuditEventCategory actionCategory);

    long countByCompanyIdAndOutcome(Long companyId, ReferralAuditOutcome outcome);

    long countByActionCategory(ReferralAuditEventCategory actionCategory);

    long countByOutcome(ReferralAuditOutcome outcome);

    long countByOccurredAtBetween(java.time.LocalDateTime from, java.time.LocalDateTime to);

    long countByCompanyIdAndOccurredAtBetween(Long companyId, java.time.LocalDateTime from, java.time.LocalDateTime to);
}

