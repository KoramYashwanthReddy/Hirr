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

import java.time.Year;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class VerificationPlanServiceImpl implements VerificationPlanService {

    private final SupportVerificationPlanRepository planRepository;
    private final SupportVerificationCriterionRepository criterionRepository;
    private final SupportTechnicalResolutionRepository resolutionRepository;
    private final TechnicalResolutionService resolutionService;
    private final DiagnosticSecretSanitizer secretSanitizer;

    @Override
    @Transactional
    public VerificationPlanResponse createPlan(Long resolutionId, CreateVerificationPlanRequest request, UserPrincipal principal) {
        SupportTechnicalResolutionEntity resolution = resolutionRepository.findById(resolutionId)
                .orElseThrow(() -> new IllegalArgumentException("Resolution not found with id: " + resolutionId));

        long count = planRepository.count() + 1;
        String planReference = String.format(Locale.ROOT, "VPLAN-%d-%04d", Year.now().getValue(), count);

        String verifierId = request.getResponsibleVerifierId() != null ? request.getResponsibleVerifierId() : (principal != null ? String.valueOf(principal.getId()) : "SYSTEM");
        String verifierName = request.getResponsibleVerifierName() != null ? request.getResponsibleVerifierName() : (principal != null ? (principal.getFirstName() + " " + principal.getLastName()).trim() : "System Verifier");

        SupportVerificationPlanEntity plan = SupportVerificationPlanEntity.builder()
                .planReference(planReference)
                .resolutionId(resolution.getId())
                .title(secretSanitizer.sanitize(request.getTitle()))
                .objective(secretSanitizer.sanitize(request.getObjective()))
                .scope(secretSanitizer.sanitize(request.getScope()))
                .verificationMethod(request.getVerificationMethod() != null ? request.getVerificationMethod() : "AUTOMATED_TEST")
                .environment(request.getEnvironment() != null ? request.getEnvironment() : "STAGING")
                .targetVersion(request.getTargetVersion() != null ? request.getTargetVersion() : resolution.getFixVersion())
                .preconditions(secretSanitizer.sanitize(request.getPreconditions()))
                .responsibleVerifierId(verifierId)
                .responsibleVerifierName(verifierName)
                .status("DRAFT")
                .mandatoryCriteriaCount(0)
                .passedCriteriaCount(0)
                .failedCriteriaCount(0)
                .build();

        SupportVerificationPlanEntity saved = planRepository.save(plan);

        resolutionService.logEvent(resolution.getId(), "VERIFICATION_PLAN_CREATED", null, "DRAFT",
                "Created verification plan: " + saved.getPlanReference() + " - " + saved.getTitle(), principal);

        return toResponse(saved, true);
    }

    @Override
    @Transactional(readOnly = true)
    public VerificationPlanResponse getPlanById(Long planId) {
        SupportVerificationPlanEntity plan = planRepository.findById(planId)
                .orElseThrow(() -> new IllegalArgumentException("Verification plan not found with id: " + planId));
        return toResponse(plan, true);
    }

    @Override
    @Transactional(readOnly = true)
    public VerificationPlanResponse getActivePlanForResolution(Long resolutionId) {
        SupportVerificationPlanEntity plan = planRepository.findFirstByResolutionIdOrderByCreatedAtDesc(resolutionId)
                .orElse(null);
        if (plan == null) {
            return null;
        }
        return toResponse(plan, true);
    }

    @Override
    @Transactional
    public VerificationPlanResponse updatePlanStatus(Long planId, String status, UserPrincipal principal) {
        SupportVerificationPlanEntity plan = planRepository.findById(planId)
                .orElseThrow(() -> new IllegalArgumentException("Verification plan not found with id: " + planId));

        String oldStatus = plan.getStatus();
        String newStatus = status.trim().toUpperCase(Locale.ROOT);
        plan.setStatus(newStatus);
        SupportVerificationPlanEntity saved = planRepository.save(plan);

        resolutionService.logEvent(plan.getResolutionId(), "PLAN_STATUS_CHANGED", oldStatus, newStatus,
                "Plan " + plan.getPlanReference() + " transitioned status to " + newStatus, principal);

        return toResponse(saved, true);
    }

    @Override
    @Transactional
    public VerificationCriterionResponse addCriterion(Long planId, CreateVerificationCriterionRequest request, UserPrincipal principal) {
        SupportVerificationPlanEntity plan = planRepository.findById(planId)
                .orElseThrow(() -> new IllegalArgumentException("Verification plan not found with id: " + planId));

        long count = criterionRepository.countByPlanId(planId) + 1;
        int order = request.getCriterionOrder() != null ? request.getCriterionOrder() : (int) count;
        String critReference = String.format(Locale.ROOT, "CRIT-%s-%02d", plan.getPlanReference().replace("VPLAN-", ""), count);

        SupportVerificationCriterionEntity criterion = SupportVerificationCriterionEntity.builder()
                .criterionReference(critReference)
                .planId(plan.getId())
                .criterionOrder(order)
                .category(request.getCategory() != null ? request.getCategory() : "FUNCTIONAL_CORRECTNESS")
                .title(secretSanitizer.sanitize(request.getTitle()))
                .description(secretSanitizer.sanitize(request.getDescription()))
                .procedureSteps(secretSanitizer.sanitize(request.getProcedureSteps()))
                .expectedOutcome(secretSanitizer.sanitize(request.getExpectedOutcome()))
                .isMandatory(request.getIsMandatory() != null ? request.getIsMandatory() : true)
                .requiresEvidence(request.getRequiresEvidence() != null ? request.getRequiresEvidence() : false)
                .status("PENDING")
                .build();

        SupportVerificationCriterionEntity saved = criterionRepository.save(criterion);

        recalculatePlanAndResolutionMetrics(planId);

        resolutionService.logEvent(plan.getResolutionId(), "CRITERION_ADDED", null, "PENDING",
                "Added criterion " + saved.getCriterionReference() + ": " + saved.getTitle(), principal);

        return toCriterionResponse(saved);
    }

    @Override
    @Transactional
    public VerificationCriterionResponse updateCriterion(Long planId, String criterionReference, UpdateVerificationCriterionRequest request, UserPrincipal principal) {
        SupportVerificationCriterionEntity criterion = criterionRepository.findByCriterionReference(criterionReference)
                .orElseThrow(() -> new IllegalArgumentException("Verification criterion not found with reference: " + criterionReference));

        if (!criterion.getPlanId().equals(planId)) {
            throw new IllegalArgumentException("Criterion " + criterionReference + " does not belong to plan " + planId);
        }

        if (request.getCategory() != null) criterion.setCategory(request.getCategory());
        if (request.getTitle() != null) criterion.setTitle(secretSanitizer.sanitize(request.getTitle()));
        if (request.getDescription() != null) criterion.setDescription(secretSanitizer.sanitize(request.getDescription()));
        if (request.getProcedureSteps() != null) criterion.setProcedureSteps(secretSanitizer.sanitize(request.getProcedureSteps()));
        if (request.getExpectedOutcome() != null) criterion.setExpectedOutcome(secretSanitizer.sanitize(request.getExpectedOutcome()));
        if (request.getIsMandatory() != null) criterion.setIsMandatory(request.getIsMandatory());
        if (request.getRequiresEvidence() != null) criterion.setRequiresEvidence(request.getRequiresEvidence());

        SupportVerificationCriterionEntity saved = criterionRepository.save(criterion);
        recalculatePlanAndResolutionMetrics(planId);

        return toCriterionResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VerificationCriterionResponse> getCriteria(Long planId) {
        return criterionRepository.findByPlanIdOrderByCriterionOrderAsc(planId).stream()
                .map(this::toCriterionResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void recalculatePlanAndResolutionMetrics(Long planId) {
        SupportVerificationPlanEntity plan = planRepository.findById(planId).orElse(null);
        if (plan == null) return;

        int mandatoryCount = (int) criterionRepository.countByPlanIdAndIsMandatoryTrue(planId);
        int passedCount = (int) criterionRepository.countByPlanIdAndStatus(planId, "PASSED");
        int failedCount = (int) criterionRepository.countByPlanIdAndStatus(planId, "FAILED");
        int blockedCount = (int) criterionRepository.countByPlanIdAndStatus(planId, "BLOCKED");

        plan.setMandatoryCriteriaCount(mandatoryCount);
        plan.setPassedCriteriaCount(passedCount);
        plan.setFailedCriteriaCount(failedCount);
        planRepository.save(plan);

        SupportTechnicalResolutionEntity resolution = resolutionRepository.findById(plan.getResolutionId()).orElse(null);
        if (resolution != null) {
            resolution.setMandatoryCriteriaCount(mandatoryCount);
            resolution.setPassedCriteriaCount(passedCount);
            resolution.setFailedCriteriaCount(failedCount);
            resolution.setBlockedCriteriaCount(blockedCount);

            long totalCriteria = criterionRepository.countByPlanId(planId);
            long mandatoryPassed = criterionRepository.countByPlanIdAndIsMandatoryTrueAndStatus(planId, "PASSED");

            if (totalCriteria > 0 && mandatoryPassed == mandatoryCount && mandatoryCount > 0 && failedCount == 0 && blockedCount == 0) {
                resolution.setVerificationOutcome("PASSED");
                if ("VERIFICATION_IN_PROGRESS".equals(resolution.getStatus()) || "SUBMITTED".equals(resolution.getStatus())) {
                    resolution.setStatus("VERIFICATION_PASSED");
                }
            } else if (failedCount > 0) {
                resolution.setVerificationOutcome("FAILED");
                if ("VERIFICATION_IN_PROGRESS".equals(resolution.getStatus())) {
                    resolution.setStatus("VERIFICATION_FAILED");
                }
            } else if (blockedCount > 0) {
                resolution.setVerificationOutcome("BLOCKED");
                if ("VERIFICATION_IN_PROGRESS".equals(resolution.getStatus())) {
                    resolution.setStatus("VERIFICATION_BLOCKED");
                }
            } else if (passedCount > 0) {
                resolution.setVerificationOutcome("IN_PROGRESS");
            }
            resolutionRepository.save(resolution);
        }
    }

    private VerificationPlanResponse toResponse(SupportVerificationPlanEntity plan, boolean includeCriteria) {
        List<VerificationCriterionResponse> criteria = null;
        if (includeCriteria) {
            criteria = getCriteria(plan.getId());
        }

        return VerificationPlanResponse.builder()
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
                .criteria(criteria)
                .build();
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
}

