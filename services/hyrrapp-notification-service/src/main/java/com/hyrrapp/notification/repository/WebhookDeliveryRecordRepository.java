package com.hyrrapp.notification.repository;

import com.hyrrapp.notification.entity.WebhookDeliveryRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface WebhookDeliveryRecordRepository extends JpaRepository<WebhookDeliveryRecord, Long> {

    List<WebhookDeliveryRecord> findByTenantIdOrderByCreatedAtDesc(Long tenantId);

    List<WebhookDeliveryRecord> findByStatus(WebhookDeliveryRecord.Status status);
}
