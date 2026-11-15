package com.hyrrapp.modules.support.integration.repository;

import com.hyrrapp.modules.support.integration.entity.InboundWebhookRecordEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository("supportInboundWebhookRecordRepository")
public interface InboundWebhookRecordRepository extends JpaRepository<InboundWebhookRecordEntity, String> {
    Optional<InboundWebhookRecordEntity> findByIntegrationIdAndIdempotencyKey(String integrationId, String idempotencyKey);
    Page<InboundWebhookRecordEntity> findByIntegrationIdOrderByCreatedAtDesc(String integrationId, Pageable pageable);
}

