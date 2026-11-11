package com.hyrrapp.modules.referral.credits.repository;

import com.hyrrapp.modules.referral.credits.entity.HirrCreditReconciliationFindingEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditReconciliationCategory;
import com.hyrrapp.modules.referral.credits.enums.CreditReconciliationFindingStatus;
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
public interface HirrCreditReconciliationFindingRepository
        extends JpaRepository<HirrCreditReconciliationFindingEntity, Long> {

    Optional<HirrCreditReconciliationFindingEntity> findByFindingReference(String findingReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT f FROM HirrCreditReconciliationFindingEntity f WHERE f.findingReference = :findingReference")
    Optional<HirrCreditReconciliationFindingEntity> findWithLockByFindingReference(
            @Param("findingReference") String findingReference
    );

    Optional<HirrCreditReconciliationFindingEntity> findByDiscrepancyKey(String discrepancyKey);

    List<HirrCreditReconciliationFindingEntity> findByRunReferenceOrderByCreatedAtAsc(String runReference);

    Page<HirrCreditReconciliationFindingEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<HirrCreditReconciliationFindingEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId, Pageable pageable);

    Page<HirrCreditReconciliationFindingEntity> findByResolutionStatusOrderByCreatedAtDesc(
            CreditReconciliationFindingStatus status,
            Pageable pageable
    );

    Page<HirrCreditReconciliationFindingEntity> findByCategoryAndResolutionStatusOrderByCreatedAtDesc(
            CreditReconciliationCategory category,
            CreditReconciliationFindingStatus status,
            Pageable pageable
    );

    List<HirrCreditReconciliationFindingEntity> findByWalletReference(String walletReference);

    long countByResolutionStatus(CreditReconciliationFindingStatus status);

    long countByCategory(CreditReconciliationCategory category);

    long countByCompanyIdAndResolutionStatus(Long companyId, CreditReconciliationFindingStatus status);

    @Query("SELECT COALESCE(SUM(ABS(f.creditDiscrepancyDelta)), 0) FROM HirrCreditReconciliationFindingEntity f WHERE f.resolutionStatus = :status")
    BigDecimal sumDiscrepancyDeltaByResolutionStatus(@Param("status") CreditReconciliationFindingStatus status);
}

