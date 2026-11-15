package com.hyrrapp.modules.support.billing.service.impl;

import com.hyrrapp.modules.support.billing.dto.RefundAuditEventDto;
import com.hyrrapp.modules.support.billing.entity.SupportRefundAuditEventEntity;
import com.hyrrapp.modules.support.billing.repository.SupportRefundAuditEventRepository;
import com.hyrrapp.modules.support.billing.service.SupportRefundAuditService;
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
public class SupportRefundAuditServiceImpl implements SupportRefundAuditService {

    private final SupportRefundAuditEventRepository auditEventRepository;

    @Override
    @Transactional
    public void logRefundEvent(Long refundRequestId, Long disputeId, String eventType,
                               String fromStatus, String toStatus, String actorId,
                               String actorName, String actionSummary, String metadataJson) {
        SupportRefundAuditEventEntity event = SupportRefundAuditEventEntity.builder()
                .refundRequestId(refundRequestId)
                .disputeId(disputeId)
                .eventType(eventType)
                .fromStatus(fromStatus)
                .toStatus(toStatus)
                .actorId(actorId != null ? actorId : "SYSTEM")
                .actorName(actorName != null ? actorName : "System")
                .actionSummary(actionSummary)
                .metadataJson(metadataJson)
                .createdAt(LocalDateTime.now())
                .build();
        auditEventRepository.save(event);
        log.info("Logged refund audit event: eventType={}, refundRequestId={}, disputeId={}, actor={}",
                eventType, refundRequestId, disputeId, actorName);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RefundAuditEventDto> getRefundAuditEvents(Long refundRequestId) {
        return auditEventRepository.findByRefundRequestIdOrderByCreatedAtDesc(refundRequestId)
                .stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<RefundAuditEventDto> getDisputeAuditEvents(Long disputeId) {
        return auditEventRepository.findByDisputeIdOrderByCreatedAtDesc(disputeId)
                .stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    private RefundAuditEventDto toDto(SupportRefundAuditEventEntity entity) {
        return RefundAuditEventDto.builder()
                .id(entity.getId())
                .refundRequestId(entity.getRefundRequestId())
                .disputeId(entity.getDisputeId())
                .eventType(entity.getEventType())
                .fromStatus(entity.getFromStatus())
                .toStatus(entity.getToStatus())
                .actorId(entity.getActorId())
                .actorName(entity.getActorName())
                .actionSummary(entity.getActionSummary())
                .metadataJson(entity.getMetadataJson())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
