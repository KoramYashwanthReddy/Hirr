package com.hyrrapp.modules.referral.credits.repository;

import com.hyrrapp.modules.referral.credits.entity.HirrCreditReconciliationRunEntity;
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
public interface HirrCreditReconciliationRunRepository
        extends JpaRepository<HirrCreditReconciliationRunEntity, Long> {

    Optional<HirrCreditReconciliationRunEntity> findByRunReference(String runReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM HirrCreditReconciliationRunEntity r WHERE r.runReference = :runReference")
    Optional<HirrCreditReconciliationRunEntity> findWithLockByRunReference(@Param("runReference") String runReference);

    Optional<HirrCreditReconciliationRunEntity> findByIdempotencyKey(String idempotencyKey);

    Page<HirrCreditReconciliationRunEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<HirrCreditReconciliationRunEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId, Pageable pageable);

    List<HirrCreditReconciliationRunEntity> findTop10ByOrderByCreatedAtDesc();

    Optional<HirrCreditReconciliationRunEntity> findFirstByOrderByCreatedAtDesc();
}

