package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.SupportPaymentDisputeEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportPaymentDisputeRepository extends JpaRepository<SupportPaymentDisputeEntity, Long> {

    Optional<SupportPaymentDisputeEntity> findByDisputeReference(String disputeReference);

    List<SupportPaymentDisputeEntity> findByTransactionId(Long transactionId);

    List<SupportPaymentDisputeEntity> findByBillingCaseId(Long billingCaseId);

    Optional<SupportPaymentDisputeEntity> findByRefundRequestId(Long refundRequestId);

    @Query("SELECT d FROM SupportPaymentDisputeEntity d WHERE " +
           "(:status IS NULL OR d.status = :status) AND " +
           "(:category IS NULL OR d.category = :category) AND " +
           "(:priority IS NULL OR d.priority = :priority) AND " +
           "(:transactionId IS NULL OR d.transactionId = :transactionId) AND " +
           "(:query IS NULL OR LOWER(d.disputeReference) LIKE LOWER(CONCAT('%', :query, '%')) " +
           " OR LOWER(d.customerStatement) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<SupportPaymentDisputeEntity> searchDisputes(
            @Param("status") String status,
            @Param("category") String category,
            @Param("priority") String priority,
            @Param("transactionId") Long transactionId,
            @Param("query") String query,
            Pageable pageable);

    @Query("SELECT COUNT(d) FROM SupportPaymentDisputeEntity d WHERE d.status = :status")
    long countByStatus(@Param("status") String status);
}
