package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import com.hyrrapp.modules.billing.entity.PaymentTransactionEntity;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.TransactionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentTransactionRepository extends JpaRepository<PaymentTransactionEntity, Long> {
    Optional<PaymentTransactionEntity> findByTransactionNo(String transactionNo);
    Optional<PaymentTransactionEntity> findByProviderOrderId(String providerOrderId);
    Optional<PaymentTransactionEntity> findByProviderPaymentId(String providerPaymentId);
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
           "(:search IS NULL OR :search = '' OR " +
           " LOWER(t.transactionNo) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           " LOWER(COALESCE(t.providerPaymentId, '')) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           " LOWER(COALESCE(t.providerOrderId, '')) LIKE LOWER(CONCAT('%', :search, '%'))) " +
           "ORDER BY t.createdAt DESC")
    List<PaymentTransactionEntity> filterTransactions(
            @Param("status") TransactionStatus status,
            @Param("customerType") PlanAudience customerType,
            @Param("provider") PaymentProviderType provider,
            @Param("search") String search);
}

