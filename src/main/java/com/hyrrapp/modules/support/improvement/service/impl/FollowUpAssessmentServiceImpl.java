package com.hyrrapp.modules.support.improvement.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.improvement.dto.FollowUpAssessmentDto;
import com.hyrrapp.modules.support.improvement.dto.RecordAssessmentRequest;
import com.hyrrapp.modules.support.improvement.dto.VerifyAssessmentRequest;
import com.hyrrapp.modules.support.improvement.entity.FollowUpAssessmentEntity;
import com.hyrrapp.modules.support.improvement.entity.ImprovementAuditEventEntity;
import com.hyrrapp.modules.support.improvement.entity.ImprovementPlanEntity;
import com.hyrrapp.modules.support.improvement.repository.FollowUpAssessmentRepository;
import com.hyrrapp.modules.support.improvement.repository.ImprovementAuditEventRepository;
import com.hyrrapp.modules.support.improvement.repository.ImprovementPlanRepository;
import com.hyrrapp.modules.support.improvement.service.FollowUpAssessmentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class FollowUpAssessmentServiceImpl implements FollowUpAssessmentService {

    private final FollowUpAssessmentRepository assessmentRepository;
    private final ImprovementPlanRepository planRepository;
    private final ImprovementAuditEventRepository auditEventRepository;

    @Override
    @Transactional
    public FollowUpAssessmentDto recordAssessment(String planId, RecordAssessmentRequest request, UserPrincipal principal) {
        Long assessorId = principal != null ? principal.getId() : 1L;
        String assessorName = principal != null ? principal.getUsername() : "Assessor";

        ImprovementPlanEntity plan = planRepository.findByPlanId(planId)
                .orElseThrow(() -> new IllegalArgumentException("Improvement plan not found: " + planId));

        String assessmentId = "ASM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String outcome = request.getOverallOutcome().toUpperCase();

        FollowUpAssessmentEntity entity = FollowUpAssessmentEntity.builder()
                .assessmentId(assessmentId)
                .plan(plan)
                .assessmentPeriod(request.getAssessmentPeriod())
                .baselineSummary(request.getBaselineSummary())
                .observedResultSummary(request.getObservedResultSummary())
                .overallOutcome(outcome)
                .explanation(request.getExplanation())
                .limitations(request.getLimitations())
                .followUpRecommendation(request.getFollowUpRecommendation())
                .assessorId(assessorId)
                .assessedAt(LocalDateTime.now())
                .verificationStatus("UNVERIFIED")
                .createdAt(LocalDateTime.now())
                .build();

        FollowUpAssessmentEntity saved = assessmentRepository.save(entity);

        // Update plan outcome summary if appropriate
        plan.setOverallOutcome(outcome);
        planRepository.save(plan);

        recordAudit("ASSESSMENT", assessmentId, "ASSESSMENT_RECORDED", assessorId, assessorName,
                "Recorded follow-up assessment for plan " + planId + " with outcome: " + outcome);

        return toDto(saved);
    }

    @Override
    @Transactional
    public FollowUpAssessmentDto verifyAssessment(String assessmentId, VerifyAssessmentRequest request, UserPrincipal principal) {
        Long verifierId = principal != null ? principal.getId() : 1L;
        String verifierName = principal != null ? principal.getUsername() : "Verifier";

        FollowUpAssessmentEntity entity = assessmentRepository.findByAssessmentId(assessmentId)
                .orElseThrow(() -> new IllegalArgumentException("Assessment not found: " + assessmentId));

        ImprovementPlanEntity plan = entity.getPlan();

        // Separation of duties: Participating target agent cannot verify their own outcome
        if (plan.getTargetAgentId() != null && plan.getTargetAgentId().equals(verifierId)) {
            throw new IllegalStateException("Separation of duties violation: Participating agent cannot verify their own improvement assessment.");
        }

        String decision = request.getVerificationDecision().toUpperCase();
        entity.setVerificationStatus(decision);
        entity.setVerifiedById(verifierId);
        entity.setVerifiedAt(LocalDateTime.now());
        FollowUpAssessmentEntity saved = assessmentRepository.save(entity);

        recordAudit("ASSESSMENT", assessmentId, "ASSESSMENT_VERIFIED", verifierId, verifierName,
                "Verified assessment outcome as: " + decision + (request.getNotes() != null ? " (" + request.getNotes() + ")" : ""));

        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FollowUpAssessmentDto> getAssessmentsByPlan(String planId) {
        return assessmentRepository.findByPlan_PlanIdOrderByAssessedAtDesc(planId).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FollowUpAssessmentDto> searchAssessments(String planId, String verificationStatus, Pageable pageable) {
        return assessmentRepository.searchAssessments(planId, verificationStatus, pageable)
                .map(this::toDto);
    }

    private FollowUpAssessmentDto toDto(FollowUpAssessmentEntity e) {
        if (e == null) return null;
        return FollowUpAssessmentDto.builder()
                .assessmentId(e.getAssessmentId())
                .planId(e.getPlan().getPlanId())
                .assessmentPeriod(e.getAssessmentPeriod())
                .baselineSummary(e.getBaselineSummary())
                .observedResultSummary(e.getObservedResultSummary())
                .overallOutcome(e.getOverallOutcome())
                .explanation(e.getExplanation())
                .limitations(e.getLimitations())
                .followUpRecommendation(e.getFollowUpRecommendation())
                .assessorId(e.getAssessorId())
                .assessedAt(e.getAssessedAt())
                .verifiedById(e.getVerifiedById())
                .verifiedAt(e.getVerifiedAt())
                .verificationStatus(e.getVerificationStatus())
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

