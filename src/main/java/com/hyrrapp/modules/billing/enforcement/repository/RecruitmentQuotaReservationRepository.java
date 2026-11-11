package com.hyrrapp.modules.billing.enforcement.repository;

import com.hyrrapp.modules.billing.enforcement.entity.RecruitmentQuotaReservationEntity;
import com.hyrrapp.modules.billing.enforcement.entity.RecruitmentReservationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface RecruitmentQuotaReservationRepository extends JpaRepository<RecruitmentQuotaReservationEntity, Long> {

    Optional<RecruitmentQuotaReservationEntity> findByReservationId(String reservationId);

    Optional<RecruitmentQuotaReservationEntity> findByCompanyIdAndIdempotencyKey(Long companyId, String idempotencyKey);

    Optional<RecruitmentQuotaReservationEntity> findByReservationIdAndCompanyId(String reservationId, Long companyId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RecruitmentQuotaReservationEntity r WHERE r.reservationId = :reservationId AND r.companyId = :companyId")
    Optional<RecruitmentQuotaReservationEntity> findByReservationIdAndCompanyIdForUpdate(
            @Param("reservationId") String reservationId, @Param("companyId") Long companyId);

    List<RecruitmentQuotaReservationEntity> findByStatusAndExpiresAtBefore(RecruitmentReservationStatus status, Instant cutoff);

    List<RecruitmentQuotaReservationEntity> findByCompanyIdAndStatus(Long companyId, RecruitmentReservationStatus status);

    List<RecruitmentQuotaReservationEntity> findByCompanyIdAndFeatureKeyAndStatus(Long companyId, String featureKey, RecruitmentReservationStatus status);
}

