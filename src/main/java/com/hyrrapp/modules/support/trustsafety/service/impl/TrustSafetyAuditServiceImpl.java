package com.hyrrapp.modules.support.trustsafety.service.impl;

import com.hyrrapp.modules.support.trustsafety.dto.InvestigationAuditDto;
import com.hyrrapp.modules.support.trustsafety.entity.TrustSafetyAuditEventEntity;
import com.hyrrapp.modules.support.trustsafety.repository.TrustSafetyAuditEventRepository;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyAuditService;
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
public class TrustSafetyAuditServiceImpl implements TrustSafetyAuditService {

    private final TrustSafetyAuditEventRepository auditRepository;

    @Override
    @Transactional
    public void recordAuditEvent(
            Long investigationId,
            String investigationReference,
            String eventType,
            String fromStatus,
            String toStatus,
            String actorId,
            String actorName,
            String actionSummary,
            String metadataJson
    ) {
        log.info("TrustSafetyAudit: ref={} event={} actor={} summary={}", investigationReference, eventType, actorId, actionSummary);

        TrustSafetyAuditEventEntity auditEntity = TrustSafetyAuditEventEntity.builder()
                .investigationId(investigationId)
                .investigationReference(investigationReference)
                .eventType(eventType)
                .fromStatus(fromStatus)
                .toStatus(toStatus)
                .actorId(actorId != null ? actorId : "SYSTEM")
                .actorName(actorName != null ? actorName : "Automated System")
                .actionSummary(actionSummary)
                .metadataJson(metadataJson)
                .createdAt(LocalDateTime.now())
                .build();

        auditRepository.save(auditEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvestigationAuditDto> getAuditsByInvestigationId(Long investigationId) {
        return auditRepository.findByInvestigationIdOrderByCreatedAtDesc(investigationId)
                .stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvestigationAuditDto> getAuditsByInvestigationReference(String investigationReference) {
        return auditRepository.findByInvestigationReferenceOrderByCreatedAtDesc(investigationReference)
                .stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    private InvestigationAuditDto mapToDto(TrustSafetyAuditEventEntity entity) {
        return InvestigationAuditDto.builder()
                .id(entity.getId())
                .investigationId(entity.getInvestigationId())
                .investigationReference(entity.getInvestigationReference())
                .eventType(entity.getEventType())
                .actorId(entity.getActorId())
                .actorName(entity.getActorName())
                .actionSummary(entity.getActionSummary())
                .fromStatus(entity.getFromStatus())
                .toStatus(entity.getToStatus())
                .metadataJson(entity.getMetadataJson())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

