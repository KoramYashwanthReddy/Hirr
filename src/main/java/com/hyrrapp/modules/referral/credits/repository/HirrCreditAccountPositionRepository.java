package com.hyrrapp.modules.referral.credits.repository;

import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditWalletStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface HirrCreditAccountPositionRepository extends JpaRepository<HirrCreditAccountPositionEntity, Long> {

    Optional<HirrCreditAccountPositionEntity> findByAccountReference(String accountReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM HirrCreditAccountPositionEntity p WHERE p.accountReference = :accountReference")
    Optional<HirrCreditAccountPositionEntity> findWithLockByAccountReference(@Param("accountReference") String accountReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM HirrCreditAccountPositionEntity p WHERE p.id = :id")
    Optional<HirrCreditAccountPositionEntity> findWithLockById(@Param("id") Long id);

    Optional<HirrCreditAccountPositionEntity> findByAccountTypeAndOwnerUserId(
            HirrCreditAccountType accountType,
            Long ownerUserId
    );

    Optional<HirrCreditAccountPositionEntity> findByAccountTypeAndCompanyId(
            HirrCreditAccountType accountType,
            Long companyId
    );

    Optional<HirrCreditAccountPositionEntity> findByAccountTypeAndPlatformWalletCode(
            HirrCreditAccountType accountType,
            String platformWalletCode
    );

    boolean existsByAccountTypeAndOwnerUserId(HirrCreditAccountType accountType, Long ownerUserId);

    boolean existsByAccountTypeAndCompanyId(HirrCreditAccountType accountType, Long companyId);

    List<HirrCreditAccountPositionEntity> findByAccountTypeOrderByCreatedAtDesc(HirrCreditAccountType accountType);

    List<HirrCreditAccountPositionEntity> findByWalletStatusOrderByCreatedAtDesc(HirrCreditWalletStatus walletStatus);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM HirrCreditAccountPositionEntity p WHERE p.accountType = :accountType AND p.ownerUserId = :ownerUserId")
    Optional<HirrCreditAccountPositionEntity> findWithLockByAccountTypeAndOwnerUserId(
            @Param("accountType") HirrCreditAccountType accountType,
            @Param("ownerUserId") Long ownerUserId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM HirrCreditAccountPositionEntity p WHERE p.accountType = :accountType AND p.companyId = :companyId")
    Optional<HirrCreditAccountPositionEntity> findWithLockByAccountTypeAndCompanyId(
            @Param("accountType") HirrCreditAccountType accountType,
            @Param("companyId") Long companyId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM HirrCreditAccountPositionEntity p WHERE p.accountType = :accountType AND p.platformWalletCode = :platformWalletCode")
    Optional<HirrCreditAccountPositionEntity> findWithLockByAccountTypeAndPlatformWalletCode(
            @Param("accountType") HirrCreditAccountType accountType,
            @Param("platformWalletCode") String platformWalletCode
    );

    @Query("SELECT COALESCE(SUM(p.availableCredits), 0) FROM HirrCreditAccountPositionEntity p WHERE p.walletStatus = 'ACTIVE'")
    java.math.BigDecimal sumTotalAvailableCredits();

    @Query("SELECT COALESCE(SUM(p.reservedCredits), 0) FROM HirrCreditAccountPositionEntity p WHERE p.walletStatus = 'ACTIVE'")
    java.math.BigDecimal sumTotalReservedCredits();

    @Query("SELECT COALESCE(SUM(p.pendingCredits), 0) FROM HirrCreditAccountPositionEntity p WHERE p.walletStatus = 'ACTIVE'")
    java.math.BigDecimal sumTotalPendingCredits();

    @Query("SELECT COALESCE(SUM(p.availableCredits), 0) FROM HirrCreditAccountPositionEntity p WHERE p.companyId = :companyId AND p.walletStatus = 'ACTIVE'")
    java.math.BigDecimal sumAvailableCreditsByCompanyId(@Param("companyId") Long companyId);

    @Query("SELECT COALESCE(SUM(p.reservedCredits), 0) FROM HirrCreditAccountPositionEntity p WHERE p.companyId = :companyId AND p.walletStatus = 'ACTIVE'")
    java.math.BigDecimal sumReservedCreditsByCompanyId(@Param("companyId") Long companyId);

    @Query("SELECT COALESCE(SUM(p.pendingCredits), 0) FROM HirrCreditAccountPositionEntity p WHERE p.companyId = :companyId AND p.walletStatus = 'ACTIVE'")
    java.math.BigDecimal sumPendingCreditsByCompanyId(@Param("companyId") Long companyId);

    @Query("SELECT COALESCE(SUM(p.expiredCredits), 0) FROM HirrCreditAccountPositionEntity p WHERE p.walletStatus = 'ACTIVE'")
    java.math.BigDecimal sumTotalExpiredCredits();

    @Query("SELECT COALESCE(SUM(p.reversedCredits), 0) FROM HirrCreditAccountPositionEntity p WHERE p.walletStatus = 'ACTIVE'")
    java.math.BigDecimal sumTotalReversedCredits();

    @Query("SELECT COALESCE(SUM(p.expiredCredits), 0) FROM HirrCreditAccountPositionEntity p WHERE p.companyId = :companyId AND p.walletStatus = 'ACTIVE'")
    java.math.BigDecimal sumExpiredCreditsByCompanyId(@Param("companyId") Long companyId);

    @Query("SELECT COALESCE(SUM(p.reversedCredits), 0) FROM HirrCreditAccountPositionEntity p WHERE p.companyId = :companyId AND p.walletStatus = 'ACTIVE'")
    java.math.BigDecimal sumReversedCreditsByCompanyId(@Param("companyId") Long companyId);

    long countByWalletStatus(HirrCreditWalletStatus walletStatus);

    long countByCompanyIdAndWalletStatus(Long companyId, HirrCreditWalletStatus walletStatus);

    List<HirrCreditAccountPositionEntity> findByCompanyId(Long companyId);
}
