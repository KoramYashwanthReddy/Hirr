package com.hyrrapp.modules.referral.ledger.period.repository;

import com.hyrrapp.modules.referral.ledger.period.entity.ReferralFinancialPeriodEntity;
import com.hyrrapp.modules.referral.ledger.period.enums.FinancialPeriodStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralFinancialPeriodRepository extends JpaRepository<ReferralFinancialPeriodEntity, Long> {

    Optional<ReferralFinancialPeriodEntity> findByPeriodReference(String periodReference);

    Optional<ReferralFinancialPeriodEntity> findByIdempotencyKey(String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM ReferralFinancialPeriodEntity p WHERE p.id = :id")
    Optional<ReferralFinancialPeriodEntity> findWithLockById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM ReferralFinancialPeriodEntity p WHERE p.periodReference = :periodReference")
    Optional<ReferralFinancialPeriodEntity> findWithLockByPeriodReference(@Param("periodReference") String periodReference);

    @Query("SELECT p FROM ReferralFinancialPeriodEntity p WHERE " +
            "(:companyId IS NULL OR p.companyId = :companyId) AND " +
            "(:status IS NULL OR p.status = :status)")
    Page<ReferralFinancialPeriodEntity> searchPeriods(
            @Param("companyId") Long companyId,
            @Param("status") FinancialPeriodStatus status,
            Pageable pageable
    );

    @Query("SELECT COUNT(p) > 0 FROM ReferralFinancialPeriodEntity p WHERE " +
            "((:companyId IS NULL AND p.companyId IS NULL) OR p.companyId = :companyId) AND " +
            "p.currency = :currency AND " +
            "p.periodStart < :periodEnd AND p.periodEnd > :periodStart")
    boolean existsOverlappingPeriod(
            @Param("companyId") Long companyId,
            @Param("currency") String currency,
            @Param("periodStart") LocalDateTime periodStart,
            @Param("periodEnd") LocalDateTime periodEnd
    );

    @Query("SELECT COUNT(p) > 0 FROM ReferralFinancialPeriodEntity p WHERE " +
            "((:companyId IS NULL AND p.companyId IS NULL) OR p.companyId = :companyId) AND " +
            "p.currency = :currency AND " +
            "p.status IN :statuses AND " +
            "p.periodStart <= :timestamp AND p.periodEnd >= :timestamp")
    boolean existsPeriodInStatusCoveringTimestamp(
            @Param("companyId") Long companyId,
            @Param("currency") String currency,
            @Param("statuses") Collection<FinancialPeriodStatus> statuses,
            @Param("timestamp") LocalDateTime timestamp
    );

    List<ReferralFinancialPeriodEntity> findByCompanyId(Long companyId);
}

