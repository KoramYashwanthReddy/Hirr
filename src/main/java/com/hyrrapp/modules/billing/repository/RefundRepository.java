package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.RefundEntity;
import com.hyrrapp.modules.billing.entity.RefundStatus;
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
public interface RefundRepository extends JpaRepository<RefundEntity, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RefundEntity r WHERE r.id = :id")
    Optional<RefundEntity> findByIdForUpdate(@Param("id") Long id);

    Optional<RefundEntity> findByRefundNo(String refundNo);
    Optional<RefundEntity> findByProviderRefundId(String providerRefundId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RefundEntity r WHERE r.providerRefundId = :providerRefundId")
    Optional<RefundEntity> findByProviderRefundIdForUpdate(@Param("providerRefundId") String providerRefundId);
    List<RefundEntity> findByProviderRefundIdOrderByCreatedAtDesc(String providerRefundId);

    @Query("SELECT r.providerRefundId FROM RefundEntity r WHERE r.providerRefundId IS NOT NULL GROUP BY r.providerRefundId HAVING COUNT(r) > 1")
    List<String> findDuplicateProviderRefundIds();
    List<RefundEntity> findByTransactionId(Long transactionId);
    List<RefundEntity> findTop20ByOrderByCreatedAtDesc();

    Optional<RefundEntity> findByTransactionIdAndIdempotencyKey(Long transactionId, String idempotencyKey);
    List<RefundEntity> findByBillingAccountIdOrderByCreatedAtDesc(Long billingAccountId);
    List<RefundEntity> findBySubscriptionId(Long subscriptionId);
    List<RefundEntity> findByStatus(RefundStatus status);
    long countByApprovalStatus(com.hyrrapp.modules.billing.entity.RefundApprovalStatus approvalStatus);

    long countByStatus(RefundStatus status);

    @Query("SELECT COALESCE(SUM(r.amount), 0) FROM RefundEntity r WHERE r.status = 'SUCCEEDED'")
    BigDecimal calculateTotalRefundedAmount();

    @Query("SELECT COALESCE(SUM(r.amount), 0) FROM RefundEntity r WHERE r.transactionId = :txId AND r.status IN ('SUCCEEDED', 'PROCESSING', 'REQUESTED', 'PENDING_APPROVAL', 'APPROVED', 'SUBMISSION_PENDING', 'SUBMITTED', 'REQUIRES_RECONCILIATION')")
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
           "(:search IS NULL OR " +
           " LOWER(r.refundNo) LIKE :search OR " +
           " LOWER(COALESCE(r.transactionNo, '')) LIKE :search OR " +
           " LOWER(COALESCE(r.customerName, '')) LIKE :search OR " +
           " LOWER(COALESCE(r.providerRefundId, '')) LIKE :search) " +
           "ORDER BY r.createdAt DESC")
    List<RefundEntity> filterRefunds(
            @Param("status") RefundStatus status,
            @Param("customerType") PlanAudience customerType,
            @Param("search") String search);
}
