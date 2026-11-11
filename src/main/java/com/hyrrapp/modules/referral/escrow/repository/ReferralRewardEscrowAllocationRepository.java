package com.hyrrapp.modules.referral.escrow.repository;

import com.hyrrapp.modules.referral.escrow.entity.ReferralRewardEscrowAllocationEntity;
import com.hyrrapp.modules.referral.escrow.enums.EscrowAllocationStatus;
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
public interface ReferralRewardEscrowAllocationRepository extends JpaRepository<ReferralRewardEscrowAllocationEntity, Long> {

    Optional<ReferralRewardEscrowAllocationEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<ReferralRewardEscrowAllocationEntity> findByCompanyIdAndRewardObligationReference(Long companyId, String rewardObligationReference);

    Optional<ReferralRewardEscrowAllocationEntity> findByAllocationReference(String allocationReference);

    Optional<ReferralRewardEscrowAllocationEntity> findByIdAndCompanyId(Long id, Long companyId);

    Optional<ReferralRewardEscrowAllocationEntity> findByReferralSubmissionId(Long referralSubmissionId);

    Page<ReferralRewardEscrowAllocationEntity> findByCompanyId(Long companyId, Pageable pageable);

    java.util.List<ReferralRewardEscrowAllocationEntity> findByCompanyId(Long companyId);

    Page<ReferralRewardEscrowAllocationEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId, Pageable pageable);

    Page<ReferralRewardEscrowAllocationEntity> findByCompanyIdAndStatus(Long companyId, EscrowAllocationStatus status, Pageable pageable);

    Page<ReferralRewardEscrowAllocationEntity> findByCompanyIdAndBeneficiaryUserId(Long companyId, Long beneficiaryUserId, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM ReferralRewardEscrowAllocationEntity e WHERE e.id = :id")
    Optional<ReferralRewardEscrowAllocationEntity> findWithLockById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM ReferralRewardEscrowAllocationEntity e WHERE e.companyId = :companyId AND e.rewardObligationReference = :ref")
    Optional<ReferralRewardEscrowAllocationEntity> findWithLockByCompanyIdAndRewardObligationReference(
            @Param("companyId") Long companyId,
            @Param("ref") String ref
    );
}

