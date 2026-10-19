package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.InvoiceDeliveryEntity;
import com.hyrrapp.modules.billing.entity.InvoiceDeliveryStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface InvoiceDeliveryRepository extends JpaRepository<InvoiceDeliveryEntity, Long> {

    Optional<InvoiceDeliveryEntity> findByIdempotencyKey(String idempotencyKey);

    List<InvoiceDeliveryEntity> findByInvoiceIdOrderByCreatedAtDesc(Long invoiceId);

    Optional<InvoiceDeliveryEntity> findTopByInvoiceIdOrderByCreatedAtDesc(Long invoiceId);

    List<InvoiceDeliveryEntity> findByDeliveryStatusAndNextAttemptAtLessThanEqual(
            InvoiceDeliveryStatus deliveryStatus,
            LocalDateTime nextAttemptAt,
            Pageable pageable
    );

    long countByDeliveryStatus(InvoiceDeliveryStatus deliveryStatus);

    Page<InvoiceDeliveryEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
