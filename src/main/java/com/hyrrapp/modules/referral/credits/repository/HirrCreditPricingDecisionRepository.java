package com.hyrrapp.modules.referral.credits.repository;

import com.hyrrapp.modules.referral.credits.entity.HirrCreditPricingDecisionEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface HirrCreditPricingDecisionRepository extends JpaRepository<HirrCreditPricingDecisionEntity, Long> {

    Optional<HirrCreditPricingDecisionEntity> findByDecisionReference(String decisionReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM HirrCreditPricingDecisionEntity d WHERE d.decisionReference = :decisionReference")
    Optional<HirrCreditPricingDecisionEntity> findWithLockByDecisionReference(@Param("decisionReference") String decisionReference);

    Optional<HirrCreditPricingDecisionEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<HirrCreditPricingDecisionEntity> findByBoundReservationReference(String boundReservationReference);

    List<HirrCreditPricingDecisionEntity> findByPolicyCodeOrderByEvaluatedAtDesc(String policyCode);
}

