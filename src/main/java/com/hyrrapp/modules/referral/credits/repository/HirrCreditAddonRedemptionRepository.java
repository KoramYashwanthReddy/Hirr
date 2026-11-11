package com.hyrrapp.modules.referral.credits.repository;

import com.hyrrapp.modules.referral.credits.entity.HirrCreditAddonRedemptionEntity;
import com.hyrrapp.modules.referral.credits.enums.AddonRedemptionStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface HirrCreditAddonRedemptionRepository extends JpaRepository<HirrCreditAddonRedemptionEntity, Long> {

    Optional<HirrCreditAddonRedemptionEntity> findByRedemptionReference(String redemptionReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM HirrCreditAddonRedemptionEntity r WHERE r.redemptionReference = :redemptionReference")
    Optional<HirrCreditAddonRedemptionEntity> findWithLockByRedemptionReference(@Param("redemptionReference") String redemptionReference);

    Optional<HirrCreditAddonRedemptionEntity> findByIdempotencyKey(String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM HirrCreditAddonRedemptionEntity r WHERE r.idempotencyKey = :idempotencyKey")
    Optional<HirrCreditAddonRedemptionEntity> findWithLockByIdempotencyKey(@Param("idempotencyKey") String idempotencyKey);

    List<HirrCreditAddonRedemptionEntity> findByOwnerUserIdOrderByCreatedAtDesc(Long ownerUserId);

    List<HirrCreditAddonRedemptionEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    List<HirrCreditAddonRedemptionEntity> findByAccountPositionIdAndRedemptionStatusOrderByCreatedAtDesc(
            Long accountPositionId,
            AddonRedemptionStatus redemptionStatus
    );
}

