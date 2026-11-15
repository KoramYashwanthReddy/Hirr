package com.hyrrapp.modules.support.billing.service.impl;

import com.hyrrapp.modules.support.billing.dto.SubscriptionAuditEventDto;
import com.hyrrapp.modules.support.billing.entity.SupportSubscriptionAuditEventEntity;
import com.hyrrapp.modules.support.billing.repository.SupportSubscriptionAuditEventRepository;
import com.hyrrapp.modules.support.billing.service.SupportSubscriptionAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SupportSubscriptionAuditServiceImpl implements SupportSubscriptionAuditService {

    private final SupportSubscriptionAuditEventRepository auditRepository;

    @Override
    @Transactional
    public void logSubscriptionEvent(
            Long subscriptionId,
            Long planChangeRequestId,
            Long reconciliationId,
            Long discrepancyId,
            String eventType,
            String fromStatus,
            String toStatus,
            String actorId,
            String actorName,
            String actionSummary,
            String metadataJson
    ) {
        log.info("Logging Support Subscription Audit Event: type={}, subId={}, pcrId={}, actor={}",
                eventType, subscriptionId, planChangeRequestId, actorName);

        SupportSubscriptionAuditEventEntity event = SupportSubscriptionAuditEventEntity.builder()
                .subscriptionId(subscriptionId)
                .planChangeRequestId(planChangeRequestId)
                .reconciliationId(reconciliationId)
                .discrepancyId(discrepancyId)
                .eventType(eventType)
                .fromStatus(fromStatus)
                .toStatus(toStatus)
                .actorId(actorId != null ? actorId : "SYSTEM")
                .actorName(actorName != null ? actorName : "System Service")
                .actionSummary(actionSummary)
                .metadataJson(metadataJson)
                .createdAt(LocalDateTime.now())
                .build();

        auditRepository.save(event);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubscriptionAuditEventDto> getAuditEventsForSubscription(Long subscriptionId) {
        return auditRepository.findBySubscriptionIdOrderByCreatedAtDesc(subscriptionId).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubscriptionAuditEventDto> getAuditEventsForPlanChange(Long planChangeRequestId) {
        return auditRepository.findByPlanChangeRequestIdOrderByCreatedAtDesc(planChangeRequestId).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubscriptionAuditEventDto> getAuditEventsForReconciliation(Long reconciliationId) {
        return auditRepository.findByReconciliationIdOrderByCreatedAtDesc(reconciliationId).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    private SubscriptionAuditEventDto mapToDto(SupportSubscriptionAuditEventEntity e) {
        return SubscriptionAuditEventDto.builder()
                .id(e.getId())
                .subscriptionId(e.getSubscriptionId())
                .planChangeRequestId(e.getPlanChangeRequestId())
                .reconciliationId(e.getReconciliationId())
                .discrepancyId(e.getDiscrepancyId())
                .eventType(e.getEventType())
                .fromStatus(e.getFromStatus())
                .toStatus(e.getToStatus())
                .actorId(e.getActorId())
                .actorName(e.getActorName())
                .actionSummary(e.getActionSummary())
                .metadataJson(e.getMetadataJson())
                .createdAt(e.getCreatedAt())
                .build();
    }
}
