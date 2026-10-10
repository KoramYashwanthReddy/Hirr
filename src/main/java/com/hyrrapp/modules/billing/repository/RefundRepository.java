package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.RefundEntity;
import com.hyrrapp.modules.billing.entity.RefundStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface RefundRepository extends JpaRepository<RefundEntity, Long> {
    Optional<RefundEntity> findByRefundNo(String refundNo);
    Optional<RefundEntity> findByProviderRefundId(String providerRefundId);
    List<RefundEntity> findByTransactionId(Long transactionId);
    List<RefundEntity> findTop20ByOrderByCreatedAtDesc();

    long countByStatus(RefundStatus status);

    @Query("SELECT COALESCE(SUM(r.amount), 0) FROM RefundEntity r WHERE r.status = 'SUCCEEDED'")
    BigDecimal calculateTotalRefundedAmount();

    @Query("SELECT COALESCE(SUM(r.amount), 0) FROM RefundEntity r WHERE r.transactionId = :txId AND r.status IN ('SUCCEEDED', 'PROCESSING', 'REQUESTED', 'PENDING_APPROVAL')")
    BigDecimal sumRefundsForTransaction(@Param("txId") Long txId);

    @Query("SELECT COALESCE(SUM(r.amount), 0) FROM RefundEntity r WHERE r.status IN ('SUCCEEDED', 'COMPLETED') AND r.createdAt BETWEEN :startDate AND :endDate")
    BigDecimal calculateRefundedAmountBetween(@Param("startDate") java.time.LocalDateTime startDate, @Param("endDate") java.time.LocalDateTime endDate);

    @Query("SELECT COUNT(r) FROM RefundEntity r WHERE r.status IN ('SUCCEEDED', 'COMPLETED') AND r.createdAt BETWEEN :startDate AND :endDate")
    long countSuccessfulRefundsBetween(@Param("startDate") java.time.LocalDateTime startDate, @Param("endDate") java.time.LocalDateTime endDate);

    @Query("SELECT COUNT(r) FROM RefundEntity r WHERE r.status IN ('PENDING_APPROVAL', 'REQUESTED', 'PROCESSING') AND r.createdAt BETWEEN :startDate AND :endDate")
    long countPendingRefundsBetween(@Param("startDate") java.time.LocalDateTime startDate, @Param("endDate") java.time.LocalDateTime endDate);

    @Query("SELECT COUNT(r) FROM RefundEntity r WHERE r.status = 'FAILED' AND r.createdAt BETWEEN :startDate AND :endDate")
    long countFailedRefundsBetween(@Param("startDate") java.time.LocalDateTime startDate, @Param("endDate") java.time.LocalDateTime endDate);

    List<RefundEntity> findByCreatedAtBetweenOrderByCreatedAtAsc(java.time.LocalDateTime startDate, java.time.LocalDateTime endDate);

    @Query("SELECT r FROM RefundEntity r WHERE " +
           "(:status IS NULL OR r.status = :status) AND " +
           "(:customerType IS NULL OR r.customerType = :customerType) AND " +
           "(:search IS NULL OR :search = '' OR " +
           " LOWER(r.refundNo) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           " LOWER(COALESCE(r.transactionNo, '')) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           " LOWER(COALESCE(r.customerName, '')) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           " LOWER(COALESCE(r.providerRefundId, '')) LIKE LOWER(CONCAT('%', :search, '%'))) " +
           "ORDER BY r.createdAt DESC")
    List<RefundEntity> filterRefunds(
            @Param("status") RefundStatus status,
            @Param("customerType") PlanAudience customerType,
            @Param("search") String search);
}
