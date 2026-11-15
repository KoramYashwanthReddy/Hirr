package com.hyrrapp.modules.support.integration.service;

import com.hyrrapp.modules.support.integration.dto.InboundWebhookResponse;
import com.hyrrapp.modules.support.integration.entity.InboundWebhookRecordEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface InboundWebhookService {
    InboundWebhookResponse processInboundWebhook(String integrationId, String signatureHeader, Long timestampHeader, String idempotencyKey, String payloadJson, String ipAddress);
    Page<InboundWebhookRecordEntity> getInboundRecords(String integrationId, Pageable pageable);
}

