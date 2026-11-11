package com.hyrrapp.modules.referral.dispute.repository;

import com.hyrrapp.modules.referral.dispute.entity.ReferralCreditAdjustmentEntity;
import com.hyrrapp.modules.referral.dispute.enums.CreditAdjustmentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralCreditAdjustmentRepository extends JpaRepository<ReferralCreditAdjustmentEntity, Long> {

    Optional<ReferralCreditAdjustmentEntity> findByAdjustmentReference(String adjustmentReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM ReferralCreditAdjustmentEntity a WHERE a.adjustmentReference = :ref")
    Optional<ReferralCreditAdjustmentEntity> findWithLockByAdjustmentReference(@Param("ref") String adjustmentReference);

    Optional<ReferralCreditAdjustmentEntity> findByIdempotencyKey(String idempotencyKey);

    List<ReferralCreditAdjustmentEntity> findByDisputeId(Long disputeId);

    Page<ReferralCreditAdjustmentEntity> findByStatus(CreditAdjustmentStatus status, Pageable pageable);

    @Query("SELECT COALESCE(SUM(a.creditDelta), 0) FROM ReferralCreditAdjustmentEntity a WHERE a.status = 'EXECUTED'")
    BigDecimal sumTotalExecutedAdjustments();
}

