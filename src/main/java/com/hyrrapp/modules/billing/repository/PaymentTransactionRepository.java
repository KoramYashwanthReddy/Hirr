package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import com.hyrrapp.modules.billing.entity.PaymentTransactionEntity;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.TransactionStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentTransactionRepository extends JpaRepository<PaymentTransactionEntity, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM PaymentTransactionEntity t WHERE t.id = :id")
    Optional<PaymentTransactionEntity> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM PaymentTransactionEntity t WHERE t.providerPaymentId = :providerPaymentId")
    Optional<PaymentTransactionEntity> findByProviderPaymentIdForUpdate(@Param("providerPaymentId") String providerPaymentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM PaymentTransactionEntity t WHERE t.providerOrderId = :providerOrderId")
    Optional<PaymentTransactionEntity> findByProviderOrderIdForUpdate(@Param("providerOrderId") String providerOrderId);

    Optional<PaymentTransactionEntity> findByTransactionNo(String transactionNo);
    Optional<PaymentTransactionEntity> findByProviderOrderId(String providerOrderId);
    Optional<PaymentTransactionEntity> findByProviderPaymentId(String providerPaymentId);
    List<PaymentTransactionEntity> findByProviderPaymentIdOrderByCreatedAtDesc(String providerPaymentId);
    Optional<PaymentTransactionEntity> findByProviderAndProviderOrderId(PaymentProviderType provider, String providerOrderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM PaymentTransactionEntity t WHERE t.provider = :provider AND t.providerOrderId = :providerOrderId")
    Optional<PaymentTransactionEntity> findByProviderAndProviderOrderIdForUpdate(
            @Param("provider") PaymentProviderType provider, @Param("providerOrderId") String providerOrderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM PaymentTransactionEntity t WHERE t.provider = :provider AND t.providerPaymentId = :providerPaymentId")
    Optional<PaymentTransactionEntity> findByProviderAndProviderPaymentIdForUpdate(
            @Param("provider") PaymentProviderType provider, @Param("providerPaymentId") String providerPaymentId);

    @Query("SELECT t.providerPaymentId FROM PaymentTransactionEntity t WHERE t.providerPaymentId IS NOT NULL GROUP BY t.providerPaymentId HAVING COUNT(t) > 1")
    List<String> findDuplicateProviderPaymentIds();

    @Query("SELECT t.idempotencyKey FROM PaymentTransactionEntity t WHERE t.idempotencyKey IS NOT NULL GROUP BY t.idempotencyKey HAVING COUNT(t) > 1")
    List<String> findDuplicateIdempotencyKeys();
    List<PaymentTransactionEntity> findByBillingAccountId(Long billingAccountId);
    List<PaymentTransactionEntity> findByBillingAccountIdOrderByCreatedAtDesc(Long billingAccountId);
    Optional<PaymentTransactionEntity> findByIdempotencyKeyAndBillingAccountId(String idempotencyKey, Long billingAccountId);
    List<PaymentTransactionEntity> findBySubscriptionId(Long subscriptionId);
    List<PaymentTransactionEntity> findByCustomerIdAndCustomerType(Long customerId, PlanAudience customerType);
    List<PaymentTransactionEntity> findByStatus(TransactionStatus status);
    List<PaymentTransactionEntity> findTop10ByOrderByCreatedAtDesc();
    long countByStatus(TransactionStatus status);

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM PaymentTransactionEntity t WHERE t.status = 'SUCCEEDED'")
    BigDecimal calculateTotalRevenue();

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM PaymentTransactionEntity t WHERE t.status = 'SUCCEEDED'")
    BigDecimal calculateTotalGrossRevenue();

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM PaymentTransactionEntity t WHERE t.status = 'SUCCEEDED' AND t.createdAt BETWEEN :startDate AND :endDate")
    BigDecimal calculateGrossRevenueBetween(@Param("startDate") java.time.LocalDateTime startDate, @Param("endDate") java.time.LocalDateTime endDate);

    @Query("SELECT COUNT(t) FROM PaymentTransactionEntity t WHERE t.status = 'SUCCEEDED' AND t.createdAt BETWEEN :startDate AND :endDate")
    long countSuccessfulPaymentsBetween(@Param("startDate") java.time.LocalDateTime startDate, @Param("endDate") java.time.LocalDateTime endDate);

    @Query("SELECT COUNT(t) FROM PaymentTransactionEntity t WHERE t.status = 'FAILED' AND t.createdAt BETWEEN :startDate AND :endDate")
    long countFailedPaymentsBetween(@Param("startDate") java.time.LocalDateTime startDate, @Param("endDate") java.time.LocalDateTime endDate);

    @Query("SELECT COUNT(t) FROM PaymentTransactionEntity t WHERE t.status = 'PENDING' AND t.createdAt BETWEEN :startDate AND :endDate")
    long countPendingPaymentsBetween(@Param("startDate") java.time.LocalDateTime startDate, @Param("endDate") java.time.LocalDateTime endDate);

    @Query("SELECT t.provider, COUNT(t), COALESCE(SUM(t.amount), 0) FROM PaymentTransactionEntity t WHERE t.status = 'SUCCEEDED' AND t.createdAt BETWEEN :startDate AND :endDate GROUP BY t.provider")
    List<Object[]> getProviderRevenueBetween(@Param("startDate") java.time.LocalDateTime startDate, @Param("endDate") java.time.LocalDateTime endDate);

    @Query("SELECT t.planId, COUNT(t), COALESCE(SUM(t.amount), 0) FROM PaymentTransactionEntity t WHERE t.status = 'SUCCEEDED' AND t.createdAt BETWEEN :startDate AND :endDate GROUP BY t.planId")
    List<Object[]> getPlanRevenueBetween(@Param("startDate") java.time.LocalDateTime startDate, @Param("endDate") java.time.LocalDateTime endDate);

    @Query("SELECT t.customerType, COUNT(t), COALESCE(SUM(t.amount), 0) FROM PaymentTransactionEntity t WHERE t.status = 'SUCCEEDED' AND t.createdAt BETWEEN :startDate AND :endDate GROUP BY t.customerType")
    List<Object[]> getCustomerTypeRevenueBetween(@Param("startDate") java.time.LocalDateTime startDate, @Param("endDate") java.time.LocalDateTime endDate);

    List<PaymentTransactionEntity> findByCreatedAtBetweenOrderByCreatedAtAsc(java.time.LocalDateTime startDate, java.time.LocalDateTime endDate);

    @Query("SELECT t FROM PaymentTransactionEntity t WHERE " +
           "(:status IS NULL OR t.status = :status) AND " +
           "(:customerType IS NULL OR t.customerType = :customerType) AND " +
           "(:provider IS NULL OR t.provider = :provider) AND " +
           "(:search IS NULL OR " +
           " LOWER(t.transactionNo) LIKE :search OR " +
           " LOWER(COALESCE(t.providerPaymentId, '')) LIKE :search OR " +
           " LOWER(COALESCE(t.providerOrderId, '')) LIKE :search) " +
           "ORDER BY t.createdAt DESC")
    List<PaymentTransactionEntity> filterTransactions(
            @Param("status") TransactionStatus status,
            @Param("customerType") PlanAudience customerType,
            @Param("provider") PaymentProviderType provider,
            @Param("search") String search);

    List<PaymentTransactionEntity> findByTransactionType(com.hyrrapp.modules.billing.entity.TransactionType transactionType);
    List<PaymentTransactionEntity> findByTransactionTypeAndCreatedAtBetween(com.hyrrapp.modules.billing.entity.TransactionType transactionType, java.time.LocalDateTime startDate, java.time.LocalDateTime endDate);

    @Query("SELECT t FROM PaymentTransactionEntity t WHERE " +
           "(:status IS NULL OR t.status = :status) AND " +
           "(:customerId IS NULL OR t.customerId = :customerId) AND " +
           "(:subscriptionId IS NULL OR t.subscriptionId = :subscriptionId) AND " +
           "(:search IS NULL OR " +
           " LOWER(t.transactionNo) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           " LOWER(COALESCE(t.customerEmail, '')) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           " LOWER(COALESCE(t.providerPaymentId, '')) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           " LOWER(COALESCE(t.providerOrderId, '')) LIKE LOWER(CONCAT('%', :search, '%')))")
    org.springframework.data.domain.Page<PaymentTransactionEntity> searchSupportTransactions(
            @Param("status") TransactionStatus status,
            @Param("customerId") Long customerId,
            @Param("subscriptionId") Long subscriptionId,
            @Param("search") String search,
            org.springframework.data.domain.Pageable pageable);
}

