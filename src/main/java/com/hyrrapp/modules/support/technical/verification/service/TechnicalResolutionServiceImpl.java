package com.hyrrapp.modules.support.technical.verification.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.troubleshooting.sanitizer.DiagnosticSecretSanitizer;
import com.hyrrapp.modules.support.technical.verification.dto.*;
import com.hyrrapp.modules.support.technical.verification.entity.*;
import com.hyrrapp.modules.support.technical.verification.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class TechnicalResolutionServiceImpl implements TechnicalResolutionService {

    private final SupportTechnicalResolutionRepository resolutionRepository;
    private final SupportVerificationPlanRepository planRepository;
    private final SupportVerificationCriterionRepository criterionRepository;
    private final SupportRegressionEvidenceRepository evidenceRepository;
    private final SupportResolutionReviewRepository reviewRepository;
    private final SupportResolutionReopenRepository reopenRepository;
    private final SupportResolutionEventRepository eventRepository;
    private final DiagnosticSecretSanitizer secretSanitizer;

    @Override
    @Transactional
    public TechnicalResolutionResponse createResolution(CreateTechnicalResolutionRequest request, UserPrincipal principal) {
        String actorId = principal != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null ? (principal.getFirstName() + " " + principal.getLastName()).trim() : "System Technical Agent";
        String companyId = "COMPANY_DEFAULT";

        long nextNum = resolutionRepository.count() + 1;
        String reference = String.format(Locale.ROOT, "RES-%d-%04d", Year.now().getValue(), nextNum);

        SupportTechnicalResolutionEntity entity = SupportTechnicalResolutionEntity.builder()
                .resolutionReference(reference)
                .caseId(request.getCaseId())
                .problemId(request.getProblemId())
                .handoffId(request.getHandoffId())
                .correctiveActionId(request.getCorrectiveActionId())
                .companyId(companyId)
                .title(secretSanitizer.sanitize(request.getTitle()))
                .technicalSummary(secretSanitizer.sanitize(request.getTechnicalSummary()))
                .proposedFixDescription(secretSanitizer.sanitize(request.getProposedFixDescription()))
                .rootCauseReference(secretSanitizer.sanitize(request.getRootCauseReference()))
                .affectedComponent(request.getAffectedComponent())
                .affectedEnvironment(request.getAffectedEnvironment() != null ? request.getAffectedEnvironment() : "PRODUCTION")
                .affectedVersion(request.getAffectedVersion())
                .fixVersion(request.getFixVersion())
                .implementationReference(secretSanitizer.sanitize(request.getImplementationReference()))
                .authorId(actorId)
                .authorName(actorName)
                .responsibleTeam(request.getResponsibleTeam())
                .status("DRAFT")
                .verificationOutcome("NOT_STARTED")
                .mandatoryCriteriaCount(0)
                .passedCriteriaCount(0)
                .failedCriteriaCount(0)
                .blockedCriteriaCount(0)
                .reopenCount(0)
                .build();

        SupportTechnicalResolutionEntity saved = resolutionRepository.save(entity);
        logEvent(saved.getId(), "RESOLUTION_CREATED", null, "DRAFT", "Resolution created: " + saved.getTitle(), principal);

        return toResponse(saved, false);
    }

    @Override
    @Transactional
    public TechnicalResolutionResponse updateResolution(Long resolutionId, UpdateTechnicalResolutionRequest request, UserPrincipal principal) {
        SupportTechnicalResolutionEntity entity = resolutionRepository.findById(resolutionId)
                .orElseThrow(() -> new IllegalArgumentException("Resolution not found with id: " + resolutionId));

        if (!"DRAFT".equals(entity.getStatus()) && !"SUBMITTED".equals(entity.getStatus()) && !"REOPENED".equals(entity.getStatus())) {
            throw new IllegalStateException("Resolution cannot be modified in status: " + entity.getStatus());
        }

        if (request.getTitle() != null) entity.setTitle(secretSanitizer.sanitize(request.getTitle()));
        if (request.getTechnicalSummary() != null) entity.setTechnicalSummary(secretSanitizer.sanitize(request.getTechnicalSummary()));
        if (request.getProposedFixDescription() != null) entity.setProposedFixDescription(secretSanitizer.sanitize(request.getProposedFixDescription()));
        if (request.getRootCauseReference() != null) entity.setRootCauseReference(secretSanitizer.sanitize(request.getRootCauseReference()));
        if (request.getAffectedComponent() != null) entity.setAffectedComponent(request.getAffectedComponent());
        if (request.getAffectedEnvironment() != null) entity.setAffectedEnvironment(request.getAffectedEnvironment());
        if (request.getAffectedVersion() != null) entity.setAffectedVersion(request.getAffectedVersion());
        if (request.getFixVersion() != null) entity.setFixVersion(request.getFixVersion());
        if (request.getImplementationReference() != null) entity.setImplementationReference(secretSanitizer.sanitize(request.getImplementationReference()));
        if (request.getResponsibleTeam() != null) entity.setResponsibleTeam(request.getResponsibleTeam());

        SupportTechnicalResolutionEntity updated = resolutionRepository.save(entity);
        logEvent(updated.getId(), "RESOLUTION_UPDATED", null, null, "Resolution metadata updated.", principal);

        return toResponse(updated, false);
    }

    @Override
    @Transactional(readOnly = true)
    public TechnicalResolutionResponse getResolutionById(Long resolutionId) {
        SupportTechnicalResolutionEntity entity = resolutionRepository.findById(resolutionId)
                .orElseThrow(() -> new IllegalArgumentException("Resolution not found with id: " + resolutionId));
        return toResponse(entity, true);
    }

    @Override
    @Transactional(readOnly = true)
    public TechnicalResolutionResponse getResolutionByReference(String reference) {
        SupportTechnicalResolutionEntity entity = resolutionRepository.findByResolutionReference(reference)
                .orElseThrow(() -> new IllegalArgumentException("Resolution not found with reference: " + reference));
        return toResponse(entity, true);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TechnicalResolutionResponse> listResolutions(String status, String component, String search, UserPrincipal principal) {
        String companyId = null;
        String cleanStatus = (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) ? status.trim().toUpperCase(Locale.ROOT) : null;
        String cleanComponent = (component != null && !component.isBlank() && !"ALL".equalsIgnoreCase(component)) ? component.trim() : null;
        String cleanSearch = (search != null && !search.isBlank()) ? search.trim() : null;

        return resolutionRepository.searchResolutions(companyId, cleanStatus, cleanComponent, cleanSearch).stream()
                .map(r -> toResponse(r, false))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TechnicalResolutionResponse> getResolutionsForCase(String caseId) {
        return resolutionRepository.findByCaseIdOrderByCreatedAtDesc(caseId).stream()
                .map(r -> toResponse(r, false))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TechnicalResolutionResponse> getResolutionsForProblem(Long problemId) {
        return resolutionRepository.findByProblemIdOrderByCreatedAtDesc(problemId).stream()
                .map(r -> toResponse(r, false))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public TechnicalResolutionResponse transitionStatus(Long resolutionId, TransitionResolutionStatusRequest request, UserPrincipal principal) {
        SupportTechnicalResolutionEntity entity = resolutionRepository.findById(resolutionId)
                .orElseThrow(() -> new IllegalArgumentException("Resolution not found with id: " + resolutionId));

        String oldStatus = entity.getStatus();
        String newStatus = request.getStatus().trim().toUpperCase(Locale.ROOT);

        validateStatusTransition(oldStatus, newStatus);
        entity.setStatus(newStatus);

        if ("SUBMITTED".equals(newStatus)) {
            entity.setSubmittedAt(LocalDateTime.now());
        } else if ("VERIFICATION_PASSED".equals(newStatus)) {
            entity.setVerifiedAt(LocalDateTime.now());
            entity.setVerificationOutcome("PASSED");
        } else if ("VERIFICATION_FAILED".equals(newStatus)) {
            entity.setVerificationOutcome("FAILED");
        } else if ("VERIFICATION_BLOCKED".equals(newStatus)) {
            entity.setVerificationOutcome("BLOCKED");
        } else if ("VERIFICATION_IN_PROGRESS".equals(newStatus)) {
            entity.setVerificationOutcome("IN_PROGRESS");
        }

        SupportTechnicalResolutionEntity saved = resolutionRepository.save(entity);
        logEvent(saved.getId(), "STATUS_TRANSITION", oldStatus, newStatus, secretSanitizer.sanitize(request.getRationale()), principal);

        return toResponse(saved, false);
    }

    @Override
    @Transactional(readOnly = true)
    public ResolutionStatsResponse getStats(UserPrincipal principal) {
        String companyId = null;
        List<SupportTechnicalResolutionEntity> all = companyId != null
                ? resolutionRepository.findByCompanyIdOrderByCreatedAtDesc(companyId)
                : resolutionRepository.findAll();

        long total = all.size();
        long awaitingVerif = all.stream().filter(r -> "SUBMITTED".equals(r.getStatus())).count();
        long verifInProgress = all.stream().filter(r -> "VERIFICATION_IN_PROGRESS".equals(r.getStatus())).count();
        long verifPassed = all.stream().filter(r -> "VERIFICATION_PASSED".equals(r.getStatus())).count();
        long verifFailed = all.stream().filter(r -> "VERIFICATION_FAILED".equals(r.getStatus())).count();
        long verifBlocked = all.stream().filter(r -> "VERIFICATION_BLOCKED".equals(r.getStatus())).count();
        long awaitingAppr = all.stream().filter(r -> "AWAITING_APPROVAL".equals(r.getStatus())).count();
        long approved = all.stream().filter(r -> "APPROVED".equals(r.getStatus())).count();
        long rejected = all.stream().filter(r -> "REJECTED".equals(r.getStatus())).count();
        long reopened = all.stream().filter(r -> "REOPENED".equals(r.getStatus())).count();

        return ResolutionStatsResponse.builder()
                .totalResolutions(total)
                .awaitingVerification(awaitingVerif)
                .verificationInProgress(verifInProgress)
                .verificationPassed(verifPassed)
                .verificationFailed(verifFailed)
                .verificationBlocked(verifBlocked)
                .awaitingApproval(awaitingAppr)
                .approved(approved)
                .rejected(rejected)
                .reopened(reopened)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResolutionEventResponse> getEvents(Long resolutionId) {
        return eventRepository.findByResolutionIdOrderByCreatedAtDesc(resolutionId).stream()
                .map(this::toEventResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void logEvent(Long resolutionId, String eventType, String previousState, String newState, String description, UserPrincipal principal) {
        String actorId = principal != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorUsername = principal != null ? principal.getUsername() : "system";

        SupportResolutionEventEntity event = SupportResolutionEventEntity.builder()
                .resolutionId(resolutionId)
                .eventType(eventType)
                .previousState(previousState)
                .newState(newState)
                .description(secretSanitizer.sanitize(description))
                .actorId(actorId)
                .actorUsername(actorUsername)
                .build();

        eventRepository.save(event);
    }

    private void validateStatusTransition(String current, String target) {
        if (current.equals(target)) return;

        Map<String, Set<String>> allowed = Map.ofEntries(
                Map.entry("DRAFT", Set.of("SUBMITTED", "CANCELLED")),
                Map.entry("SUBMITTED", Set.of("VERIFICATION_IN_PROGRESS", "VERIFICATION_BLOCKED", "CANCELLED", "DRAFT")),
                Map.entry("VERIFICATION_IN_PROGRESS", Set.of("VERIFICATION_PASSED", "VERIFICATION_FAILED", "VERIFICATION_BLOCKED", "AWAITING_APPROVAL")),
                Map.entry("VERIFICATION_BLOCKED", Set.of("VERIFICATION_IN_PROGRESS", "VERIFICATION_FAILED", "CANCELLED")),
                Map.entry("VERIFICATION_FAILED", Set.of("VERIFICATION_IN_PROGRESS", "DRAFT", "CANCELLED")),
                Map.entry("VERIFICATION_PASSED", Set.of("AWAITING_APPROVAL", "APPROVED", "REOPENED")),
                Map.entry("AWAITING_APPROVAL", Set.of("APPROVED", "REJECTED", "VERIFICATION_IN_PROGRESS")),
                Map.entry("APPROVED", Set.of("REOPENED")),
                Map.entry("REJECTED", Set.of("DRAFT", "SUBMITTED", "CANCELLED")),
                Map.entry("REOPENED", Set.of("SUBMITTED", "VERIFICATION_IN_PROGRESS", "CANCELLED")),
                Map.entry("CANCELLED", Set.of("DRAFT"))
        );

        Set<String> nextValid = allowed.getOrDefault(current, Collections.emptySet());
        if (!nextValid.contains(target)) {
            throw new IllegalStateException("Illegal resolution state transition from " + current + " to " + target);
        }
    }

    private TechnicalResolutionResponse toResponse(SupportTechnicalResolutionEntity entity, boolean loadDeepDive) {
        TechnicalResolutionResponse.TechnicalResolutionResponseBuilder builder = TechnicalResolutionResponse.builder()
                .id(entity.getId())
                .resolutionReference(entity.getResolutionReference())
                .caseId(entity.getCaseId())
                .problemId(entity.getProblemId())
                .handoffId(entity.getHandoffId())
                .correctiveActionId(entity.getCorrectiveActionId())
                .companyId(entity.getCompanyId())
                .title(entity.getTitle())
                .technicalSummary(entity.getTechnicalSummary())
                .proposedFixDescription(entity.getProposedFixDescription())
                .rootCauseReference(entity.getRootCauseReference())
                .affectedComponent(entity.getAffectedComponent())
                .affectedEnvironment(entity.getAffectedEnvironment())
                .affectedVersion(entity.getAffectedVersion())
                .fixVersion(entity.getFixVersion())
                .implementationReference(entity.getImplementationReference())
                .authorId(entity.getAuthorId())
                .authorName(entity.getAuthorName())
                .responsibleTeam(entity.getResponsibleTeam())
                .status(entity.getStatus())
                .verificationOutcome(entity.getVerificationOutcome())
                .mandatoryCriteriaCount(entity.getMandatoryCriteriaCount())
                .passedCriteriaCount(entity.getPassedCriteriaCount())
                .failedCriteriaCount(entity.getFailedCriteriaCount())
                .blockedCriteriaCount(entity.getBlockedCriteriaCount())
                .reopenCount(entity.getReopenCount())
                .rejectionReason(entity.getRejectionReason())
                .reopenReason(entity.getReopenReason())
                .submittedAt(entity.getSubmittedAt())
                .verifiedAt(entity.getVerifiedAt())
                .approvedAt(entity.getApprovedAt())
                .rejectedAt(entity.getRejectedAt())
                .reopenedAt(entity.getReopenedAt())
                .approvedById(entity.getApprovedById())
                .approvedByName(entity.getApprovedByName())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt());

        if (loadDeepDive) {
            Optional<SupportVerificationPlanEntity> planOpt = planRepository.findFirstByResolutionIdOrderByCreatedAtDesc(entity.getId());
            if (planOpt.isPresent()) {
                SupportVerificationPlanEntity plan = planOpt.get();
                List<SupportVerificationCriterionEntity> criteria = criterionRepository.findByPlanIdOrderByCriterionOrderAsc(plan.getId());
                List<VerificationCriterionResponse> critDtos = criteria.stream().map(this::toCriterionResponse).collect(Collectors.toList());

                builder.activePlan(VerificationPlanResponse.builder()
                        .id(plan.getId())
                        .planReference(plan.getPlanReference())
                        .resolutionId(plan.getResolutionId())
                        .title(plan.getTitle())
                        .objective(plan.getObjective())
                        .scope(plan.getScope())
                        .verificationMethod(plan.getVerificationMethod())
                        .environment(plan.getEnvironment())
                        .targetVersion(plan.getTargetVersion())
                        .preconditions(plan.getPreconditions())
                        .responsibleVerifierId(plan.getResponsibleVerifierId())
                        .responsibleVerifierName(plan.getResponsibleVerifierName())
                        .status(plan.getStatus())
                        .mandatoryCriteriaCount(plan.getMandatoryCriteriaCount())
                        .passedCriteriaCount(plan.getPassedCriteriaCount())
                        .failedCriteriaCount(plan.getFailedCriteriaCount())
                        .createdAt(plan.getCreatedAt())
                        .updatedAt(plan.getUpdatedAt())
                        .criteria(critDtos)
                        .build());
                builder.criteria(critDtos);
            }

            builder.evidence(evidenceRepository.findByResolutionIdOrderByCreatedAtDesc(entity.getId()).stream()
                    .map(this::toEvidenceResponse).collect(Collectors.toList()));
            builder.reviews(reviewRepository.findByResolutionIdOrderByCreatedAtDesc(entity.getId()).stream()
                    .map(this::toReviewResponse).collect(Collectors.toList()));
            builder.reopens(reopenRepository.findByResolutionIdOrderByCreatedAtDesc(entity.getId()).stream()
                    .map(this::toReopenResponse).collect(Collectors.toList()));
            builder.events(eventRepository.findByResolutionIdOrderByCreatedAtDesc(entity.getId()).stream()
                    .map(this::toEventResponse).collect(Collectors.toList()));
        }

        return builder.build();
    }

    private VerificationCriterionResponse toCriterionResponse(SupportVerificationCriterionEntity c) {
        return VerificationCriterionResponse.builder()
                .id(c.getId())
                .criterionReference(c.getCriterionReference())
                .planId(c.getPlanId())
                .criterionOrder(c.getCriterionOrder())
                .category(c.getCategory())
                .title(c.getTitle())
                .description(c.getDescription())
                .procedureSteps(c.getProcedureSteps())
                .expectedOutcome(c.getExpectedOutcome())
                .isMandatory(c.getIsMandatory())
                .requiresEvidence(c.getRequiresEvidence())
                .status(c.getStatus())
                .actualOutcome(c.getActualOutcome())
                .executionNotes(c.getExecutionNotes())
                .lastExecutedAt(c.getLastExecutedAt())
                .lastExecutedById(c.getLastExecutedById())
                .lastExecutedByName(c.getLastExecutedByName())
                .createdAt(c.getCreatedAt())
                .updatedAt(c.getUpdatedAt())
                .build();
    }

    private RegressionEvidenceResponse toEvidenceResponse(SupportRegressionEvidenceEntity e) {
        return RegressionEvidenceResponse.builder()
                .id(e.getId())
                .evidenceReference(e.getEvidenceReference())
                .resolutionId(e.getResolutionId())
                .planId(e.getPlanId())
                .criterionId(e.getCriterionId())
                .evidenceId(e.getEvidenceId())
                .evidenceCategory(e.getEvidenceCategory())
                .title(e.getTitle())
                .description(e.getDescription())
                .evidenceSource(e.getEvidenceSource())
                .testOrBuildReference(e.getTestOrBuildReference())
                .appVersion(e.getAppVersion())
                .environment(e.getEnvironment())
                .testOutcome(e.getTestOutcome())
                .payloadOrUrl(e.getPayloadOrUrl())
                .reviewStatus(e.getReviewStatus())
                .reviewNotes(e.getReviewNotes())
                .reviewedById(e.getReviewedById())
                .reviewedByName(e.getReviewedByName())
                .reviewedAt(e.getReviewedAt())
                .submittedById(e.getSubmittedById())
                .submittedByName(e.getSubmittedByName())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private ResolutionReviewResponse toReviewResponse(SupportResolutionReviewEntity r) {
        return ResolutionReviewResponse.builder()
                .id(r.getId())
                .reviewReference(r.getReviewReference())
                .resolutionId(r.getResolutionId())
                .decision(r.getDecision())
                .reviewerId(r.getReviewerId())
                .reviewerName(r.getReviewerName())
                .rationale(r.getRationale())
                .conditionsOrLimitations(r.getConditionsOrLimitations())
                .createdAt(r.getCreatedAt())
                .build();
    }

    private ResolutionReopenResponse toReopenResponse(SupportResolutionReopenEntity r) {
        return ResolutionReopenResponse.builder()
                .id(r.getId())
                .reopenReference(r.getReopenReference())
                .resolutionId(r.getResolutionId())
                .triggerType(r.getTriggerType())
                .reason(r.getReason())
                .failedCriteriaSummary(r.getFailedCriteriaSummary())
                .reopenedById(r.getReopenedById())
                .reopenedByName(r.getReopenedByName())
                .createdAt(r.getCreatedAt())
                .build();
    }

    private ResolutionEventResponse toEventResponse(SupportResolutionEventEntity e) {
        return ResolutionEventResponse.builder()
                .id(e.getId())
                .resolutionId(e.getResolutionId())
                .eventType(e.getEventType())
                .previousState(e.getPreviousState())
                .newState(e.getNewState())
                .description(e.getDescription())
                .actorId(e.getActorId())
                .actorUsername(e.getActorUsername())
                .createdAt(e.getCreatedAt())
                .build();
    }
}

