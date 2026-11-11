package com.hyrrapp.modules.referral.credits.repository;

import com.hyrrapp.modules.referral.credits.entity.HirrCreditRecruitmentFeatureRedemptionEntity;
import com.hyrrapp.modules.referral.credits.enums.RecruitmentFeatureRedemptionStatus;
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
public interface HirrCreditRecruitmentFeatureRedemptionRepository
        extends JpaRepository<HirrCreditRecruitmentFeatureRedemptionEntity, Long> {

    Optional<HirrCreditRecruitmentFeatureRedemptionEntity> findByRedemptionReference(String redemptionReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM HirrCreditRecruitmentFeatureRedemptionEntity r WHERE r.redemptionReference = :redemptionReference")
    Optional<HirrCreditRecruitmentFeatureRedemptionEntity> findWithLockByRedemptionReference(
            @Param("redemptionReference") String redemptionReference
    );

    Optional<HirrCreditRecruitmentFeatureRedemptionEntity> findByIdempotencyKey(String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM HirrCreditRecruitmentFeatureRedemptionEntity r WHERE r.idempotencyKey = :idempotencyKey")
    Optional<HirrCreditRecruitmentFeatureRedemptionEntity> findWithLockByIdempotencyKey(
            @Param("idempotencyKey") String idempotencyKey
    );

    List<HirrCreditRecruitmentFeatureRedemptionEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    Page<HirrCreditRecruitmentFeatureRedemptionEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId, Pageable pageable);

    List<HirrCreditRecruitmentFeatureRedemptionEntity> findByCompanyIdAndTargetJobIdOrderByCreatedAtDesc(
            Long companyId, Long targetJobId
    );

    List<HirrCreditRecruitmentFeatureRedemptionEntity> findByCompanyIdAndTargetCampaignIdOrderByCreatedAtDesc(
            Long companyId, Long targetCampaignId
    );

    List<HirrCreditRecruitmentFeatureRedemptionEntity> findByOwnerUserIdOrderByCreatedAtDesc(Long ownerUserId);

    List<HirrCreditRecruitmentFeatureRedemptionEntity> findByReconciliationRequiredTrueOrderByUpdatedAtAsc();

    long countByCompanyIdAndRedemptionStatus(Long companyId, RecruitmentFeatureRedemptionStatus status);
}

