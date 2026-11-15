package com.hyrrapp.modules.support.technical.verification.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.troubleshooting.sanitizer.DiagnosticSecretSanitizer;
import com.hyrrapp.modules.support.technical.verification.dto.RecordVerificationExecutionRequest;
import com.hyrrapp.modules.support.technical.verification.dto.VerificationExecutionResponse;
import com.hyrrapp.modules.support.technical.verification.entity.*;
import com.hyrrapp.modules.support.technical.verification.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class VerificationExecutionServiceImpl implements VerificationExecutionService {

    private final SupportVerificationExecutionRepository executionRepository;
    private final SupportVerificationCriterionRepository criterionRepository;
    private final SupportVerificationPlanRepository planRepository;
    private final VerificationPlanService planService;
    private final TechnicalResolutionService resolutionService;
    private final DiagnosticSecretSanitizer secretSanitizer;

    @Override
    @Transactional
    public VerificationExecutionResponse recordExecution(Long planId, String criterionReference, RecordVerificationExecutionRequest request, UserPrincipal principal) {
        SupportVerificationCriterionEntity criterion = criterionRepository.findByCriterionReference(criterionReference)
                .orElseThrow(() -> new IllegalArgumentException("Criterion not found with reference: " + criterionReference));

        if (!criterion.getPlanId().equals(planId)) {
            throw new IllegalArgumentException("Criterion " + criterionReference + " does not belong to plan " + planId);
        }

        SupportVerificationPlanEntity plan = planRepository.findById(planId)
                .orElseThrow(() -> new IllegalArgumentException("Plan not found with id: " + planId));

        int attemptNumber = (int) executionRepository.countByCriterionId(criterion.getId()) + 1;
        long totalExecutions = executionRepository.count() + 1;
        String execRef = String.format(Locale.ROOT, "EXEC-%d-%04d", Year.now().getValue(), totalExecutions);

        String actorId = principal != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null ? (principal.getFirstName() + " " + principal.getLastName()).trim() : "System Verifier";

        String outcome = request.getOutcome() != null ? request.getOutcome().trim().toUpperCase(Locale.ROOT) : "PASSED";

        SupportVerificationExecutionEntity execution = SupportVerificationExecutionEntity.builder()
                .executionReference(execRef)
                .planId(plan.getId())
                .criterionId(criterion.getId())
                .resolutionId(plan.getResolutionId())
                .attemptNumber(attemptNumber)
                .executedById(actorId)
                .executedByName(actorName)
                .executedAt(LocalDateTime.now())
                .environment(request.getEnvironment() != null ? request.getEnvironment() : plan.getEnvironment())
                .targetVersion(request.getTargetVersion() != null ? request.getTargetVersion() : plan.getTargetVersion())
                .outcome(outcome)
                .actualResult(secretSanitizer.sanitize(request.getActualResult()))
                .notes(secretSanitizer.sanitize(request.getNotes()))
                .blockerDetails(secretSanitizer.sanitize(request.getBlockerDetails()))
                .justification(secretSanitizer.sanitize(request.getJustification()))
                .evidenceReferences(secretSanitizer.sanitize(request.getEvidenceReferences()))
                .build();

        SupportVerificationExecutionEntity saved = executionRepository.save(execution);

        String previousStatus = criterion.getStatus();
        criterion.setStatus(outcome);
        criterion.setActualOutcome(secretSanitizer.sanitize(request.getActualResult()));
        criterion.setExecutionNotes(secretSanitizer.sanitize(request.getNotes()));
        criterion.setLastExecutedAt(LocalDateTime.now());
        criterion.setLastExecutedById(actorId);
        criterion.setLastExecutedByName(actorName);
        criterionRepository.save(criterion);

        planService.recalculatePlanAndResolutionMetrics(planId);

        resolutionService.logEvent(plan.getResolutionId(), "CRITERION_EXECUTED", previousStatus, outcome,
                "Executed criterion " + criterion.getCriterionReference() + " (Attempt #" + attemptNumber + "): " + outcome, principal);

        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VerificationExecutionResponse> getExecutionsForCriterion(Long planId, String criterionReference) {
        SupportVerificationCriterionEntity criterion = criterionRepository.findByCriterionReference(criterionReference)
                .orElseThrow(() -> new IllegalArgumentException("Criterion not found with reference: " + criterionReference));

        return executionRepository.findByCriterionIdOrderByAttemptNumberDesc(criterion.getId()).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<VerificationExecutionResponse> getExecutionsForPlan(Long planId) {
        return executionRepository.findByPlanIdOrderByExecutedAtDesc(planId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    private VerificationExecutionResponse toResponse(SupportVerificationExecutionEntity e) {
        return VerificationExecutionResponse.builder()
                .id(e.getId())
                .executionReference(e.getExecutionReference())
                .planId(e.getPlanId())
                .criterionId(e.getCriterionId())
                .resolutionId(e.getResolutionId())
                .attemptNumber(e.getAttemptNumber())
                .executedById(e.getExecutedById())
                .executedByName(e.getExecutedByName())
                .executedAt(e.getExecutedAt())
                .environment(e.getEnvironment())
                .targetVersion(e.getTargetVersion())
                .outcome(e.getOutcome())
                .actualResult(e.getActualResult())
                .notes(e.getNotes())
                .blockerDetails(e.getBlockerDetails())
                .justification(e.getJustification())
                .evidenceReferences(e.getEvidenceReferences())
                .createdAt(e.getCreatedAt())
                .build();
    }
}

