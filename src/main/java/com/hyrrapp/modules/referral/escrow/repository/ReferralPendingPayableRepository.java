package com.hyrrapp.modules.referral.escrow.repository;

import com.hyrrapp.modules.referral.escrow.entity.ReferralPendingPayableEntity;
import com.hyrrapp.modules.referral.escrow.enums.PendingPayableStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ReferralPendingPayableRepository extends JpaRepository<ReferralPendingPayableEntity, Long> {

    Optional<ReferralPendingPayableEntity> findByAllocationId(Long allocationId);

    Optional<ReferralPendingPayableEntity> findByReferralSubmissionId(Long referralSubmissionId);

    Optional<ReferralPendingPayableEntity> findByPayableReference(String payableReference);

    Optional<ReferralPendingPayableEntity> findByIdAndCompanyId(Long id, Long companyId);

    Optional<ReferralPendingPayableEntity> findByCompanyIdAndRewardObligationReference(Long companyId, String rewardObligationReference);

    Page<ReferralPendingPayableEntity> findByCompanyId(Long companyId, Pageable pageable);

    java.util.List<ReferralPendingPayableEntity> findByCompanyId(Long companyId);

    Page<ReferralPendingPayableEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId, Pageable pageable);

    Page<ReferralPendingPayableEntity> findByCompanyIdAndStatus(Long companyId, PendingPayableStatus status, Pageable pageable);

    Page<ReferralPendingPayableEntity> findByCompanyIdAndBeneficiaryUserId(Long companyId, Long beneficiaryUserId, Pageable pageable);

    Page<ReferralPendingPayableEntity> findByStatusAndMaturationDueDateLessThanEqual(
            PendingPayableStatus status, java.time.LocalDateTime dueDateTime, Pageable pageable);

    Page<ReferralPendingPayableEntity> findByCompanyIdAndStatusAndMaturationDueDateLessThanEqual(
            Long companyId, PendingPayableStatus status, java.time.LocalDateTime dueDateTime, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM ReferralPendingPayableEntity p WHERE p.id = :id")
    Optional<ReferralPendingPayableEntity> findWithLockById(@Param("id") Long id);
}

