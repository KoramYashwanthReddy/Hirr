package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.BillingPaymentReceiptEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BillingPaymentReceiptRepository extends JpaRepository<BillingPaymentReceiptEntity, Long> {

    Optional<BillingPaymentReceiptEntity> findByReceiptNumber(String receiptNumber);

    Optional<BillingPaymentReceiptEntity> findByTransactionId(Long transactionId);

    List<BillingPaymentReceiptEntity> findByInvoiceId(Long invoiceId);

    List<BillingPaymentReceiptEntity> findBySubscriptionId(Long subscriptionId);

    List<BillingPaymentReceiptEntity> findByCustomerId(Long customerId);

    Page<BillingPaymentReceiptEntity> findByCustomerId(Long customerId, Pageable pageable);

    @Query("SELECT r FROM BillingPaymentReceiptEntity r WHERE " +
            "(:status IS NULL OR r.status = :status) AND " +
            "(:query IS NULL OR LOWER(r.receiptNumber) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "LOWER(r.customerEmail) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "LOWER(r.customerName) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<BillingPaymentReceiptEntity> searchReceipts(@Param("status") String status,
                                                     @Param("query") String query,
                                                     Pageable pageable);

    long countByStatus(String status);
}

