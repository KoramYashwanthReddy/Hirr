package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.BillingAccountStatus;
import com.hyrrapp.modules.billing.entity.BillingAccountType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BillingAccountRepository extends JpaRepository<BillingAccountEntity, Long> {

    Optional<BillingAccountEntity> findByAccountNumber(String accountNumber);

    Optional<BillingAccountEntity> findByBillingEmail(String billingEmail);

    @Query("SELECT b FROM BillingAccountEntity b WHERE b.billingEmail = :email")
    Optional<BillingAccountEntity> findByUserEmail(@Param("email") String email);

    Optional<BillingAccountEntity> findByUserId(Long userId);

    Optional<BillingAccountEntity> findByCompanyId(Long companyId);

    Optional<BillingAccountEntity> findByUserIdAndAccountType(Long userId, BillingAccountType accountType);

    Optional<BillingAccountEntity> findByCompanyIdAndAccountType(Long companyId, BillingAccountType accountType);

    boolean existsByUserIdAndAccountType(Long userId, BillingAccountType accountType);

    boolean existsByCompanyIdAndAccountType(Long companyId, BillingAccountType accountType);

    List<BillingAccountEntity> findByAccountType(BillingAccountType accountType);

    List<BillingAccountEntity> findByStatus(BillingAccountStatus status);

    @Query("SELECT b FROM BillingAccountEntity b WHERE " +
            "(:accountType IS NULL OR b.accountType = :accountType) AND " +
            "(:status IS NULL OR b.status = :status) AND " +
            "(:search IS NULL OR " +
            " LOWER(b.accountNumber) LIKE :search OR " +
            " LOWER(b.billingName) LIKE :search OR " +
            " LOWER(b.billingEmail) LIKE :search) " +
            "ORDER BY b.createdAt DESC")
    List<BillingAccountEntity> filterAccounts(
            @Param("accountType") BillingAccountType accountType,
            @Param("status") BillingAccountStatus status,
            @Param("search") String search);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM BillingAccountEntity b WHERE b.id = :id")
    Optional<BillingAccountEntity> findByIdForUpdate(@Param("id") Long id);
}
