package com.hyrrapp.modules.support.integration.service.impl;

import com.hyrrapp.modules.support.integration.dto.IntegrationDashboardDto;
import com.hyrrapp.modules.support.integration.entity.ExternalIntegrationEntity;
import com.hyrrapp.modules.support.integration.entity.WebhookDeliveryEntity;
import com.hyrrapp.modules.support.integration.repository.ExternalIntegrationRepository;
import com.hyrrapp.modules.support.integration.repository.WebhookDeliveryRepository;
import com.hyrrapp.modules.support.integration.repository.WebhookSubscriptionRepository;
import com.hyrrapp.modules.support.integration.service.IntegrationDashboardService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class IntegrationDashboardServiceImpl implements IntegrationDashboardService {

    private final ExternalIntegrationRepository integrationRepository;
    private final WebhookSubscriptionRepository subscriptionRepository;
    private final WebhookDeliveryRepository deliveryRepository;

    @Override
    @Transactional(readOnly = true)
    public IntegrationDashboardDto getDashboardMetrics(Long tenantId) {
        List<ExternalIntegrationEntity> integrations = tenantId != null
                ? integrationRepository.findByTenantId(tenantId)
                : integrationRepository.findAll();

        long totalIntegrations = integrations.size();
        long activeIntegrations = integrations.stream().filter(i -> "ACTIVE".equalsIgnoreCase(i.getStatus())).count();
        long suspendedIntegrations = integrations.stream().filter(i -> "SUSPENDED".equalsIgnoreCase(i.getStatus())).count();
        long revokedIntegrations = integrations.stream().filter(i -> "REVOKED".equalsIgnoreCase(i.getStatus())).count();

        long totalSubscriptions = subscriptionRepository.count();

        List<WebhookDeliveryEntity> deliveries = deliveryRepository.findAll();
        long totalDeliveries = deliveries.size();
        long successfulDeliveries = deliveries.stream().filter(d -> "SUCCEEDED".equalsIgnoreCase(d.getStatus())).count();
        long failedDeliveries = deliveries.stream().filter(d -> "FAILED".equalsIgnoreCase(d.getStatus())).count();

        double successRate = totalDeliveries > 0
                ? ((double) successfulDeliveries / totalDeliveries) * 100.0
                : 100.0;

        Map<String, Long> deliveriesByEventType = new HashMap<>();
        Map<String, Long> deliveriesByStatus = new HashMap<>();
        Map<String, Long> failuresByCategory = new HashMap<>();

        for (WebhookDeliveryEntity d : deliveries) {
            deliveriesByEventType.merge(d.getEventType(), 1L, Long::sum);
            deliveriesByStatus.merge(d.getStatus(), 1L, Long::sum);
            if (d.getErrorCategory() != null && !d.getErrorCategory().isBlank()) {
                failuresByCategory.merge(d.getErrorCategory(), 1L, Long::sum);
            }
        }

        return IntegrationDashboardDto.builder()
                .totalIntegrations(totalIntegrations)
                .activeIntegrations(activeIntegrations)
                .suspendedIntegrations(suspendedIntegrations)
                .revokedIntegrations(revokedIntegrations)
                .totalSubscriptions(totalSubscriptions)
                .totalDeliveries(totalDeliveries)
                .successfulDeliveries(successfulDeliveries)
                .failedDeliveries(failedDeliveries)
                .deliverySuccessRatePercent(Math.round(successRate * 10.0) / 10.0)
                .deliveriesByEventType(deliveriesByEventType)
                .deliveriesByStatus(deliveriesByStatus)
                .failuresByCategory(failuresByCategory)
                .build();
    }
}

