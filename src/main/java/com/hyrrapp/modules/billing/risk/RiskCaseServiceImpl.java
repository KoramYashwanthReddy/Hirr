package com.hyrrapp.modules.billing.risk;

import com.hyrrapp.modules.billing.risk.dto.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RiskCaseServiceImpl implements RiskCaseService {

    private final RiskCaseRepository riskCaseRepository;
    private final RiskCaseEventRepository riskCaseEventRepository;
    private final RiskEvaluationService riskEvaluationService;
    private final RiskAssessmentRepository riskAssessmentRepository;

    @Override
    @Transactional(readOnly = true)
    public Page<RiskCaseDto> getReviewQueue(Pageable pageable, RiskCaseStatus status, RiskCategory severity) {
        Page<RiskCaseEntity> page;
        if (status != null) {
            page = riskCaseRepository.findByStatus(status, pageable);
        } else if (severity != null) {
            page = riskCaseRepository.findBySeverity(severity, pageable);
        } else {
            page = riskCaseRepository.findAll(pageable);
        }
        return page.map(this::mapToDto);
    }

    @Override
    @Transactional(readOnly = true)
    public RiskCaseDetailDto getCaseDetails(String caseId) {
        RiskCaseEntity riskCase = riskCaseRepository.findByCaseId(caseId)
                .orElseThrow(() -> new IllegalArgumentException("Risk case not found: " + caseId));

        RiskAssessmentResultDto assessment = riskEvaluationService.getAssessment(riskCase.getAssessmentId());

        List<RiskCaseEventDto> events = riskCaseEventRepository.findByCaseIdOrderByCreatedAtDesc(caseId).stream()
                .map(e -> RiskCaseEventDto.builder()
                        .id(e.getId())
                        .caseId(e.getCaseId())
                        .eventType(e.getEventType())
                        .actorEmail(e.getActorEmail())
                        .actorRole(e.getActorRole())
                        .previousStatus(e.getPreviousStatus())
                        .newStatus(e.getNewStatus())
                        .notes(e.getNotes())
                        .createdAt(e.getCreatedAt())
                        .build())
                .collect(Collectors.toList());

        return RiskCaseDetailDto.builder()
                .caseDetails(mapToDto(riskCase))
                .assessment(assessment)
                .timeline(events)
                .build();
    }

    @Override
    @Transactional
    public RiskCaseDto assignReviewer(String caseId, AssignReviewerRequest request, Authentication auth) {
        RiskCaseEntity riskCase = riskCaseRepository.findByCaseId(caseId)
                .orElseThrow(() -> new IllegalArgumentException("Risk case not found: " + caseId));

        String actor = auth != null ? auth.getName() : "ADMIN";
        String prevStatus = riskCase.getStatus().name();

        riskCase.setAssignedReviewer(request.getAssignedReviewer());
        if (riskCase.getStatus() == RiskCaseStatus.OPEN) {
            riskCase.setStatus(RiskCaseStatus.IN_REVIEW);
        }
        riskCase.setUpdatedAt(LocalDateTime.now());
        riskCaseRepository.save(riskCase);

        recordEvent(caseId, "ASSIGNED", actor, prevStatus, riskCase.getStatus().name(),
                "Assigned to " + request.getAssignedReviewer() + (request.getNotes() != null ? ". " + request.getNotes() : ""));

        return mapToDto(riskCase);
    }

    @Override
    @Transactional
    public RiskCaseDto addCaseNotes(String caseId, AddCaseNotesRequest request, Authentication auth) {
        RiskCaseEntity riskCase = riskCaseRepository.findByCaseId(caseId)
                .orElseThrow(() -> new IllegalArgumentException("Risk case not found: " + caseId));

        String actor = auth != null ? auth.getName() : "ADMIN";
        String existingNotes = riskCase.getReviewerNotes() != null ? riskCase.getReviewerNotes() + "\n" : "";
        riskCase.setReviewerNotes(existingNotes + "[" + LocalDateTime.now() + " - " + actor + "]: " + request.getNotes());
        riskCase.setUpdatedAt(LocalDateTime.now());
        riskCaseRepository.save(riskCase);

        recordEvent(caseId, "NOTE_ADDED", actor, riskCase.getStatus().name(), riskCase.getStatus().name(), request.getNotes());

        return mapToDto(riskCase);
    }

    @Override
    @Transactional
    public RiskCaseDto escalateCase(String caseId, EscalateCaseRequest request, Authentication auth) {
        RiskCaseEntity riskCase = riskCaseRepository.findByCaseId(caseId)
                .orElseThrow(() -> new IllegalArgumentException("Risk case not found: " + caseId));

        String actor = auth != null ? auth.getName() : "ADMIN";
        String prevStatus = riskCase.getStatus().name();

        riskCase.setStatus(RiskCaseStatus.ESCALATED);
        riskCase.setSeverity(RiskCategory.CRITICAL);
        riskCase.setUpdatedAt(LocalDateTime.now());
        riskCaseRepository.save(riskCase);

        recordEvent(caseId, "ESCALATED", actor, prevStatus, RiskCaseStatus.ESCALATED.name(),
                "Escalated: " + request.getReason() + (request.getNotes() != null ? ". " + request.getNotes() : ""));

        return mapToDto(riskCase);
    }

    @Override
    @Transactional
    public RiskCaseDto resolveCase(String caseId, ResolveCaseRequest request, Authentication auth) {
        RiskCaseEntity riskCase = riskCaseRepository.findByCaseId(caseId)
                .orElseThrow(() -> new IllegalArgumentException("Risk case not found: " + caseId));

        String actor = auth != null ? auth.getName() : "ADMIN";
        String prevStatus = riskCase.getStatus().name();

        RiskCaseStatus nextStatus = (request.getResolution() == RiskCaseResolution.DISMISS_FALSE_POSITIVE)
                ? RiskCaseStatus.DISMISSED
                : RiskCaseStatus.RESOLVED;

        riskCase.setStatus(nextStatus);
        riskCase.setResolution(request.getResolution());
        riskCase.setResolutionReason(request.getResolutionReason());
        riskCase.setResolvedBy(actor);
        riskCase.setResolvedAt(LocalDateTime.now());
        riskCase.setUpdatedAt(LocalDateTime.now());
        riskCaseRepository.save(riskCase);

        recordEvent(caseId, "RESOLVED", actor, prevStatus, nextStatus.name(),
                "Resolved as " + request.getResolution() + ": " + request.getResolutionReason()
                        + (request.getNotes() != null ? ". " + request.getNotes() : ""));

        return mapToDto(riskCase);
    }

    @Override
    @Transactional(readOnly = true)
    public RiskOverviewMetricsDto getOverviewMetrics() {
        long totalAssessments = riskAssessmentRepository.count();
        long low = riskAssessmentRepository.countByRiskCategory(RiskCategory.LOW);
        long med = riskAssessmentRepository.countByRiskCategory(RiskCategory.MEDIUM);
        long high = riskAssessmentRepository.countByRiskCategory(RiskCategory.HIGH);
        long crit = riskAssessmentRepository.countByRiskCategory(RiskCategory.CRITICAL);

        long blocks = riskAssessmentRepository.countByAppliedDecision(RiskDecision.BLOCK);
        long reviews = riskAssessmentRepository.countByAppliedDecision(RiskDecision.MANUAL_REVIEW);

        long open = riskCaseRepository.countByStatus(RiskCaseStatus.OPEN);
        long inReview = riskCaseRepository.countByStatus(RiskCaseStatus.IN_REVIEW);
        long escalated = riskCaseRepository.countByStatus(RiskCaseStatus.ESCALATED);
        long resolved = riskCaseRepository.countByStatus(RiskCaseStatus.RESOLVED) + riskCaseRepository.countByStatus(RiskCaseStatus.DISMISSED);

        return RiskOverviewMetricsDto.builder()
                .totalAssessments(totalAssessments)
                .assessmentsLow(low)
                .assessmentsMedium(med)
                .assessmentsHigh(high)
                .assessmentsCritical(crit)
                .casesOpen(open)
                .casesInReview(inReview)
                .casesEscalated(escalated)
                .casesResolved(resolved)
                .blocksApplied(blocks)
                .manualReviewsRequired(reviews)
                .avgProcessingDurationMs(18.5)
                .build();
    }

    private void recordEvent(String caseId, String eventType, String actor, String prevStatus, String newStatus, String notes) {
        RiskCaseEventEntity event = RiskCaseEventEntity.builder()
                .caseId(caseId)
                .eventType(eventType)
                .actorEmail(actor)
                .actorRole("ADMIN")
                .previousStatus(prevStatus)
                .newStatus(newStatus)
                .notes(notes)
                .createdAt(LocalDateTime.now())
                .build();
        riskCaseEventRepository.save(event);
    }

    private RiskCaseDto mapToDto(RiskCaseEntity entity) {
        return RiskCaseDto.builder()
                .caseId(entity.getCaseId())
                .assessmentId(entity.getAssessmentId())
                .subjectType(entity.getSubjectType())
                .subjectId(entity.getSubjectId())
                .billingAccountId(entity.getBillingAccountId())
                .companyId(entity.getCompanyId())
                .userId(entity.getUserId())
                .severity(entity.getSeverity())
                .status(entity.getStatus())
                .assignedReviewer(entity.getAssignedReviewer())
                .reviewReason(entity.getReviewReason())
                .reviewerNotes(entity.getReviewerNotes())
                .resolution(entity.getResolution())
                .resolutionReason(entity.getResolutionReason())
                .resolvedBy(entity.getResolvedBy())
                .resolvedAt(entity.getResolvedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
