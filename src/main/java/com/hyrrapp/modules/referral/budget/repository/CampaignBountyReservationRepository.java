package com.hyrrapp.modules.referral.budget.repository;

import com.hyrrapp.modules.referral.budget.entity.CampaignBountyReservationEntity;
import com.hyrrapp.modules.referral.budget.enums.BountyReservationStatus;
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
public interface CampaignBountyReservationRepository extends JpaRepository<CampaignBountyReservationEntity, Long> {

    Optional<CampaignBountyReservationEntity> findByReservationReference(String reservationReference);

    Optional<CampaignBountyReservationEntity> findByCompanyIdAndRewardObligationReference(Long companyId, String rewardObligationReference);

    Optional<CampaignBountyReservationEntity> findByIdempotencyKey(String idempotencyKey);

    Page<CampaignBountyReservationEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId, Pageable pageable);

    java.util.List<CampaignBountyReservationEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId);

    java.util.List<CampaignBountyReservationEntity> findByCompanyId(Long companyId);

    Page<CampaignBountyReservationEntity> findByCompanyIdAndCampaignIdAndStatus(Long companyId, Long campaignId, BountyReservationStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM CampaignBountyReservationEntity r WHERE r.reservationReference = :reservationReference")
    Optional<CampaignBountyReservationEntity> findWithLockByReservationReference(@Param("reservationReference") String reservationReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM CampaignBountyReservationEntity r WHERE r.id = :id")
    Optional<CampaignBountyReservationEntity> findWithLockById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM CampaignBountyReservationEntity r WHERE r.companyId = :companyId AND r.rewardObligationReference = :rewardObligationReference")
    Optional<CampaignBountyReservationEntity> findWithLockByCompanyIdAndRewardObligationReference(
            @Param("companyId") Long companyId,
            @Param("rewardObligationReference") String rewardObligationReference);

    java.util.List<CampaignBountyReservationEntity> findByStatusAndHoldExpiresAtBefore(
            BountyReservationStatus status,
            java.time.LocalDateTime expiryThreshold);

    java.util.List<CampaignBountyReservationEntity> findByCompanyIdAndStatusAndHoldExpiresAtBefore(
            Long companyId,
            BountyReservationStatus status,
            java.time.LocalDateTime expiryThreshold);

    @Query("SELECT r FROM CampaignBountyReservationEntity r WHERE r.companyId = :companyId AND r.status IN ('RESERVED', 'PARTIALLY_CONSUMED') AND r.holdExpiresAt < :now")
    java.util.List<CampaignBountyReservationEntity> findExpiredActiveReservations(@Param("companyId") Long companyId, @Param("now") java.time.LocalDateTime now);

    @Query("SELECT COALESCE(SUM(r.remainingReservedAmount), 0) FROM CampaignBountyReservationEntity r WHERE r.companyId = :companyId AND r.currency = :currency AND r.status IN ('RESERVED', 'PARTIALLY_CONSUMED')")
    java.math.BigDecimal sumActiveReservedAmountByCompanyId(@Param("companyId") Long companyId, @Param("currency") String currency);

    @Query("SELECT COALESCE(SUM(r.remainingReservedAmount), 0) FROM CampaignBountyReservationEntity r WHERE r.companyId = :companyId AND r.status IN ('RESERVED', 'PARTIALLY_CONSUMED')")
    java.math.BigDecimal sumActiveReservedAmountByCompanyId(@Param("companyId") Long companyId);

    @Query("SELECT COALESCE(SUM(r.remainingReservedAmount), 0) FROM CampaignBountyReservationEntity r WHERE r.campaignId = :campaignId AND r.status IN ('RESERVED', 'PARTIALLY_CONSUMED')")
    java.math.BigDecimal sumActiveReservedAmountByCampaignId(@Param("campaignId") Long campaignId);
}

