package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.SupportRefundRequestEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface SupportRefundRequestRepository extends JpaRepository<SupportRefundRequestEntity, Long> {

    Optional<SupportRefundRequestEntity> findByRefundRequestReference(String reference);

    List<SupportRefundRequestEntity> findByTransactionId(Long transactionId);

    List<SupportRefundRequestEntity> findByBillingCaseId(Long billingCaseId);

    List<SupportRefundRequestEntity> findByCustomerId(Long customerId);

    long countByTransactionIdAndStatusNotIn(Long transactionId, Collection<String> statuses);

    @Query("SELECT r FROM SupportRefundRequestEntity r WHERE " +
           "(:status IS NULL OR r.status = :status) AND " +
           "(:category IS NULL OR r.category = :category) AND " +
           "(:customerId IS NULL OR r.customerId = :customerId) AND " +
           "(:transactionId IS NULL OR r.transactionId = :transactionId) AND " +
           "(:query IS NULL OR LOWER(r.refundRequestReference) LIKE LOWER(CONCAT('%', :query, '%')) " +
           " OR LOWER(r.customerName) LIKE LOWER(CONCAT('%', :query, '%')) " +
           " OR LOWER(r.customerEmail) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<SupportRefundRequestEntity> searchRefundRequests(
            @Param("status") String status,
            @Param("category") String category,
            @Param("customerId") Long customerId,
            @Param("transactionId") Long transactionId,
            @Param("query") String query,
            Pageable pageable);

    @Query("SELECT COUNT(r) FROM SupportRefundRequestEntity r WHERE r.status = :status")
    long countByStatus(@Param("status") String status);
}
