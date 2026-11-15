package com.hyrrapp.modules.support.billing.service.impl;

import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.billing.dto.BillingConsolidatedAuditDto;
import com.hyrrapp.modules.support.billing.entity.SupportBillingConsolidatedAuditEntity;
import com.hyrrapp.modules.support.billing.repository.SupportBillingConsolidatedAuditRepository;
import com.hyrrapp.modules.support.billing.sanitizer.BillingSecretSanitizer;
import com.hyrrapp.modules.support.billing.service.BillingConsolidatedAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BillingConsolidatedAuditServiceImpl implements BillingConsolidatedAuditService {

    private final SupportBillingConsolidatedAuditRepository auditRepository;
    private final BillingSecretSanitizer sanitizer;
    private final SupportSecurityEvaluator securityEvaluator;

    @Override
    @Transactional
    public BillingConsolidatedAuditDto recordAuditEvent(
            Long billingCaseId,
            String caseReference,
            Long verificationId,
            String eventType,
            String fromStatus,
            String toStatus,
            String actorId,
            String actorName,
            String summary,
            String metadataJson) {

        String sanitizedSummary = sanitizer.sanitize(summary);
        String sanitizedMeta = sanitizer.sanitize(metadataJson);

        SupportBillingConsolidatedAuditEntity entity = SupportBillingConsolidatedAuditEntity.builder()
                .billingCaseId(billingCaseId)
                .caseReference(caseReference)
                .verificationId(verificationId)
                .eventType(eventType)
                .fromStatus(fromStatus)
                .toStatus(toStatus)
                .actorId(actorId != null ? actorId : "SYSTEM")
                .actorName(actorName != null ? actorName : "Automated System")
                .actionSummary(sanitizedSummary != null ? sanitizedSummary : "Action recorded")
                .metadataJson(sanitizedMeta)
                .createdAt(LocalDateTime.now())
                .build();

        SupportBillingConsolidatedAuditEntity saved = auditRepository.save(entity);
        log.info("Recorded consolidated billing audit event: id={}, type={}, caseRef={}", saved.getId(), eventType, caseReference);
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<BillingConsolidatedAuditDto> searchAuditEvents(
            Long billingCaseId,
            String eventType,
            String actorId,
            LocalDateTime startDate,
            LocalDateTime endDate,
            String query,
            Pageable pageable) {

        if (!securityEvaluator.canViewBillingAudit()) {
            throw new AccessDeniedException("Access denied: insufficient permissions to view billing audit logs");
        }

        return auditRepository.searchAudits(billingCaseId, eventType, actorId, startDate, endDate, query, pageable)
                .map(this::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BillingConsolidatedAuditDto> getAuditsByCaseId(Long billingCaseId) {
        if (!securityEvaluator.canViewBillingAudit()) {
            throw new AccessDeniedException("Access denied: insufficient permissions to view billing audit logs");
        }
        return auditRepository.findByBillingCaseIdOrderByCreatedAtDesc(billingCaseId)
                .stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<BillingConsolidatedAuditDto> getAuditsByVerificationId(Long verificationId) {
        if (!securityEvaluator.canViewBillingAudit()) {
            throw new AccessDeniedException("Access denied: insufficient permissions to view billing audit logs");
        }
        return auditRepository.findByVerificationIdOrderByCreatedAtDesc(verificationId)
                .stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    private BillingConsolidatedAuditDto toDto(SupportBillingConsolidatedAuditEntity entity) {
        return BillingConsolidatedAuditDto.builder()
                .id(entity.getId())
                .billingCaseId(entity.getBillingCaseId())
                .caseReference(entity.getCaseReference())
                .verificationId(entity.getVerificationId())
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
