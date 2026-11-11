package com.hyrrapp.modules.referral.credits.repository;

import com.hyrrapp.modules.referral.credits.entity.HirrCreditSubscriptionRedemptionEntity;
import com.hyrrapp.modules.referral.credits.enums.SubscriptionRedemptionStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface HirrCreditSubscriptionRedemptionRepository extends JpaRepository<HirrCreditSubscriptionRedemptionEntity, Long> {

    Optional<HirrCreditSubscriptionRedemptionEntity> findByRedemptionReference(String redemptionReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM HirrCreditSubscriptionRedemptionEntity r WHERE r.redemptionReference = :redemptionReference")
    Optional<HirrCreditSubscriptionRedemptionEntity> findWithLockByRedemptionReference(
            @Param("redemptionReference") String redemptionReference
    );

    Optional<HirrCreditSubscriptionRedemptionEntity> findByIdempotencyKey(String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM HirrCreditSubscriptionRedemptionEntity r WHERE r.idempotencyKey = :idempotencyKey")
    Optional<HirrCreditSubscriptionRedemptionEntity> findWithLockByIdempotencyKey(
            @Param("idempotencyKey") String idempotencyKey
    );

    List<HirrCreditSubscriptionRedemptionEntity> findByOwnerUserIdOrderByCreatedAtDesc(Long ownerUserId);

    List<HirrCreditSubscriptionRedemptionEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    List<HirrCreditSubscriptionRedemptionEntity> findByRedemptionStatusInOrderByCreatedAtAsc(
            List<SubscriptionRedemptionStatus> statuses
    );
}

