package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.InvoiceDeliveryAttemptEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InvoiceDeliveryAttemptRepository extends JpaRepository<InvoiceDeliveryAttemptEntity, Long> {

    List<InvoiceDeliveryAttemptEntity> findByDeliveryIdOrderByAttemptNumberAsc(Long deliveryId);

    long countByDeliveryId(Long deliveryId);
}
