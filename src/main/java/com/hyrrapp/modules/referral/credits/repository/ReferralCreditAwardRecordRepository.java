package com.hyrrapp.modules.referral.credits.repository;

import com.hyrrapp.modules.referral.credits.entity.ReferralCreditAwardRecordEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditAwardIssuanceStatus;
import com.hyrrapp.modules.referral.credits.enums.CreditRewardApprovalStatus;
import com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralCreditAwardRecordRepository extends
        JpaRepository<ReferralCreditAwardRecordEntity, Long>,
        JpaSpecificationExecutor<ReferralCreditAwardRecordEntity> {

    Optional<ReferralCreditAwardRecordEntity> findByCreditAwardReference(String creditAwardReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM ReferralCreditAwardRecordEntity a WHERE a.creditAwardReference = :creditAwardReference")
    Optional<ReferralCreditAwardRecordEntity> findWithLockByCreditAwardReference(
            @Param("creditAwardReference") String creditAwardReference
    );

    Optional<ReferralCreditAwardRecordEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<ReferralCreditAwardRecordEntity> findByReferralSubmissionIdAndQualifyingMilestoneAndSourceEligibilityType(
            Long referralSubmissionId,
            RewardMilestone qualifyingMilestone,
            String sourceEligibilityType
    );

    boolean existsByReferralSubmissionIdAndQualifyingMilestoneAndSourceEligibilityType(
            Long referralSubmissionId,
            RewardMilestone qualifyingMilestone,
            String sourceEligibilityType
    );

    Optional<ReferralCreditAwardRecordEntity> findByLedgerTransactionReference(String ledgerTransactionReference);

    List<ReferralCreditAwardRecordEntity> findByAccountPositionIdAndLifecycleStateOrderByExpirationAtAsc(
            Long accountPositionId,
            CreditRewardLifecycleState lifecycleState
    );

    Optional<ReferralCreditAwardRecordEntity> findByMonetaryPayableId(Long monetaryPayableId);

    List<ReferralCreditAwardRecordEntity> findByReferralSubmissionIdOrderByCreatedAtDesc(Long referralSubmissionId);

    List<ReferralCreditAwardRecordEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    List<ReferralCreditAwardRecordEntity> findByCompanyIdAndCampaignIdOrderByCreatedAtDesc(Long companyId, Long campaignId);

    Page<ReferralCreditAwardRecordEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId, Pageable pageable);

    List<ReferralCreditAwardRecordEntity> findByReferrerUserIdOrderByCreatedAtDesc(Long referrerUserId);

    Page<ReferralCreditAwardRecordEntity> findByReferrerUserIdOrderByCreatedAtDesc(Long referrerUserId, Pageable pageable);

    List<ReferralCreditAwardRecordEntity> findByCompanyIdAndLifecycleStateOrderByCreatedAtDesc(
            Long companyId,
            CreditRewardLifecycleState lifecycleState
    );

    List<ReferralCreditAwardRecordEntity> findByCompanyIdAndApprovalStatusOrderByCreatedAtDesc(
            Long companyId,
            CreditRewardApprovalStatus approvalStatus
    );

    List<ReferralCreditAwardRecordEntity> findByCompanyIdAndIssuanceStatusOrderByCreatedAtDesc(
            Long companyId,
            CreditAwardIssuanceStatus issuanceStatus
    );

    @Query("SELECT a FROM ReferralCreditAwardRecordEntity a WHERE a.lifecycleState = com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState.PENDING AND a.retentionEndsAt <= :now AND a.fraudInvestigationOpen = false AND a.fraudConfirmed = false AND a.approvalStatus IN (com.hyrrapp.modules.referral.credits.enums.CreditRewardApprovalStatus.AUTO_APPROVED, com.hyrrapp.modules.referral.credits.enums.CreditRewardApprovalStatus.APPROVED) ORDER BY a.retentionEndsAt ASC")
    List<ReferralCreditAwardRecordEntity> findPendingAwardsEligibleForMaturation(
            @Param("now") java.time.LocalDateTime now,
            Pageable pageable
    );

    @Query("SELECT a FROM ReferralCreditAwardRecordEntity a WHERE a.companyId = :companyId AND a.lifecycleState = com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState.PENDING AND a.retentionEndsAt <= :now AND a.fraudInvestigationOpen = false AND a.fraudConfirmed = false AND a.approvalStatus IN (com.hyrrapp.modules.referral.credits.enums.CreditRewardApprovalStatus.AUTO_APPROVED, com.hyrrapp.modules.referral.credits.enums.CreditRewardApprovalStatus.APPROVED) ORDER BY a.retentionEndsAt ASC")
    List<ReferralCreditAwardRecordEntity> findPendingAwardsEligibleForMaturationByCompany(
            @Param("companyId") Long companyId,
            @Param("now") java.time.LocalDateTime now,
            Pageable pageable
    );

    @Query("SELECT a FROM ReferralCreditAwardRecordEntity a WHERE a.lifecycleState = com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState.AVAILABLE AND a.expirationAt IS NOT NULL AND a.expirationAt <= :now AND a.availableCreditQuantity > 0 ORDER BY a.expirationAt ASC")
    List<ReferralCreditAwardRecordEntity> findAvailableAwardsEligibleForExpiration(
            @Param("now") java.time.LocalDateTime now,
            Pageable pageable
    );

    @Query("SELECT a FROM ReferralCreditAwardRecordEntity a WHERE a.companyId = :companyId AND a.lifecycleState = com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState.AVAILABLE AND a.expirationAt IS NOT NULL AND a.expirationAt <= :now AND a.availableCreditQuantity > 0 ORDER BY a.expirationAt ASC")
    List<ReferralCreditAwardRecordEntity> findAvailableAwardsEligibleForExpirationByCompany(
            @Param("companyId") Long companyId,
            @Param("now") java.time.LocalDateTime now,
            Pageable pageable
    );

    long countByLifecycleState(CreditRewardLifecycleState lifecycleState);

    long countByCompanyIdAndLifecycleState(Long companyId, CreditRewardLifecycleState lifecycleState);

    Page<ReferralCreditAwardRecordEntity> findByLifecycleStateOrderByRetentionEndsAtAsc(
            CreditRewardLifecycleState lifecycleState,
            Pageable pageable
    );

    Page<ReferralCreditAwardRecordEntity> findByCompanyIdAndLifecycleStateOrderByRetentionEndsAtAsc(
            Long companyId,
            CreditRewardLifecycleState lifecycleState,
            Pageable pageable
    );

    Page<ReferralCreditAwardRecordEntity> findByReferrerUserIdAndLifecycleStateOrderByRetentionEndsAtAsc(
            Long referrerUserId,
            CreditRewardLifecycleState lifecycleState,
            Pageable pageable
    );

    Page<ReferralCreditAwardRecordEntity> findByLifecycleStateOrderByExpirationAtAsc(
            CreditRewardLifecycleState lifecycleState,
            Pageable pageable
    );

    Page<ReferralCreditAwardRecordEntity> findByCompanyIdAndLifecycleStateOrderByExpirationAtAsc(
            Long companyId,
            CreditRewardLifecycleState lifecycleState,
            Pageable pageable
    );

    Page<ReferralCreditAwardRecordEntity> findByReferrerUserIdAndLifecycleStateOrderByExpirationAtAsc(
            Long referrerUserId,
            CreditRewardLifecycleState lifecycleState,
            Pageable pageable
    );
}

