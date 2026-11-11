package com.hyrrapp.modules.referral.compensation.repository;

import com.hyrrapp.modules.referral.compensation.entity.ReferralRewardCompensationRecordEntity;
import com.hyrrapp.modules.referral.compensation.enums.TerminationCompensationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralRewardCompensationRecordRepository extends JpaRepository<ReferralRewardCompensationRecordEntity, Long> {

    Optional<ReferralRewardCompensationRecordEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<ReferralRewardCompensationRecordEntity> findByCompensationReference(String compensationReference);

    Optional<ReferralRewardCompensationRecordEntity> findByEarlyTerminationIdAndPayableId(Long earlyTerminationId, Long payableId);

    List<ReferralRewardCompensationRecordEntity> findByEarlyTerminationId(Long earlyTerminationId);

    Optional<ReferralRewardCompensationRecordEntity> findByPayableId(Long payableId);

    Optional<ReferralRewardCompensationRecordEntity> findByAllocationId(Long allocationId);

    Optional<ReferralRewardCompensationRecordEntity> findByOriginalJournalId(Long originalJournalId);

    Page<ReferralRewardCompensationRecordEntity> findByCompanyId(Long companyId, Pageable pageable);

    List<ReferralRewardCompensationRecordEntity> findByCompanyId(Long companyId);

    Page<ReferralRewardCompensationRecordEntity> findByCompanyIdAndStatus(
            Long companyId, TerminationCompensationStatus status, Pageable pageable);

    Page<ReferralRewardCompensationRecordEntity> findByCompanyIdAndCampaignId(
            Long companyId, Long campaignId, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM ReferralRewardCompensationRecordEntity r WHERE r.id = :id")
    Optional<ReferralRewardCompensationRecordEntity> findWithLockById(@Param("id") Long id);
}
