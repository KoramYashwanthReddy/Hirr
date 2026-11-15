package com.hyrrapp.modules.support.improvement.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.improvement.dto.AttachEvidenceRequest;
import com.hyrrapp.modules.support.improvement.dto.EvidenceReferenceDto;
import com.hyrrapp.modules.support.improvement.entity.EvidenceReferenceEntity;
import com.hyrrapp.modules.support.improvement.entity.ImprovementAuditEventEntity;
import com.hyrrapp.modules.support.improvement.entity.ImprovementPlanEntity;
import com.hyrrapp.modules.support.improvement.repository.EvidenceReferenceRepository;
import com.hyrrapp.modules.support.improvement.repository.ImprovementAuditEventRepository;
import com.hyrrapp.modules.support.improvement.repository.ImprovementPlanRepository;
import com.hyrrapp.modules.support.improvement.service.EvidenceIntegrationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class EvidenceIntegrationServiceImpl implements EvidenceIntegrationService {

    private final EvidenceReferenceRepository evidenceRepository;
    private final ImprovementPlanRepository planRepository;
    private final ImprovementAuditEventRepository auditEventRepository;

    @Override
    @Transactional
    public EvidenceReferenceDto attachEvidence(String planId, AttachEvidenceRequest request, UserPrincipal principal) {
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        ImprovementPlanEntity plan = planRepository.findByPlanId(planId)
                .orElseThrow(() -> new IllegalArgumentException("Improvement plan not found: " + planId));

        String evidenceId = "EV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        EvidenceReferenceEntity entity = EvidenceReferenceEntity.builder()
                .evidenceId(evidenceId)
                .plan(plan)
                .objectiveId(request.getObjectiveId())
                .sourceModule(request.getSourceModule().toUpperCase())
                .sourceEntityType(request.getSourceEntityType().toUpperCase())
                .sourceEntityId(request.getSourceEntityId())
                .evidenceSummary(request.getEvidenceSummary())
                .metricName(request.getMetricName())
                .metricValue(request.getMetricValue())
                .measurementDate(request.getMeasurementDate() != null ? request.getMeasurementDate() : LocalDateTime.now())
                .accessRestriction(request.getAccessRestriction() != null ? request.getAccessRestriction().toUpperCase() : "CONFIDENTIAL")
                .recordedById(actorId)
                .createdAt(LocalDateTime.now())
                .build();

        EvidenceReferenceEntity saved = evidenceRepository.save(entity);

        recordAudit("EVIDENCE", evidenceId, "EVIDENCE_ATTACHED", actorId, actorName,
                "Attached evidence " + entity.getSourceEntityType() + " (" + entity.getSourceEntityId() + ") to plan " + planId);

        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvidenceReferenceDto> getEvidenceByPlan(String planId, UserPrincipal principal) {
        return evidenceRepository.findByPlan_PlanIdOrderByCreatedAtAsc(planId).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    private EvidenceReferenceDto toDto(EvidenceReferenceEntity e) {
        if (e == null) return null;
        return EvidenceReferenceDto.builder()
                .evidenceId(e.getEvidenceId())
                .planId(e.getPlan().getPlanId())
                .objectiveId(e.getObjectiveId())
                .sourceModule(e.getSourceModule())
                .sourceEntityType(e.getSourceEntityType())
                .sourceEntityId(e.getSourceEntityId())
                .evidenceSummary(e.getEvidenceSummary())
                .metricName(e.getMetricName())
                .metricValue(e.getMetricValue())
                .measurementDate(e.getMeasurementDate())
                .accessRestriction(e.getAccessRestriction())
                .recordedById(e.getRecordedById())
                .createdAt(e.getCreatedAt())
                .build();
    }

    private void recordAudit(String entityType, String entityId, String action, Long actorId, String actorName, String summary) {
        try {
            ImprovementAuditEventEntity event = ImprovementAuditEventEntity.builder()
                    .eventId("EVT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .entityType(entityType)
                    .entityId(entityId)
                    .action(action)
                    .actorId(actorId)
                    .actorName(actorName)
                    .summary(summary)
                    .createdAt(LocalDateTime.now())
                    .build();
            auditEventRepository.save(event);
        } catch (Exception ex) {
            log.warn("Failed to record QIP audit event: {}", ex.getMessage());
        }
    }
}

