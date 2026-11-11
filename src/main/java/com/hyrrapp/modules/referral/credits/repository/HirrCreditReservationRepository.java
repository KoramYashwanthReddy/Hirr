package com.hyrrapp.modules.referral.credits.repository;

import com.hyrrapp.modules.referral.credits.entity.HirrCreditReservationEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditReservationState;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface HirrCreditReservationRepository extends
        JpaRepository<HirrCreditReservationEntity, Long>,
        JpaSpecificationExecutor<HirrCreditReservationEntity> {

    Optional<HirrCreditReservationEntity> findByReservationReference(String reservationReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM HirrCreditReservationEntity r WHERE r.reservationReference = :reservationReference")
    Optional<HirrCreditReservationEntity> findWithLockByReservationReference(
            @Param("reservationReference") String reservationReference
    );

    Optional<HirrCreditReservationEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<HirrCreditReservationEntity> findByConsumptionTxReference(String consumptionTxReference);

    Optional<HirrCreditReservationEntity> findFirstByAccountPositionIdAndBusinessOperationTypeAndBusinessOperationReferenceAndReservationStateOrderByCreatedAtDesc(
            Long accountPositionId,
            String businessOperationType,
            String businessOperationReference,
            CreditReservationState reservationState
    );

    Page<HirrCreditReservationEntity> findByAccountPositionIdOrderByCreatedAtDesc(
            Long accountPositionId,
            Pageable pageable
    );

    Page<HirrCreditReservationEntity> findByCompanyIdOrderByCreatedAtDesc(
            Long companyId,
            Pageable pageable
    );

    Page<HirrCreditReservationEntity> findByOwnerUserIdOrderByCreatedAtDesc(
            Long ownerUserId,
            Pageable pageable
    );

    @Query("SELECT r FROM HirrCreditReservationEntity r WHERE r.reservationState = com.hyrrapp.modules.referral.credits.enums.CreditReservationState.RESERVED AND r.expiresAt IS NOT NULL AND r.expiresAt <= :now ORDER BY r.expiresAt ASC")
    List<HirrCreditReservationEntity> findActiveReservationsPastExpiry(
            @Param("now") LocalDateTime now,
            Pageable pageable
    );

    long countByReservationState(CreditReservationState reservationState);

    long countByCompanyIdAndReservationState(Long companyId, CreditReservationState reservationState);
}

