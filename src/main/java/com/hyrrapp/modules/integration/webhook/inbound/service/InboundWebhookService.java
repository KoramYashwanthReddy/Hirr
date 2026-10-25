package com.hyrrapp.modules.integration.webhook.inbound.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.webhook.inbound.dto.InboundWebhookEventDto;
import com.hyrrapp.modules.integration.webhook.inbound.dto.InboundWebhookIngestResult;
import com.hyrrapp.modules.integration.webhook.inbound.dto.InboundWebhookStatsDto;
import org.springframework.data.domain.Page;

import java.util.Map;

/**
 * Service orchestrating external inbound webhook ingestion, verification, deduplication, and replay.
 */
public interface InboundWebhookService {

    /**
     * Ingests and processes an incoming external webhook payload.
     *
     * @param provider the integration provider (e.g. "github", "slack", "greenhouse")
     * @param instanceId optional specific integration instance ID
     * @param rawBody the exact HTTP request body
     * @param headers incoming HTTP headers map
     * @param clientIp remote caller IP address
     * @return ingestion result detailing acceptance, deduplication, and status
     */
    InboundWebhookIngestResult ingestWebhook(String provider, Long instanceId, String rawBody, Map<String, String> headers, String clientIp);

    /**
     * Retrieves paginated, tenant-isolated inbound webhook events.
     */
    Page<InboundWebhookEventDto> listEvents(UserPrincipal principal, String provider, String status, int page, int size);

    /**
     * Retrieves an individual inbound webhook event with tenant boundary checks.
     */
    InboundWebhookEventDto getEvent(UserPrincipal principal, Long id);

    /**
     * Triggers a controlled replay of an eligible inbound webhook event.
     */
    InboundWebhookIngestResult replayEvent(UserPrincipal principal, Long id);

    /**
     * Retrieves aggregate inbound webhook operational statistics.
     */
    InboundWebhookStatsDto getStats(UserPrincipal principal);
}
