package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.InvoiceEntity;
import com.hyrrapp.modules.billing.entity.InvoiceStatus;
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
public interface InvoiceRepository extends JpaRepository<InvoiceEntity, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM InvoiceEntity i WHERE i.id = :invoiceId")
    Optional<InvoiceEntity> findByIdForUpdate(@Param("invoiceId") Long invoiceId);

    Optional<InvoiceEntity> findByInvoiceNumber(String invoiceNumber);
    Optional<InvoiceEntity> findByTransactionId(Long transactionId);
    List<InvoiceEntity> findBySubscriptionId(Long subscriptionId);
    List<InvoiceEntity> findByBillingAccountId(Long billingAccountId);
    List<InvoiceEntity> findByCompanyId(Long companyId);
    List<InvoiceEntity> findByUserId(Long userId);
    List<InvoiceEntity> findByStatus(InvoiceStatus status);
    List<InvoiceEntity> findByPaymentStatus(String paymentStatus);
    List<InvoiceEntity> findTop10ByOrderByCreatedAtDesc();

    Optional<InvoiceEntity> findByBillingEventTypeAndBusinessEventId(String billingEventType, String businessEventId);
    Optional<InvoiceEntity> findByIdempotencyKey(String idempotencyKey);
    List<InvoiceEntity> findByBillingAccountIdOrderByCreatedAtDesc(Long billingAccountId);
    List<InvoiceEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);
    List<InvoiceEntity> findByUserIdOrderByCreatedAtDesc(Long userId);

    long countByStatus(InvoiceStatus status);
    long countByPaymentStatus(String paymentStatus);
    long countByDocumentStatus(com.hyrrapp.modules.billing.entity.InvoiceDocumentStatus documentStatus);

    @Query("SELECT COALESCE(SUM(i.totalAmount), 0) FROM InvoiceEntity i WHERE i.status <> 'VOID'")
    BigDecimal calculateTotalInvoicedAmount();

    @Query("SELECT COALESCE(SUM(i.totalAmount), 0) FROM InvoiceEntity i WHERE i.paymentStatus IN ('PENDING', 'UNPAID', 'OVERDUE') AND i.status <> 'VOID'")
    BigDecimal calculateOutstandingAmount();

    @Query("SELECT COALESCE(SUM(i.totalAmount), 0) FROM InvoiceEntity i WHERE i.paymentStatus IN ('PENDING', 'UNPAID', 'OVERDUE') AND i.status <> 'VOID' AND i.createdAt BETWEEN :startDate AND :endDate")
    BigDecimal calculateOutstandingAmountBetween(@Param("startDate") java.time.LocalDateTime startDate, @Param("endDate") java.time.LocalDateTime endDate);

    @Query("SELECT i FROM InvoiceEntity i WHERE " +
           "(:status IS NULL OR i.status = :status) AND " +
           "(:paymentStatus IS NULL OR LOWER(i.paymentStatus) = LOWER(CAST(:paymentStatus AS string))) AND " +
           "(:search IS NULL OR " +
           " LOWER(i.invoiceNumber) LIKE CAST(:search AS string) OR " +
           " LOWER(i.customerName) LIKE CAST(:search AS string) OR " +
           " LOWER(i.customerEmail) LIKE CAST(:search AS string)) " +
           "ORDER BY i.createdAt DESC")
    List<InvoiceEntity> filterInvoices(
            @Param("status") InvoiceStatus status,
            @Param("paymentStatus") String paymentStatus,
            @Param("search") String search);
}
